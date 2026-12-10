package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AutoRecordSettings
import com.example.data.TransactionEntity
import com.example.domain.AiProvider
import com.example.domain.AppLanguage
import com.example.domain.CurrencyCatalog
import com.example.domain.MalaysiaTime
import com.example.domain.RecordSource
import com.example.domain.RegionCatalog
import com.example.domain.TimeFormatMode
import com.example.domain.TimezoneCatalog
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.domain.WidgetDataCalculator
import com.example.ui.i18n.AppResourceAccessor
import com.example.ui.i18n.DisplayConfigResolver
import com.example.ui.i18n.LocalizedContextHelper
import com.example.ui.screens.SettingsSubPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Turn2FeaturesUnitTest {

    @Test
    fun `widget calculator computes today and 7 day totals while excluding pending and transfers`() {
        val today = LocalDate.of(2026, 12, 7)
        fun atDay(daysAgo: Long, hour: Int = 12): Long =
            today.minusDays(daysAgo).atTime(hour, 0).atZone(MalaysiaTime.ZONE_ID).toInstant().toEpochMilli()

        val txns = listOf(
            TransactionEntity(
                id = 1,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.POSTED,
                amountCents = 1250L,
                currency = "MYR",
                merchant = "ABC Mamak",
                category = "餐饮",
                paymentMethod = "Touch 'n Go eWallet",
                timestampMillis = atDay(0, 13),
                source = RecordSource.NOTIFICATION
            ),
            TransactionEntity(
                id = 2,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.POSTED,
                amountCents = 300L,
                currency = "MYR",
                merchant = "停车费",
                category = "交通",
                paymentMethod = "现金",
                timestampMillis = atDay(0, 15),
                source = RecordSource.MANUAL
            ),
            TransactionEntity(
                id = 3,
                type = TransactionType.TRANSFER,
                status = TransactionStatus.POSTED,
                amountCents = 10000L,
                currency = "MYR",
                merchant = "Touch 'n Go 充值",
                category = "充值转账",
                paymentMethod = "Maybank MAE",
                timestampMillis = atDay(0, 10),
                source = RecordSource.NOTIFICATION
            ),
            TransactionEntity(
                id = 4,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.PENDING,
                amountCents = 2890L,
                currency = "MYR",
                merchant = "Village Grocer",
                category = "日用",
                paymentMethod = "Maybank MAE",
                timestampMillis = atDay(0, 16),
                source = RecordSource.NOTIFICATION
            ),
            TransactionEntity(
                id = 5,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.PENDING,
                amountCents = 0L,
                currency = "MYR",
                merchant = "Grab",
                category = "交通",
                paymentMethod = "GrabPay",
                timestampMillis = atDay(1, 9),
                source = RecordSource.NOTIFICATION,
                isAmountUnclear = true
            ),
            TransactionEntity(
                id = 6,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.POSTED,
                amountCents = 2000L,
                currency = "MYR",
                merchant = "Kopitiam",
                category = "餐饮",
                paymentMethod = "现金",
                timestampMillis = atDay(3, 8),
                source = RecordSource.MANUAL
            ),
            TransactionEntity(
                id = 7,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.POSTED,
                amountCents = 5000L,
                currency = "MYR",
                merchant = "Old Mall",
                category = "购物",
                paymentMethod = "银行卡",
                timestampMillis = atDay(8, 12),
                source = RecordSource.RECEIPT
            )
        )

        val snapshot = WidgetDataCalculator.compute(
            transactions = txns,
            today = today,
            zoneId = MalaysiaTime.ZONE_ID
        )

        assertEquals(1550L, snapshot.todayExpenseCents)
        assertEquals(1550L, snapshot.todayExpenseByCurrency["MYR"])
        assertEquals(2, snapshot.todayExpenseCount)

        assertEquals(7, snapshot.last7Days.size)
        assertTrue(snapshot.last7Days.last().isToday)
        assertEquals("今", snapshot.last7Days.last().shortLabel)
        assertEquals(1550L, snapshot.last7Days.last().expenseCents)
        assertEquals(3550L, snapshot.sevenDayTotalCents)

        assertEquals(2, snapshot.pendingCount)
        assertEquals("Village Grocer", snapshot.latestPendingMerchant)
        assertEquals(2890L, snapshot.latestPendingAmountCents)
        assertFalse(snapshot.latestPendingUnclear)
    }

    @Test
    fun `widget calculator shows cleared pending state when no pending bills exist`() {
        val today = LocalDate.of(2026, 12, 7)
        val snapshot = WidgetDataCalculator.compute(
            transactions = emptyList(),
            today = today,
            zoneId = MalaysiaTime.ZONE_ID
        )

        assertEquals(0, snapshot.pendingCount)
        assertNull(snapshot.latestPendingMerchant)
        assertNull(snapshot.latestPendingAmountCents)
        assertEquals(0L, snapshot.todayExpenseCents)
        assertEquals(7, snapshot.last7Days.size)
        assertEquals(0L, snapshot.sevenDayTotalCents)
    }

    @Test
    fun `default settings follow system localization and keep widget amount visible`() {
        val defaults = AutoRecordSettings()
        assertFalse(defaults.hideWidgetAmount)
        assertEquals(AppLanguage.SYSTEM, defaults.language)
        assertEquals(RegionCatalog.SYSTEM_CODE, defaults.regionCode)
        assertEquals(TimezoneCatalog.SYSTEM_ID, defaults.timezoneId)
        assertEquals(TimeFormatMode.SYSTEM, defaults.timeFormat)
        assertEquals(CurrencyCatalog.DEFAULT_CODE, defaults.defaultCurrency)
    }

    @Test
    fun `xml resources cover all 6 languages and settings subpages`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val targetLanguages = listOf(
            AppLanguage.ZH_CN,
            AppLanguage.ZH_TW,
            AppLanguage.EN,
            AppLanguage.MS,
            AppLanguage.ID,
            AppLanguage.TH
        )

        fun accessorFor(lang: AppLanguage): AppResourceAccessor {
            val settings = AutoRecordSettings(language = lang)
            val cfg = DisplayConfigResolver.resolve(baseContext, settings, Locale.US)
            val locCtx = LocalizedContextHelper.createLocalizedContext(baseContext, cfg.resolvedLanguage)
            return AppResourceAccessor(locCtx, cfg)
        }

        val zhCn = accessorFor(AppLanguage.ZH_CN)
        val zhTw = accessorFor(AppLanguage.ZH_TW)
        val en = accessorFor(AppLanguage.EN)
        val ms = accessorFor(AppLanguage.MS)
        val id = accessorFor(AppLanguage.ID)
        val th = accessorFor(AppLanguage.TH)

        assertEquals("随手记", zhCn.str(R.string.app_brand_title))
        assertEquals("隨手記", zhTw.str(R.string.app_brand_title))
        assertEquals("SnapLedger", en.str(R.string.app_brand_title))
        assertEquals("SnapLedger", ms.str(R.string.app_brand_title))
        assertEquals("SnapLedger", id.str(R.string.app_brand_title))
        assertEquals("SnapLedger", th.str(R.string.app_brand_title))

        assertEquals("餐饮", zhCn.categoryLabel("餐饮"))
        assertEquals("餐飲", zhTw.categoryLabel("餐饮"))
        assertEquals("Food & Dining", en.categoryLabel("餐饮"))
        assertEquals("Makanan", ms.categoryLabel("餐饮"))
        assertEquals("Makanan", id.categoryLabel("餐饮"))
        assertEquals("อาหารและเครื่องดื่ม", th.categoryLabel("餐饮"))

        assertEquals(9, SettingsSubPage.entries.size)
        assertTrue(SettingsSubPage.LANGUAGE in SettingsSubPage.entries)
        assertTrue(SettingsSubPage.REGION in SettingsSubPage.entries)
        assertTrue(SettingsSubPage.TIMEZONE in SettingsSubPage.entries)
        assertTrue(SettingsSubPage.DEFAULT_CURRENCY in SettingsSubPage.entries)
        assertTrue(SettingsSubPage.THEME in SettingsSubPage.entries)
        assertTrue(SettingsSubPage.MONITORED_APPS in SettingsSubPage.entries)
        assertTrue(SettingsSubPage.NOTIFICATION_BLOCKLIST in SettingsSubPage.entries)
        assertTrue(SettingsSubPage.GEMINI_API_KEY in SettingsSubPage.entries)

        targetLanguages.forEach { lang ->
            val res = accessorFor(lang)
            AiProvider.entries.forEach { provider ->
                assertEquals(4, res.apiKeyTutorialSteps(provider).size)
            }
        }

        val today = LocalDate.of(2026, 12, 7)
        val enSnapshot = WidgetDataCalculator.compute(
            transactions = emptyList(),
            today = today,
            zoneId = MalaysiaTime.ZONE_ID,
            todayBarLabel = en.str(R.string.widget_today_bar_label),
            weekdayLabelProvider = { day: DayOfWeek -> en.weekdayNarrowLabel(day) }
        )
        val msSnapshot = WidgetDataCalculator.compute(
            transactions = emptyList(),
            today = today,
            zoneId = MalaysiaTime.ZONE_ID,
            todayBarLabel = ms.str(R.string.widget_today_bar_label),
            weekdayLabelProvider = { day: DayOfWeek -> ms.weekdayNarrowLabel(day) }
        )
        assertEquals("Today", enSnapshot.last7Days.last().shortLabel)
        assertEquals("Kini", msSnapshot.last7Days.last().shortLabel)
    }
}
