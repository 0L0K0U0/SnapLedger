package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.ui.LedgerViewModel
import com.example.data.AutoRecordSettings
import com.example.data.ConfirmByIdOutcome
import com.example.data.SettingsRepository
import com.example.data.TransactionDao
import com.example.data.TransactionEntity
import com.example.data.TransactionRepository
import com.example.domain.AiProvider
import com.example.domain.AppLanguage
import com.example.domain.AutoRecordMode
import com.example.domain.CanonicalReasons
import com.example.domain.CurrencyCatalog
import com.example.domain.LedgerDisplayConfig
import com.example.domain.LedgerQueryExecutor
import com.example.domain.LedgerQuerySpec
import com.example.domain.LedgerTime
import com.example.domain.LocalNotificationParser
import com.example.domain.MoneyFormatter
import com.example.domain.NotificationBlockRule
import com.example.domain.NotificationParseOutcome
import com.example.domain.RecordSource
import com.example.domain.RegionCatalog
import com.example.domain.TimeFormatMode
import com.example.domain.TimezoneCatalog
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.domain.WalletTransfers
import com.example.notification.PendingTransactionNotifier
import com.example.ui.ApiKeyTestUiState
import com.example.ui.CategoryBreakdownItem
import com.example.ui.CurrencySummary
import com.example.ui.MonthlySummary
import com.example.ui.components.AppBottomNavBar
import com.example.ui.i18n.AppResourceAccessor
import com.example.ui.i18n.DisplayConfigResolver
import com.example.ui.i18n.LocalAppRes
import com.example.ui.i18n.LocalDisplayConfig
import com.example.ui.i18n.LocalizedContextHelper
import com.example.ui.screens.BillsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SettingsSubPage
import com.example.ui.screens.StatsScreen
import com.example.ui.sheets.PendingReviewSheet
import com.example.ui.QueryUiState
import com.example.ui.theme.AppCorners
import com.example.ui.theme.AppShapes
import com.example.ui.theme.SuishoujiTheme
import com.example.widget.WidgetIntents
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.abs

private class FakeAcceptanceDao : TransactionDao {
    private val items = MutableStateFlow<List<TransactionEntity>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<TransactionEntity>> =
        items.map { list -> list.sortedWith(compareByDescending<TransactionEntity> { it.timestampMillis }.thenByDescending { it.id }) }

    override suspend fun getAllSnapshot(): List<TransactionEntity> =
        items.value.sortedWith(compareByDescending<TransactionEntity> { it.timestampMillis }.thenByDescending { it.id })

    override fun observeByStatus(status: TransactionStatus): Flow<List<TransactionEntity>> =
        observeAll().map { list -> list.filter { it.status == status } }

    override suspend fun getById(id: Long): TransactionEntity? =
        items.value.firstOrNull { it.id == id }

    override suspend fun insert(entity: TransactionEntity): Long {
        val assignedId = if (entity.id == 0L) nextId++ else entity.id
        val saved = entity.copy(id = assignedId)
        items.value = items.value.filterNot { it.id == assignedId } + saved
        return assignedId
    }

    override suspend fun insertAll(entities: List<TransactionEntity>): List<Long> =
        entities.map { insert(it) }

    override suspend fun update(entity: TransactionEntity) {
        items.value = items.value.map { if (it.id == entity.id) entity else it }
    }

    override suspend fun confirmIfEligible(
        id: Long,
        postedStatus: TransactionStatus,
        pendingStatus: TransactionStatus,
        updatedAtMillis: Long
    ): Int {
        val current = getById(id) ?: return 0
        if (!current.canQuickConfirm() || current.status != pendingStatus) return 0
        update(
            current.copy(
                status = postedStatus,
                isAmountUnclear = false,
                isStatusUnclear = false,
                needsReviewReason = null,
                updatedAtMillis = updatedAtMillis
            )
        )
        return 1
    }

    override suspend fun deleteById(id: Long) {
        items.value = items.value.filterNot { it.id == id }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalizationCurrencyUiAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun buildAccessor(
        language: AppLanguage,
        regionCode: String = "MY",
        timezoneId: String = "Asia/Kuala_Lumpur",
        timeFormat: TimeFormatMode = TimeFormatMode.HOUR_24,
        defaultCurrency: String = "MYR"
    ): AppResourceAccessor {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = AutoRecordSettings(
            language = language,
            regionCode = regionCode,
            timezoneId = timezoneId,
            timeFormat = timeFormat,
            defaultCurrency = defaultCurrency
        )
        val cfg = DisplayConfigResolver.resolve(context, settings, Locale.US, ZoneId.of("UTC"))
        val localized = LocalizedContextHelper.createLocalizedContext(context, cfg.resolvedLanguage)
        return AppResourceAccessor(localized, cfg)
    }

    @Test
    fun `fixed bottom navigation keeps stable size across scroll tab switch and gesture vs 3 button insets`() {
        val accessor = buildAccessor(AppLanguage.EN)
        var currentTab by mutableStateOf(AppTab.HOME)
        var bottomInsetDp by mutableStateOf(24.dp) // Gesture nav height

        val sampleTx = (1..20).map { i ->
            TransactionEntity(
                id = i.toLong(),
                type = TransactionType.EXPENSE,
                status = TransactionStatus.POSTED,
                amountCents = 1000L * i,
                currency = "MYR",
                merchant = "Merchant $i",
                category = "餐饮",
                paymentMethod = "Touch 'n Go eWallet",
                timestampMillis = 1_765_000_000_000L - i * 60_000L,
                source = RecordSource.MANUAL
            )
        }
        val summary = MonthlySummary(
            yearMonth = YearMonth.of(2026, 12),
            defaultCurrency = "MYR",
            currencySummaries = listOf(
                CurrencySummary(currency = "MYR", incomeCents = 50000L, expenseCents = 12000L, balanceCents = 38000L)
            ),
            incomeCents = 50000L,
            expenseCents = 12000L,
            balanceCents = 38000L
        )

        composeRule.setContent {
            SuishoujiTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalDisplayConfig provides accessor.config,
                    LocalAppRes provides accessor
                ) {
                    Scaffold(
                        contentWindowInsets = WindowInsets(bottom = bottomInsetDp),
                        bottomBar = {
                            AppBottomNavBar(
                                currentTab = currentTab,
                                onSelectTab = { currentTab = it }
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            when (currentTab) {
                                AppTab.HOME -> HomeScreen(
                                    summary = summary,
                                    transactions = sampleTx,
                                    settings = AutoRecordSettings(language = AppLanguage.EN),
                                    notificationPermissionGranted = true,
                                    onPreviousMonth = {},
                                    onNextMonth = {},
                                    onTakePhotoClick = {},
                                    onPickGalleryClick = {},
                                    onManualEntryClick = {},
                                    onSentenceEntryClick = {},
                                    onOpenPendingQueue = {},
                                    onTogglePauseAutoRecord = {},
                                    onToggleMonthlyAmounts = {},
                                    onOpenSettings = { currentTab = AppTab.SETTINGS },
                                    onOpenAllBills = { currentTab = AppTab.BILLS },
                                    onTransactionClick = {}
                                )
                                AppTab.BILLS -> BillsScreen(
                                    transactions = sampleTx,
                                    onTransactionClick = {},
                                    onExportCsv = {}
                                )
                                else -> Box(modifier = Modifier.fillMaxSize())
                            }
                        }
                    }
                }
            }
        }

        val navBefore = composeRule.onNodeWithTag("fixed_bottom_nav").getBoundsInRoot()
        val heightBefore = navBefore.bottom - navBefore.top
        assertTrue(heightBefore >= 52.dp)

        // Scroll Home LazyColumn down; bottom nav must NOT shrink or hide
        composeRule.onNodeWithTag("home_list").performScrollToIndex(6)
        composeRule.waitForIdle()
        val navAfterScroll = composeRule.onNodeWithTag("fixed_bottom_nav").getBoundsInRoot()
        assertTrue(abs((navAfterScroll.bottom - navAfterScroll.top).value - heightBefore.value) < 0.5f)

        // Switch to Bills tab; bottom nav remains clickable and same size
        composeRule.onNodeWithTag("nav_bills").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.waitForIdle()
        assertEquals(AppTab.BILLS, currentTab)
        val navOnBills = composeRule.onNodeWithTag("fixed_bottom_nav").getBoundsInRoot()
        assertTrue(abs((navOnBills.bottom - navOnBills.top).value - heightBefore.value) < 0.5f)

        // Simulate 3-button nav bar inset (48.dp)
        bottomInsetDp = 48.dp
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_home").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.waitForIdle()
        assertEquals(AppTab.HOME, currentTab)
    }

    @Test
    fun `dark and light themes narrow screen 320dp large fontScale 1_6 and all 6 languages render cleanly`() {
        val languages = listOf(
            AppLanguage.ZH_CN,
            AppLanguage.ZH_TW,
            AppLanguage.EN,
            AppLanguage.MS,
            AppLanguage.ID,
            AppLanguage.TH
        )
        var activeLang by mutableStateOf(AppLanguage.ZH_TW)
        var darkMode by mutableStateOf(false)
        var hideMonthlyAmounts by mutableStateOf(false)
        var manualCheckTriggeredCount = 0

        val multiCurrencySummary = MonthlySummary(
            yearMonth = YearMonth.of(2026, 12),
            defaultCurrency = "MYR",
            currencySummaries = listOf(
                CurrencySummary(
                    currency = "MYR",
                    incomeCents = 300000L,
                    expenseCents = 45050L,
                    balanceCents = 254950L,
                    categoryBreakdown = listOf(CategoryBreakdownItem("餐饮", 45050L, 1f, 3))
                ),
                CurrencySummary(
                    currency = "JPY",
                    incomeCents = 0L,
                    expenseCents = 5800L,
                    balanceCents = -5800L,
                    categoryBreakdown = listOf(CategoryBreakdownItem("餐饮", 5800L, 1f, 1))
                )
            ),
            incomeCents = 300000L,
            expenseCents = 45050L,
            balanceCents = 254950L,
            pendingCount = 2
        )

        composeRule.setContent {
            val accessor = buildAccessor(language = activeLang)
            SuishoujiTheme(darkTheme = darkMode) {
                CompositionLocalProvider(
                    LocalDisplayConfig provides accessor.config,
                    LocalAppRes provides accessor,
                    LocalDensity provides Density(density = 1f, fontScale = 1.6f)
                ) {
                    Column(modifier = Modifier.width(320.dp)) {
                        HomeScreen(
                            summary = multiCurrencySummary,
                            transactions = emptyList(),
                            settings = AutoRecordSettings(language = activeLang, hideMonthlyAmounts = hideMonthlyAmounts),
                            notificationPermissionGranted = true,
                            onPreviousMonth = {},
                            onNextMonth = {},
                            onTakePhotoClick = {},
                            onPickGalleryClick = {},
                            onManualEntryClick = {},
                            onSentenceEntryClick = {},
                            onOpenPendingQueue = {},
                            onTogglePauseAutoRecord = {},
                            onToggleMonthlyAmounts = { hideMonthlyAmounts = !hideMonthlyAmounts },
                            onOpenSettings = {},
                            onOpenAllBills = {},
                            onTransactionClick = {},
                            onCheckNotificationsNow = { manualCheckTriggeredCount++ }
                        )
                    }
                }
            }
        }

        for ((index, lang) in languages.withIndex()) {
            activeLang = lang
            darkMode = index % 2 == 1
            composeRule.waitForIdle()
            val expectedAccessor = buildAccessor(lang)
            composeRule.onNodeWithText(expectedAccessor.str(R.string.app_brand_title)).assertIsDisplayed()
            composeRule.onNodeWithTag("currency_summary_card_MYR").assertIsDisplayed()
            composeRule.onNodeWithTag("currency_summary_card_JPY").assertIsDisplayed()
            // Verify plurals formatting works cleanly for each language
            val pluralOne = expectedAccessor.plurals(R.plurals.msg_sentence_saved, 1, 1)
            val pluralThree = expectedAccessor.plurals(R.plurals.msg_sentence_saved, 3, 3)
            assertTrue(pluralOne.contains("1"))
            assertTrue(pluralThree.contains("3"))
        }

        composeRule.onNodeWithTag("home_check_notifications_button").assertDoesNotExist()
        val visibility = composeRule.onNodeWithTag("monthly_amounts_visibility_toggle")
        visibility.performClick()
        composeRule.onNodeWithTag("monthly_balance_text").assertTextEquals("****")
        visibility.performClick()
        val locale = buildAccessor(activeLang).config.regionLocale
        composeRule.onNodeWithTag("monthly_balance_text")
            .assertTextEquals(MoneyFormatter.format(254950L, "MYR", locale))

        composeRule.onNodeWithTag("home_list").performTouchInput {
            swipeDown(startY = top + 10f, endY = bottom * 0.85f, durationMillis = 300)
        }
        composeRule.waitForIdle()
        assertTrue("Expected pull-down at top of Home to trigger notification check", manualCheckTriggeredCount >= 1)
    }

    @Test
    fun `settings screen opens language region timezone and searchable currency pickers`() {
        val accessor = buildAccessor(AppLanguage.ZH_TW, defaultCurrency = "TWD", timezoneId = "Asia/Taipei")
        var subPage by mutableStateOf(SettingsSubPage.MAIN)
        var countWalletTransfers by mutableStateOf(false)

        composeRule.setContent {
            SuishoujiTheme(darkTheme = true) {
                CompositionLocalProvider(
                    LocalDisplayConfig provides accessor.config,
                    LocalAppRes provides accessor
                ) {
                    SettingsScreen(
                        settings = AutoRecordSettings(
                            language = AppLanguage.ZH_TW,
                            regionCode = "TW",
                            timezoneId = "Asia/Taipei",
                            timeFormat = TimeFormatMode.HOUR_24,
                            defaultCurrency = "TWD",
                            countWalletTransfersInTotals = countWalletTransfers
                        ),
                        configuredProviders = setOf(AiProvider.GEMINI),
                        activeAiReady = true,
                        apiKeyTestState = ApiKeyTestUiState.Idle,
                        notificationPermissionGranted = true,
                        subPage = subPage,
                        onSubPageChange = { subPage = it },
                        onSelectLanguage = {},
                        onSelectRegion = {},
                        onSelectTimezone = {},
                        onSelectTimeFormat = {},
                        onSelectDefaultCurrency = {},
                        onLoadStoredApiKey = { "" },
                        onSaveProviderConfig = { _, _, _, _, _ -> },
                        onClearProviderKey = { _, _ -> },
                        onTestProviderConnection = { _, _, _, _, _ -> },
                        onListModels = { _, _, _ -> emptyList() },
                        onResetApiKeyTestState = {},
                        onShowMessage = {},
                        onSetHideWidgetAmount = {},
                        onSetAutoRecordEnabled = {},
                        onSetAutoRecordMode = {},
                        onSetCountWalletTransfers = { countWalletTransfers = it },
                        onTogglePackage = {},
                        onResetDefaultPackages = {},
                        onAddCustomPackage = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("open_api_key_subpage_card"))
        composeRule.onNodeWithText("AI 模型與 API Key").assertIsDisplayed()

        // Verify Theme second-level page displays only the Default Emerald theme for now.
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("open_theme_subpage_card"))
        composeRule.onNodeWithTag("open_theme_subpage_card")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(SettingsSubPage.THEME, subPage)
        composeRule.onNodeWithTag("theme_subpage").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_option_default").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_subpage_back").performClick()
        composeRule.waitForIdle()
        assertEquals(SettingsSubPage.MAIN, subPage)

        // Verify timezone, time format, and searchable currency pickers.
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("open_timezone_subpage_card"))
        composeRule.onNodeWithTag("open_timezone_subpage_card")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(SettingsSubPage.TIMEZONE, subPage)
        composeRule.onNodeWithTag("time_format_system").assertIsDisplayed()
        composeRule.onNodeWithTag("time_format_12h").assertIsDisplayed()
        composeRule.onNodeWithTag("time_format_24h").assertIsDisplayed()
        composeRule.onNodeWithTag("timezone_subpage_back").performClick()
        composeRule.waitForIdle()
        assertEquals(SettingsSubPage.MAIN, subPage)

        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("open_currency_subpage_card"))
        composeRule.onNodeWithTag("open_currency_subpage_card")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(SettingsSubPage.DEFAULT_CURRENCY, subPage)
        composeRule.onNodeWithTag("currency_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("currency_search_input").performTextInput("JPY")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("currency_option_JPY").assertIsDisplayed()
        composeRule.onNodeWithTag("currency_subpage_back").performClick()
        composeRule.waitForIdle()
        assertEquals(SettingsSubPage.MAIN, subPage)

        // Verify Check Notifications Now button and relocated Internal Transfers toggle inside Auto-Log Engine.
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("settings_check_notifications_button"))
        composeRule.onNodeWithTag("settings_check_notifications_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("count_wallet_transfers_switch"))
        val internalTransfers = composeRule.onNodeWithTag("count_wallet_transfers_switch")
        internalTransfers.performScrollTo().assertIsDisplayed().assertIsOff().performClick()
        composeRule.onNodeWithText("內部轉帳").assertIsDisplayed()
        internalTransfers.assertIsOn()
        internalTransfers.performClick()
        internalTransfers.assertIsOff()
    }

    @Test
    fun `legacy datastore preferences upgrade and new locale timezone currency persist`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        repo.setAppLanguage(AppLanguage.TH)
        repo.setRegionCode("TH")
        repo.setTimezoneId("Asia/Bangkok")
        repo.setTimeFormat(TimeFormatMode.HOUR_12)
        repo.setDefaultCurrency("THB")
        repo.toggleMonthlyAmounts()
        repo.setCountWalletTransfersInTotals(true)

        // Simulate reading from a fresh repository instance after app restart
        val reloaded = SettingsRepository(context).getCurrentSettings()
        assertEquals(AppLanguage.TH, reloaded.language)
        assertEquals("TH", reloaded.regionCode)
        assertEquals("Asia/Bangkok", reloaded.timezoneId)
        assertEquals(TimeFormatMode.HOUR_12, reloaded.timeFormat)
        assertEquals("THB", reloaded.defaultCurrency)
        assertTrue(reloaded.hideMonthlyAmounts)
        assertTrue(reloaded.countWalletTransfersInTotals)

        // Legacy "zh" maps cleanly to ZH_CN without crash
        assertEquals(AppLanguage.ZH_CN, AppLanguage.fromCode("zh"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode(null))

        // Verify Room v1 -> v3 migration keeps old transactions intact with default currency MYR
        val dbFile = File(context.cacheDir, "migration_test_${System.nanoTime()}.db")
        val helperFactory = FrameworkSQLiteOpenHelperFactory()
        val helper = helperFactory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `transactions` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `type` TEXT NOT NULL,
                                `status` TEXT NOT NULL,
                                `amountCents` INTEGER NOT NULL,
                                `currency` TEXT NOT NULL,
                                `merchant` TEXT NOT NULL,
                                `category` TEXT NOT NULL,
                                `paymentMethod` TEXT NOT NULL,
                                `timestampMillis` INTEGER NOT NULL,
                                `source` TEXT NOT NULL,
                                `transactionRef` TEXT,
                                `notificationKey` TEXT,
                                `notificationTextHash` TEXT,
                                `receiptImageUri` TEXT,
                                `note` TEXT NOT NULL,
                                `needsReviewReason` TEXT,
                                `isAmountUnclear` INTEGER NOT NULL,
                                `createdAtMillis` INTEGER NOT NULL,
                                `updatedAtMillis` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO transactions (
                                type, status, amountCents, currency, merchant, category, paymentMethod,
                                timestampMillis, source, note, isAmountUnclear, createdAtMillis, updatedAtMillis
                            ) VALUES (
                                'EXPENSE', 'POSTED', 1550, 'MYR', 'Legacy Kopitiam', '餐饮', 'Maybank MAE',
                                1765000000000, 'MANUAL', '', 0, 1765000000000, 1765000000000
                            )
                            """.trimIndent()
                        )
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
        val migratedRows = migratedDb.transactionDao().getAllSnapshot()
        migratedDb.close()
        dbFile.delete()

        assertEquals(1, migratedRows.size)
        assertEquals("Legacy Kopitiam", migratedRows.first().merchant)
        assertEquals("MYR", migratedRows.first().currency)
        assertEquals(1550L, migratedRows.first().amountCents)
    }

    @Test
    fun `cross midnight and cross month timestamps recalculate bucket by selected timezone while raw epoch stays fixed`() {
        // 2026-11-30 23:30:00 UTC == 2026-12-01 07:30:00 Asia/Kuala_Lumpur == 2026-11-30 18:30:00 America/New_York
        val rawUtcInstant = Instant.parse("2026-11-30T23:30:00Z").toEpochMilli()
        val tx = TransactionEntity(
            id = 1L,
            type = TransactionType.EXPENSE,
            status = TransactionStatus.POSTED,
            amountCents = 2500L,
            currency = "MYR",
            merchant = "Late Night Supper",
            category = "餐饮",
            paymentMethod = "GrabPay",
            timestampMillis = rawUtcInstant,
            source = RecordSource.MANUAL
        )

        val utcZone = ZoneId.of("UTC")
        val klZone = ZoneId.of("Asia/Kuala_Lumpur")
        val nyZone = ZoneId.of("America/New_York")

        assertEquals(LocalDate.of(2026, 11, 30), LedgerTime.toLocalDate(tx.timestampMillis, utcZone))
        assertEquals(LocalDate.of(2026, 12, 1), LedgerTime.toLocalDate(tx.timestampMillis, klZone))
        assertEquals(LocalDate.of(2026, 11, 30), LedgerTime.toLocalDate(tx.timestampMillis, nyZone))

        val (novStartKl, novEndKl) = LedgerTime.monthRangeMillis(YearMonth.of(2026, 11), klZone)
        val (decStartKl, decEndKl) = LedgerTime.monthRangeMillis(YearMonth.of(2026, 12), klZone)
        assertFalse(tx.timestampMillis in novStartKl..novEndKl)
        assertTrue(tx.timestampMillis in decStartKl..decEndKl)

        val (novStartUtc, novEndUtc) = LedgerTime.monthRangeMillis(YearMonth.of(2026, 11), utcZone)
        assertTrue(tx.timestampMillis in novStartUtc..novEndUtc)

        // Query range obeys selected timezone
        val novQuery = LedgerQuerySpec(
            originalQuestion = "Nov",
            startDate = LocalDate.of(2026, 11, 1),
            endDate = LocalDate.of(2026, 11, 30),
            type = TransactionType.EXPENSE
        )
        assertEquals(1, LedgerQueryExecutor.execute(listOf(tx), novQuery, utcZone).count)
        assertEquals(0, LedgerQueryExecutor.execute(listOf(tx), novQuery, klZone).count)
        // Original timestamp untouched
        assertEquals(rawUtcInstant, tx.timestampMillis)
    }

    @Test
    fun `wallet transfer switch adds equal amounts to monthly income and expense`() {
        val accessor = buildAccessor(AppLanguage.EN)
        val config = accessor.config
        val month = YearMonth.of(2026, 12)
        val (start, _) = LedgerTime.monthRangeMillis(month, config.zoneId)
        val transfer = TransactionEntity(
            type = TransactionType.TRANSFER,
            status = TransactionStatus.POSTED,
            amountCents = 100L,
            merchant = "TNG → ShopeePay",
            category = "充值转账",
            paymentMethod = "Touch 'n Go eWallet",
            timestampMillis = start + 1,
            source = RecordSource.NOTIFICATION,
            isWalletTransfer = true
        )
        val viewModel = LedgerViewModel(ApplicationProvider.getApplicationContext())
        val transactions = listOf(transfer, transfer.copy(id = 2L, isWalletTransfer = false))
        val off = viewModel.computeMonthlySummary(transactions, month, config)
        val on = viewModel.computeMonthlySummary(transactions, month, config.copy(countWalletTransfersInTotals = true))
        assertEquals(0L, off.incomeCents)
        assertEquals(0L, off.expenseCents)
        assertEquals(100L, on.incomeCents)
        assertEquals(100L, on.expenseCents)
        assertEquals(0L, on.balanceCents)
        assertEquals(200L, on.transferCents)
    }

    @Test
    fun `Room merges both wallet notices into one record and retains the peer identity`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = TransactionRepository(database.transactionDao())
            val sent = LocalNotificationParser.parse(
                WalletTransfers.TNG_PACKAGE, "Transfer successful", "You transferred RM1.00.", postTimeMillis = 1700000000000L
            ) as NotificationParseOutcome.ParsedTransaction
            val received = LocalNotificationParser.parse(
                WalletTransfers.SHOPEE_PACKAGE, "Wallet credit", "You received RM1.00.", postTimeMillis = 1700000001000L
            ) as NotificationParseOutcome.ParsedTransaction
            val first = repository.ingestNotificationWithOutcome(sent, "sent", AutoRecordMode.DIRECT)!!
            val second = repository.ingestNotificationWithOutcome(received, "received", AutoRecordMode.DIRECT)!!
            assertTrue(repository.confirmWalletTransfer(second.transactionId, first.transactionId))
            repository.ingestNotificationWithOutcome(received, "received", AutoRecordMode.DIRECT)
            val merged = repository.getAllSnapshot().single()
            assertEquals(first.transactionId, merged.id)
            assertTrue(merged.isConfirmedWalletTransfer)
            assertEquals(100L, merged.amountCents)
        } finally {
            database.close()
        }
    }

    @Test
    fun `default currency switches format rules while existing transactions keep original currencies and amounts`() = runTest {
        val repo = TransactionRepository(FakeAcceptanceDao())
        val now = Instant.parse("2026-12-05T10:00:00Z").toEpochMilli()

        // Record MYR 12.50, JPY 500, KWD 1.250
        repo.insertManualTransaction(
            type = TransactionType.EXPENSE,
            amountCents = 1250L,
            merchant = "Mamak",
            category = "餐饮",
            paymentMethod = "现金",
            timestampMillis = now,
            currency = "MYR"
        )
        repo.insertManualTransaction(
            type = TransactionType.EXPENSE,
            amountCents = 500L,
            merchant = "Ramen",
            category = "餐饮",
            paymentMethod = "现金",
            timestampMillis = now + 1000L,
            currency = "JPY"
        )
        repo.insertManualTransaction(
            type = TransactionType.EXPENSE,
            amountCents = 1250L,
            merchant = "Kuwait Cafe",
            category = "餐饮",
            paymentMethod = "银行卡",
            timestampMillis = now + 2000L,
            currency = "KWD"
        )

        // Verify decimal rules (0, 2, 3 fraction digits)
        assertEquals(0, CurrencyCatalog.fractionDigits("JPY"))
        assertEquals(2, CurrencyCatalog.fractionDigits("MYR"))
        assertEquals(3, CurrencyCatalog.fractionDigits("KWD"))
        assertEquals("JP¥ 500", MoneyFormatter.format(500L, "JPY", Locale.US))
        assertEquals("RM 12.50", MoneyFormatter.format(1250L, "MYR", Locale.US))
        assertTrue(MoneyFormatter.format(1250L, "KWD", Locale.US).endsWith("1.250"))
        assertEquals(500L, MoneyFormatter.parseInputToMinorUnits("500", "JPY", Locale.US))
        assertEquals(1250L, MoneyFormatter.parseInputToMinorUnits("1.250", "KWD", Locale.US))

        // Verify existing rows still retain their individual currencies after defaultCurrency would change
        val all = repo.getAllSnapshot()
        assertEquals(setOf("MYR", "JPY", "KWD"), all.map { it.currency }.toSet())
        assertEquals(500L, all.first { it.currency == "JPY" }.amountCents)
        assertEquals(1250L, all.first { it.currency == "KWD" }.amountCents)
    }

    @Test
    fun `maybank mae and ambank amonline notifications deduplicate confirm first jump and update balance`() = runTest {
        val repo = TransactionRepository(FakeAcceptanceDao())
        val ts = ZonedDateTime.of(2026, 12, 7, 14, 20, 0, 0, ZoneId.of("Asia/Kuala_Lumpur"))
            .toInstant().toEpochMilli()

        val maeParsed = LocalNotificationParser.parse(
            packageName = "com.maybank2u.life",
            title = "MAE Payment Successful",
            text = "You paid RM18.90 to Oriental Kopi. Ref: MAE998811",
            postTimeMillis = ts
        ) as NotificationParseOutcome.ParsedTransaction
        assertEquals("Maybank MAE", maeParsed.paymentMethod)
        assertEquals("MYR", maeParsed.currency)
        assertEquals(1890L, maeParsed.amountCents)

        val amParsed = LocalNotificationParser.parse(
            packageName = "com.ambank.ambankonline",
            title = "AmOnline DuitNow QR",
            text = "Payment of RM24.00 to Jaya Grocer successful. Ref: AMB445566",
            postTimeMillis = ts + 60_000L
        ) as NotificationParseOutcome.ParsedTransaction
        assertEquals("AmBank", amParsed.paymentMethod)
        assertEquals("MYR", amParsed.currency)
        assertEquals(2400L, amParsed.amountCents)

        // Ingest under CONFIRM_FIRST
        val maeOut = repo.ingestNotificationWithOutcome(maeParsed, "mae_key_1", AutoRecordMode.CONFIRM_FIRST)!!
        assertEquals(TransactionStatus.PENDING, maeOut.status)
        assertEquals(CanonicalReasons.CONFIRM_FIRST, maeOut.entity.needsReviewReason)

        // Duplicate delivery of same MAE notification is deduplicated
        val dupOut = repo.ingestNotificationWithOutcome(maeParsed, "mae_key_1", AutoRecordMode.CONFIRM_FIRST)!!
        assertEquals(maeOut.transactionId, dupOut.transactionId)

        val amOut = repo.ingestNotificationWithOutcome(amParsed, "amb_key_1", AutoRecordMode.CONFIRM_FIRST)!!
        assertEquals(TransactionStatus.PENDING, amOut.status)
        assertEquals(2, repo.getAllSnapshot().count { it.status == TransactionStatus.PENDING })

        // Notification content uses selected language XML (Thai & English check)
        val thRes = buildAccessor(AppLanguage.TH)
        val notifContentTh = PendingTransactionNotifier.buildContent(maeOut.entity, thRes)
        assertTrue(notifContentTh.canQuickConfirm)
        assertTrue(notifContentTh.title.contains("Maybank MAE"))

        // Posted expenses currently 0 before confirmation
        val postedBefore = repo.getAllSnapshot()
            .filter { it.status == TransactionStatus.POSTED && it.type == TransactionType.EXPENSE }
            .sumOf { it.amountCents }
        assertEquals(0L, postedBefore)

        // Verify jump intent payload targets pending bill
        val jumpIntent = Intent().apply {
            putExtra(WidgetIntents.EXTRA_WIDGET_ACTION, WidgetIntents.ACTION_OPEN_PENDING_TX)
            putExtra(WidgetIntents.EXTRA_PENDING_TX_ID, amOut.transactionId)
        }
        assertEquals(WidgetIntents.ACTION_OPEN_PENDING_TX, jumpIntent.getStringExtra(WidgetIntents.EXTRA_WIDGET_ACTION))
        assertEquals(amOut.transactionId, jumpIntent.getLongExtra(WidgetIntents.EXTRA_PENDING_TX_ID, -1L))

        // Confirm both pending transactions and verify posted balance sum (1890 + 2400 = 4290 cents)
        assertTrue(repo.confirmPendingByIdIfEligible(maeOut.transactionId) is ConfirmByIdOutcome.Confirmed)
        assertTrue(repo.confirmPendingByIdIfEligible(amOut.transactionId) is ConfirmByIdOutcome.Confirmed)
        val postedAfter = repo.getAllSnapshot()
            .filter { it.status == TransactionStatus.POSTED && it.type == TransactionType.EXPENSE }
            .sumOf { it.amountCents }
        assertEquals(4290L, postedAfter)
    }

    @Test
    fun `all rounded corner tokens and shapes are unified to 28dp`() {
        val expectedShape = RoundedCornerShape(28.dp)
        assertEquals(28.dp, AppCorners.Unified)
        assertEquals(28.dp, AppCorners.Badge)
        assertEquals(28.dp, AppCorners.Control)
        assertEquals(28.dp, AppCorners.Card)
        assertEquals(28.dp, AppCorners.Hero)
        assertEquals(expectedShape, AppCorners.UnifiedShape)
        assertEquals(expectedShape, AppCorners.BadgeShape)
        assertEquals(expectedShape, AppCorners.ControlShape)
        assertEquals(expectedShape, AppCorners.CardShape)
        assertEquals(expectedShape, AppCorners.HeroShape)
        assertEquals(expectedShape, AppShapes.extraSmall)
        assertEquals(expectedShape, AppShapes.small)
        assertEquals(expectedShape, AppShapes.medium)
        assertEquals(expectedShape, AppShapes.large)
        assertEquals(expectedShape, AppShapes.extraLarge)
    }

    @Test
    fun `horizontal pager swiping left and right switches adjacent main pages and updates bottom nav`() {
        val accessor = buildAccessor(AppLanguage.EN)
        val summary = MonthlySummary(
            yearMonth = YearMonth.of(2026, 12),
            defaultCurrency = "MYR",
            currencySummaries = listOf(CurrencySummary(currency = "MYR")),
            incomeCents = 0L,
            expenseCents = 0L,
            balanceCents = 0L
        )
        var settingsSubPage by mutableStateOf(SettingsSubPage.MAIN)
        var observedTab by mutableStateOf(AppTab.HOME)

        composeRule.setContent {
            val pagerState = rememberPagerState(initialPage = AppTab.HOME.ordinal) { AppTab.entries.size }
            val coroutineScope = rememberCoroutineScope()
            val activeTab = AppTab.entries[pagerState.currentPage]
            observedTab = activeTab

            SuishoujiTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalDisplayConfig provides accessor.config,
                    LocalAppRes provides accessor
                ) {
                    Scaffold(
                        bottomBar = {
                            AppBottomNavBar(
                                currentTab = activeTab,
                                onSelectTab = { tab ->
                                    coroutineScope.launch { pagerState.animateScrollToPage(tab.ordinal) }
                                }
                            )
                        }
                    ) { innerPadding ->
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = activeTab != AppTab.SETTINGS || settingsSubPage == SettingsSubPage.MAIN,
                            key = { AppTab.entries[it].routeId },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .testTag("main_horizontal_pager")
                        ) { page ->
                            when (AppTab.entries[page]) {
                                AppTab.HOME -> HomeScreen(
                                    summary = summary,
                                    transactions = emptyList(),
                                    settings = AutoRecordSettings(language = AppLanguage.EN),
                                    notificationPermissionGranted = true,
                                    onPreviousMonth = {},
                                    onNextMonth = {},
                                    onTakePhotoClick = {},
                                    onPickGalleryClick = {},
                                    onManualEntryClick = {},
                                    onSentenceEntryClick = {},
                                    onOpenPendingQueue = {},
                                    onTogglePauseAutoRecord = {},
                                    onToggleMonthlyAmounts = {},
                                    onOpenSettings = {},
                                    onOpenAllBills = {},
                                    onTransactionClick = {}
                                )
                                AppTab.BILLS -> BillsScreen(
                                    transactions = emptyList(),
                                    onTransactionClick = {},
                                    onExportCsv = {}
                                )
                                AppTab.STATS -> StatsScreen(
                                    summary = summary,
                                    queryState = QueryUiState.Idle,
                                    onRunQuery = {},
                                    onTransactionClick = {}
                                )
                                AppTab.SETTINGS -> SettingsScreen(
                                    settings = AutoRecordSettings(language = AppLanguage.EN),
                                    configuredProviders = emptySet(),
                                    activeAiReady = false,
                                    apiKeyTestState = ApiKeyTestUiState.Idle,
                                    notificationPermissionGranted = true,
                                    subPage = settingsSubPage,
                                    onSubPageChange = { settingsSubPage = it },
                                    onSelectLanguage = {},
                                    onSelectRegion = {},
                                    onSelectTimezone = {},
                                    onSelectTimeFormat = {},
                                    onSelectDefaultCurrency = {},
                                    onLoadStoredApiKey = { "" },
                                    onSaveProviderConfig = { _, _, _, _, _ -> },
                                    onClearProviderKey = { _, _ -> },
                                    onTestProviderConnection = { _, _, _, _, _ -> },
                                    onListModels = { _, _, _ -> emptyList() },
                                    onResetApiKeyTestState = {},
                                    onShowMessage = {},
                                    onSetHideWidgetAmount = {},
                                    onSetAutoRecordEnabled = {},
                                    onSetAutoRecordMode = {},
                                    onSetCountWalletTransfers = {},
                                    onTogglePackage = {},
                                    onResetDefaultPackages = {},
                                    onAddCustomPackage = {},
                                    isActivePage = activeTab == AppTab.SETTINGS
                                )
                            }
                        }
                    }
                }
            }
        }

        // Starts on Home
        assertEquals(AppTab.HOME, observedTab)
        composeRule.onNodeWithTag("nav_home").assertIsSelected()

        // Swipe left: Home -> Bills -> Stats -> Settings
        composeRule.onNodeWithTag("main_horizontal_pager").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals(AppTab.BILLS, observedTab)
        composeRule.onNodeWithTag("nav_bills").assertIsSelected()

        composeRule.onNodeWithTag("main_horizontal_pager").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals(AppTab.STATS, observedTab)
        composeRule.onNodeWithTag("nav_stats").assertIsSelected()

        composeRule.onNodeWithTag("main_horizontal_pager").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals(AppTab.SETTINGS, observedTab)
        composeRule.onNodeWithTag("nav_settings").assertIsSelected()

        // Inside Settings subpage, horizontal swipe stays locked on Settings
        settingsSubPage = SettingsSubPage.LANGUAGE
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("main_horizontal_pager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        assertEquals(AppTab.SETTINGS, observedTab)

        // Back to Settings main page -> swipe right goes back to Stats
        settingsSubPage = SettingsSubPage.MAIN
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("main_horizontal_pager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        assertEquals(AppTab.STATS, observedTab)
        composeRule.onNodeWithTag("nav_stats").assertIsSelected()
    }

    @Test
    fun `pending review sheet shows block button left of ignore delete for notifications and invokes callback`() {
        val accessor = buildAccessor(AppLanguage.ZH_CN)
        val notifTx = TransactionEntity(
            id = 42L,
            type = TransactionType.EXPENSE,
            status = TransactionStatus.PENDING,
            amountCents = 0L,
            isAmountUnclear = true,
            isStatusUnclear = true,
            merchant = "TNG Promo",
            category = "其他",
            paymentMethod = "Touch 'n Go eWallet",
            timestampMillis = 1_733_000_000_000L,
            source = RecordSource.NOTIFICATION,
            notificationKey = "my.com.tngdigital.ewallet|key|1",
            notificationTextHash = "hash42",
            note = "TNG Promo Flash Deal RM10",
            needsReviewReason = CanonicalReasons.RETAINED_NOTIFICATION
        )
        var blockedEntity: TransactionEntity? = null

        composeRule.setContent {
            SuishoujiTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalDisplayConfig provides accessor.config,
                    LocalAppRes provides accessor
                ) {
                    PendingReviewSheet(
                        pendingTransactions = listOf(notifTx),
                        allTransactions = listOf(notifTx),
                        onConfirmWalletTransfer = { _, _ -> },
                        onConfirmPending = { _, _, _, _, _, _ -> },
                        onBlockPending = { blockedEntity = it },
                        onDeletePending = {},
                        onDismiss = {}
                    )
                }
            }
        }

        val blockBtn = composeRule.onNodeWithTag("pending_block_btn_42")
        val deleteBtn = composeRule.onNodeWithTag("pending_delete_btn_42")
        blockBtn.performScrollTo()
        blockBtn.assertIsDisplayed()
        deleteBtn.assertIsDisplayed()

        val blockBounds = blockBtn.getBoundsInRoot()
        val deleteBounds = deleteBtn.getBoundsInRoot()
        assertTrue(
            "Expected block button (${blockBounds.left}) to the left of delete button (${deleteBounds.left})",
            blockBounds.left < deleteBounds.left
        )

        blockBtn.performClick()
        assertEquals(42L, blockedEntity?.id)
    }

    @Test
    fun `settings notification blocklist subpage supports add edit and delete`() {
        val accessor = buildAccessor(AppLanguage.ZH_CN)
        var subPage by mutableStateOf(SettingsSubPage.MAIN)
        var rules by mutableStateOf(
            listOf(
                NotificationBlockRule(
                    id = "r1",
                    messagePattern = "TAC Your OTP is 884210",
                    packageName = "my.com.tngdigital.ewallet",
                    appLabel = "Touch 'n Go eWallet",
                    createdAtMillis = 1_733_000_000_000L
                )
            )
        )

        composeRule.setContent {
            SuishoujiTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalDisplayConfig provides accessor.config,
                    LocalAppRes provides accessor
                ) {
                    SettingsScreen(
                        settings = AutoRecordSettings(
                            language = AppLanguage.ZH_CN,
                            blockedNotificationRules = rules
                        ),
                        configuredProviders = emptySet(),
                        activeAiReady = false,
                        apiKeyTestState = ApiKeyTestUiState.Idle,
                        notificationPermissionGranted = true,
                        subPage = subPage,
                        onSubPageChange = { subPage = it },
                        onSelectLanguage = {},
                        onSelectRegion = {},
                        onSelectTimezone = {},
                        onSelectTimeFormat = {},
                        onSelectDefaultCurrency = {},
                        onLoadStoredApiKey = { "" },
                        onSaveProviderConfig = { _, _, _, _, _ -> },
                        onClearProviderKey = { _, _ -> },
                        onTestProviderConnection = { _, _, _, _, _ -> },
                        onListModels = { _, _, _ -> emptyList() },
                        onResetApiKeyTestState = {},
                        onShowMessage = {},
                        onSetHideWidgetAmount = {},
                        onSetAutoRecordEnabled = {},
                        onSetAutoRecordMode = {},
                        onSetCountWalletTransfers = {},
                        onTogglePackage = {},
                        onResetDefaultPackages = {},
                        onAddCustomPackage = {},
                        onAddBlockedNotificationRule = { msg, pkg ->
                            rules = rules + NotificationBlockRule(
                                id = "r-new",
                                messagePattern = msg,
                                packageName = pkg,
                                appLabel = pkg ?: ""
                            )
                        },
                        onUpdateBlockedNotificationRule = { id, msg, pkg ->
                            rules = rules.map {
                                if (it.id == id) it.copy(messagePattern = msg, packageName = pkg) else it
                            }
                        },
                        onDeleteBlockedNotificationRule = { id ->
                            rules = rules.filterNot { it.id == id }
                        },
                        isActivePage = true
                    )
                }
            }
        }

        // Open blocklist subpage from Settings main list
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("open_blocklist_subpage_card"))
        composeRule.onNodeWithTag("open_blocklist_subpage_card").performClick()
        assertEquals(SettingsSubPage.NOTIFICATION_BLOCKLIST, subPage)
        composeRule.onNodeWithTag("blocklist_subpage").assertIsDisplayed()
        composeRule.onNodeWithTag("block_rule_card_r1").assertIsDisplayed()

        // Edit existing rule
        composeRule.onNodeWithTag("edit_block_rule_r1").performClick()
        composeRule.onNodeWithTag("block_rule_message_input").performTextReplacement("TAC Edited OTP Message")
        composeRule.onNodeWithTag("block_rule_save_button").performClick()
        assertEquals("TAC Edited OTP Message", rules.first { it.id == "r1" }.messagePattern)

        // Add new rule
        composeRule.onNodeWithTag("add_block_rule_button").performClick()
        composeRule.onNodeWithTag("block_rule_message_input").performTextInput("Weekly cashback digest")
        composeRule.onNodeWithTag("block_rule_save_button").performClick()
        assertEquals(2, rules.size)
        composeRule.onNodeWithTag("block_rule_card_r-new").assertIsDisplayed()

        // Delete both rules -> empty state appears
        composeRule.onNodeWithTag("delete_block_rule_r1").performClick()
        composeRule.onNodeWithTag("delete_block_rule_r-new").performClick()
        assertTrue(rules.isEmpty())
        composeRule.onNodeWithTag("blocklist_empty_card").assertIsDisplayed()
    }
}
