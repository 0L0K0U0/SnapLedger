package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.TransactionEntity
import com.example.domain.AutoRecordMode
import com.example.domain.LedgerTime
import com.example.domain.TransactionStatus
import com.example.notification.NotificationPermissionHelper
import com.example.ui.LedgerViewModel
import com.example.ui.ReceiptScanState
import com.example.ui.components.AppBottomNavBar
import com.example.ui.components.DuplicateMatchDialog
import com.example.ui.i18n.AppResourceAccessor
import com.example.ui.i18n.LocalAppRes
import com.example.ui.i18n.LocalDisplayConfig
import com.example.ui.i18n.LocalizedContextHelper
import com.example.ui.screens.BillsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SettingsSubPage
import com.example.ui.screens.StatsScreen
import com.example.ui.sheets.ManualEntrySheet
import com.example.ui.sheets.PendingReviewSheet
import com.example.ui.sheets.ReceiptScanSheet
import com.example.ui.sheets.ScanSourceChooserDialog
import com.example.ui.sheets.SentenceEntrySheet
import com.example.ui.sheets.TransactionEditSheet
import com.example.ui.theme.SuishoujiTheme
import com.example.util.ImageStorageHelper
import com.example.widget.WidgetIntents
import com.example.widget.WidgetUpdater
import java.time.LocalDate

enum class AppTab(
    val routeId: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", Icons.Filled.Home, Icons.Outlined.Home),
    BILLS("bills", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    STATS("stats", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    SETTINGS("settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

data class WidgetLaunchCommand(
    val action: String,
    val date: LocalDate? = null,
    val transactionId: Long? = null,
    val seq: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {

    private var pendingWidgetCommand by mutableStateOf<WidgetLaunchCommand?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestOptimalRefreshRate()
        handleWidgetIntent(intent)
        WidgetUpdater.refreshAllAsync(applicationContext)

        enableEdgeToEdge()
        setContent {
            SuishoujiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SuishoujiApp(
                        widgetCommand = pendingWidgetCommand,
                        onConsumeWidgetCommand = { pendingWidgetCommand = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        val action = intent?.getStringExtra(WidgetIntents.EXTRA_WIDGET_ACTION) ?: return
        val dateStr = intent.getStringExtra(WidgetIntents.EXTRA_WIDGET_DATE)
        val parsedDate = dateStr?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val txId = intent.getLongExtra(WidgetIntents.EXTRA_PENDING_TX_ID, -1L).takeIf { it > 0L }
        pendingWidgetCommand = WidgetLaunchCommand(
            action = action,
            date = parsedDate,
            transactionId = txId
        )
        intent.removeExtra(WidgetIntents.EXTRA_WIDGET_ACTION)
        intent.removeExtra(WidgetIntents.EXTRA_WIDGET_DATE)
        intent.removeExtra(WidgetIntents.EXTRA_PENDING_TX_ID)
    }

    private fun requestOptimalRefreshRate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val activeDisplay: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val currentMode = activeDisplay?.mode ?: return
            val bestMode = activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
            if (bestMode != null && bestMode.modeId != currentMode.modeId) {
                val attrs = window.attributes
                attrs.preferredDisplayModeId = bestMode.modeId
                window.attributes = attrs
            }
        }
    }
}

@Composable
fun SuishoujiApp(
    viewModel: LedgerViewModel = viewModel(),
    widgetCommand: WidgetLaunchCommand? = null,
    onConsumeWidgetCommand: () -> Unit = {}
) {
    val context = LocalContext.current
    val transactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val summary by viewModel.monthlySummary.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val displayConfig by viewModel.displayConfig.collectAsStateWithLifecycle()
    val configuredProviders by viewModel.configuredProviders.collectAsStateWithLifecycle()
    val activeAiReady by viewModel.activeAiReady.collectAsStateWithLifecycle()
    val apiKeyTestState by viewModel.apiKeyTestState.collectAsStateWithLifecycle()
    val notificationGranted by viewModel.notificationPermissionGranted.collectAsStateWithLifecycle()
    val postNotificationGranted by viewModel.postNotificationPermissionGranted.collectAsStateWithLifecycle()
    val receiptScanState by viewModel.receiptScanState.collectAsStateWithLifecycle()
    val pendingDuplicate by viewModel.pendingDuplicate.collectAsStateWithLifecycle()
    val sentenceState by viewModel.sentenceState.collectAsStateWithLifecycle()
    val queryState by viewModel.queryState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val isCheckingNotifications by viewModel.isCheckingNotifications.collectAsStateWithLifecycle()

    val pagerState = rememberPagerState(initialPage = AppTab.HOME.ordinal) { AppTab.entries.size }
    val coroutineScope = rememberCoroutineScope()
    val currentTab = AppTab.entries[pagerState.currentPage]
    var settingsSubPage by rememberSaveable { mutableStateOf(SettingsSubPage.MAIN) }
    var selectedDateFilter by remember { mutableStateOf<LocalDate?>(null) }
    var showManualSheet by rememberSaveable { mutableStateOf(false) }
    var showSentenceSheet by rememberSaveable { mutableStateOf(false) }
    var showPendingSheet by rememberSaveable { mutableStateOf(false) }
    var focusedPendingTxId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showScanChooser by rememberSaveable { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }

    val navigateToTab: (AppTab) -> Unit = { newTab ->
        if (newTab != AppTab.BILLS) selectedDateFilter = null
        if (newTab == AppTab.SETTINGS) settingsSubPage = SettingsSubPage.MAIN
        coroutineScope.launch {
            pagerState.animateScrollToPage(newTab.ordinal)
        }
    }

    val localizedContext = remember(context, displayConfig.resolvedLanguage) {
        LocalizedContextHelper.createLocalizedContext(context, displayConfig.resolvedLanguage)
    }
    val appRes = remember(localizedContext, displayConfig) {
        AppResourceAccessor(localizedContext, displayConfig)
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshNotificationPermission()
        WidgetUpdater.refreshAllAsync(context)
    }

    LaunchedEffect(pagerState) {
        var lastSettledPage = pagerState.settledPage
        snapshotFlow { pagerState.settledPage }.collect { settledPage ->
            val previousTab = AppTab.entries.getOrNull(lastSettledPage)
            val settledTab = AppTab.entries.getOrNull(settledPage)
            if (previousTab == AppTab.BILLS && settledTab != AppTab.BILLS) {
                selectedDateFilter = null
            }
            if (previousTab == AppTab.SETTINGS && settledTab != AppTab.SETTINGS) {
                settingsSubPage = SettingsSubPage.MAIN
            }
            lastSettledPage = settledPage
        }
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(widgetCommand?.seq) {
        val cmd = widgetCommand ?: return@LaunchedEffect
        when (cmd.action) {
            WidgetIntents.ACTION_OPEN_TODAY_BILLS -> {
                selectedDateFilter = LedgerTime.today(displayConfig.zoneId)
                pagerState.scrollToPage(AppTab.BILLS.ordinal)
            }
            WidgetIntents.ACTION_OPEN_DATE_BILLS -> {
                selectedDateFilter = cmd.date ?: LedgerTime.today(displayConfig.zoneId)
                pagerState.scrollToPage(AppTab.BILLS.ordinal)
            }
            WidgetIntents.ACTION_OPEN_SCAN_RECEIPT -> {
                pagerState.scrollToPage(AppTab.HOME.ordinal)
                showScanChooser = true
            }
            WidgetIntents.ACTION_OPEN_MANUAL_ENTRY -> {
                pagerState.scrollToPage(AppTab.HOME.ordinal)
                showManualSheet = true
            }
            WidgetIntents.ACTION_OPEN_SENTENCE_ENTRY -> {
                pagerState.scrollToPage(AppTab.HOME.ordinal)
                viewModel.resetSentenceState()
                showSentenceSheet = true
            }
            WidgetIntents.ACTION_OPEN_PENDING_REVIEW -> {
                pagerState.scrollToPage(AppTab.HOME.ordinal)
                focusedPendingTxId = null
                showPendingSheet = true
            }
            WidgetIntents.ACTION_OPEN_PENDING_TX -> {
                val txId = cmd.transactionId
                if (txId != null) {
                    val tx = viewModel.getTransactionById(txId)
                    when {
                        tx == null -> viewModel.showMessage(appRes.str(R.string.notif_not_found_toast))
                        tx.status == TransactionStatus.PENDING -> {
                            pagerState.scrollToPage(AppTab.HOME.ordinal)
                            focusedPendingTxId = tx.id
                            showPendingSheet = true
                        }
                        else -> {
                            viewModel.showMessage(appRes.str(R.string.notif_already_posted_toast))
                            editingTransaction = tx
                        }
                    }
                } else {
                    pagerState.scrollToPage(AppTab.HOME.ordinal)
                    focusedPendingTxId = null
                    showPendingSheet = true
                }
            }
        }
        onConsumeWidgetCommand()
    }

    BackHandler(enabled = currentTab != AppTab.HOME) {
        navigateToTab(AppTab.HOME)
    }

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            viewModel.processReceiptUri(uri)
        }
    }

    val launchCamera = {
        val (uri, _) = ImageStorageHelper.createCameraCaptureUri(context)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCamera()
        } else {
            viewModel.showMessage(appRes.str(R.string.msg_camera_permission_denied))
        }
    }

    val handleTakePhoto = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.processReceiptUri(it) }
    }

    val postNotificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshNotificationPermission()
    }

    val requestOrManagePostNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationPermissionHelper.isPostNotificationsGranted(context)
        ) {
            postNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            NotificationPermissionHelper.openAppNotificationSettings(context)
        }
    }

    val handlePickGallery = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    CompositionLocalProvider(
        LocalDisplayConfig provides displayConfig,
        LocalAppRes provides appRes
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail) {
                        AppBottomNavBar(
                            currentTab = currentTab,
                            onSelectTab = navigateToTab
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val tabLabel = when (tab) {
                                    AppTab.HOME -> appRes.str(R.string.tab_home)
                                    AppTab.BILLS -> appRes.str(R.string.tab_bills)
                                    AppTab.STATS -> appRes.str(R.string.tab_stats)
                                    AppTab.SETTINGS -> appRes.str(R.string.tab_settings)
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tabLabel
                                        )
                                    },
                                    label = { Text(tabLabel) },
                                    modifier = Modifier.testTag("nav_${tab.routeId}")
                                )
                            }
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        userScrollEnabled = currentTab != AppTab.SETTINGS || settingsSubPage == SettingsSubPage.MAIN,
                        key = { AppTab.entries[it].routeId },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .testTag("main_horizontal_pager")
                    ) { page ->
                        when (AppTab.entries[page]) {
                            AppTab.HOME -> HomeScreen(
                                summary = summary,
                                transactions = transactions,
                                settings = settings,
                                notificationPermissionGranted = notificationGranted,
                                onPreviousMonth = viewModel::previousMonth,
                                onNextMonth = viewModel::nextMonth,
                                onTakePhotoClick = handleTakePhoto,
                                onPickGalleryClick = handlePickGallery,
                                onManualEntryClick = { showManualSheet = true },
                                onSentenceEntryClick = {
                                    viewModel.resetSentenceState()
                                    showSentenceSheet = true
                                },
                                onOpenPendingQueue = {
                                    focusedPendingTxId = null
                                    showPendingSheet = true
                                },
                                onTogglePauseAutoRecord = viewModel::setAutoRecordEnabled,
                                onToggleMonthlyAmounts = viewModel::toggleMonthlyAmounts,
                                onOpenSettings = { navigateToTab(AppTab.SETTINGS) },
                                onOpenAllBills = {
                                    selectedDateFilter = null
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(AppTab.BILLS.ordinal)
                                    }
                                },
                                onTransactionClick = { editingTransaction = it },
                                isCheckingNotifications = isCheckingNotifications,
                                onCheckNotificationsNow = viewModel::checkNotificationsNow
                            )

                            AppTab.BILLS -> BillsScreen(
                                transactions = transactions,
                                selectedDateFilter = selectedDateFilter,
                                onClearDateFilter = { selectedDateFilter = null },
                                onTransactionClick = { editingTransaction = it },
                                onExportCsv = { listToExport ->
                                    val uri = viewModel.createCsvExportUri(listToExport)
                                    if (uri != null) {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/csv"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_SUBJECT, appRes.str(R.string.export_csv_subject))
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, appRes.str(R.string.export_csv_chooser))
                                        )
                                    }
                                }
                            )

                            AppTab.STATS -> StatsScreen(
                                summary = summary,
                                queryState = queryState,
                                onRunQuery = viewModel::runNaturalQuery,
                                onOpenApiKeySettings = {
                                    settingsSubPage = SettingsSubPage.GEMINI_API_KEY
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(AppTab.SETTINGS.ordinal)
                                    }
                                },
                                onTransactionClick = { editingTransaction = it }
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                configuredProviders = configuredProviders,
                                activeAiReady = activeAiReady,
                                apiKeyTestState = apiKeyTestState,
                                notificationPermissionGranted = notificationGranted,
                                postNotificationGranted = postNotificationGranted,
                                onRequestPostNotificationPermission = requestOrManagePostNotifications,
                                subPage = settingsSubPage,
                                onSubPageChange = { settingsSubPage = it },
                                onSelectLanguage = viewModel::setAppLanguage,
                                onSelectRegion = viewModel::setRegionCode,
                                onSelectTimezone = viewModel::setTimezoneId,
                                onSelectTimeFormat = viewModel::setTimeFormat,
                                onSelectDefaultCurrency = viewModel::setDefaultCurrency,
                                onLoadStoredApiKey = viewModel::loadStoredApiKey,
                                onSaveProviderConfig = viewModel::saveProviderConfig,
                                onClearProviderKey = viewModel::clearProviderKey,
                                onTestProviderConnection = viewModel::testProviderConnection,
                                onListModels = viewModel::listProviderModels,
                                onResetApiKeyTestState = viewModel::resetApiKeyTestState,
                                onShowMessage = viewModel::showMessage,
                                onSetHideWidgetAmount = viewModel::setHideWidgetAmount,
                                onSetAutoRecordEnabled = viewModel::setAutoRecordEnabled,
                                onSetCountWalletTransfers = viewModel::setCountWalletTransfersInTotals,
                                onSetAutoRecordMode = { mode ->
                                    viewModel.setAutoRecordMode(mode)
                                    if (mode == AutoRecordMode.CONFIRM_FIRST &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !NotificationPermissionHelper.isPostNotificationsGranted(context)
                                    ) {
                                        postNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onTogglePackage = viewModel::toggleMonitoredPackage,
                                onResetDefaultPackages = viewModel::resetMonitoredPackages,
                                onAddCustomPackage = viewModel::addCustomPackage,
                                onAddBlockedNotificationRule = viewModel::addBlockedNotificationRule,
                                onUpdateBlockedNotificationRule = viewModel::updateBlockedNotificationRule,
                                onDeleteBlockedNotificationRule = viewModel::deleteBlockedNotificationRule,
                                isCheckingNotifications = isCheckingNotifications,
                                onCheckNotificationsNow = viewModel::checkNotificationsNow,
                                isActivePage = currentTab == AppTab.SETTINGS
                            )
                        }
                    }
                }
            }

            if (showScanChooser) {
                ScanSourceChooserDialog(
                    onTakePhoto = handleTakePhoto,
                    onPickGallery = handlePickGallery,
                    onDismiss = { showScanChooser = false }
                )
            }

            if (showManualSheet) {
                ManualEntrySheet(
                    onSave = { type, amountCents, currency, merchant, category, method, ts, note ->
                        viewModel.saveManualTransaction(
                            type = type,
                            amountCents = amountCents,
                            currency = currency,
                            merchant = merchant,
                            category = category,
                            paymentMethod = method,
                            timestampMillis = ts,
                            note = note
                        )
                    },
                    onDismiss = { showManualSheet = false }
                )
            }

            if (showSentenceSheet) {
                SentenceEntrySheet(
                    sentenceState = sentenceState,
                    onParseSentence = viewModel::parseSentence,
                    onConfirmItems = { items ->
                        viewModel.confirmSentenceItems(items)
                        showSentenceSheet = false
                    },
                    onOpenApiKeySettings = {
                        settingsSubPage = SettingsSubPage.GEMINI_API_KEY
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(AppTab.SETTINGS.ordinal)
                        }
                    },
                    onDismiss = { showSentenceSheet = false }
                )
            }

            if (receiptScanState !is ReceiptScanState.Idle) {
                ReceiptScanSheet(
                    state = receiptScanState,
                    onSaveReview = { amountCents, currency, merchant, category, type, method, ts, ref, imgUri, note ->
                        viewModel.submitReceiptReview(
                            amountCents = amountCents,
                            currency = currency,
                            merchant = merchant,
                            category = category,
                            type = type,
                            paymentMethod = method,
                            timestampMillis = ts,
                            transactionRef = ref,
                            receiptImageUri = imgUri,
                            note = note,
                            onSaved = {}
                        )
                    },
                    onOpenApiKeySettings = {
                        settingsSubPage = SettingsSubPage.GEMINI_API_KEY
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(AppTab.SETTINGS.ordinal)
                        }
                    },
                    onDismiss = viewModel::dismissReceiptScan
                )
            }

            pendingDuplicate?.let { dup ->
                DuplicateMatchDialog(
                    pending = dup,
                    onAttachToExisting = { viewModel.attachReceiptToDuplicate {} },
                    onSaveAsSeparate = { viewModel.saveReceiptAsSeparate {} },
                    onDismiss = viewModel::dismissDuplicateDialog
                )
            }

            if (showPendingSheet) {
                val pendingList = transactions.filter { it.status == TransactionStatus.PENDING }
                PendingReviewSheet(
                    pendingTransactions = pendingList,
                    allTransactions = transactions,
                    focusedTransactionId = focusedPendingTxId,
                    onShowAllPending = { focusedPendingTxId = null },
                    onConfirmPending = viewModel::confirmPending,
                    onConfirmWalletTransfer = viewModel::confirmWalletTransfer,
                    onBlockPending = viewModel::blockPendingNotification,
                    onDeletePending = viewModel::deleteTransaction,
                    onDismiss = {
                        showPendingSheet = false
                        focusedPendingTxId = null
                    }
                )
            }

            editingTransaction?.let { tx ->
                TransactionEditSheet(
                    transaction = tx,
                    onUpdate = viewModel::updateTransaction,
                    onDelete = viewModel::deleteTransaction,
                    onDismiss = { editingTransaction = null }
                )
            }
        }
    }
}
