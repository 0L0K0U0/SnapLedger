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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.TransactionEntity
import com.example.domain.AutoRecordMode
import com.example.domain.MalaysiaTime
import com.example.domain.TransactionStatus
import com.example.notification.NotificationPermissionHelper
import com.example.ui.LedgerViewModel
import com.example.ui.ReceiptScanState
import com.example.ui.components.DuplicateMatchDialog
import com.example.ui.components.FloatingLiquidNavOverlay
import com.example.ui.components.FloatingNavController
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsForLanguage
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
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "首页", Icons.Filled.Home, Icons.Outlined.Home),
    BILLS("bills", "账单", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    STATS("stats", "统计", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    SETTINGS("settings", "设置", Icons.Filled.Settings, Icons.Outlined.Settings)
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

        // Target 120Hz (or highest supported refresh rate) on capable devices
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
    val density = LocalDensity.current
    val transactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val summary by viewModel.monthlySummary.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val configuredProviders by viewModel.configuredProviders.collectAsStateWithLifecycle()
    val activeAiReady by viewModel.activeAiReady.collectAsStateWithLifecycle()
    val apiKeyTestState by viewModel.apiKeyTestState.collectAsStateWithLifecycle()
    val glassTransparency by viewModel.effectiveGlassTransparency.collectAsStateWithLifecycle()
    val notificationGranted by viewModel.notificationPermissionGranted.collectAsStateWithLifecycle()
    val postNotificationGranted by viewModel.postNotificationPermissionGranted.collectAsStateWithLifecycle()
    val receiptScanState by viewModel.receiptScanState.collectAsStateWithLifecycle()
    val pendingDuplicate by viewModel.pendingDuplicate.collectAsStateWithLifecycle()
    val sentenceState by viewModel.sentenceState.collectAsStateWithLifecycle()
    val queryState by viewModel.queryState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var settingsSubPage by rememberSaveable { mutableStateOf(SettingsSubPage.MAIN) }
    var selectedDateFilter by remember { mutableStateOf<LocalDate?>(null) }
    var showManualSheet by rememberSaveable { mutableStateOf(false) }
    var showSentenceSheet by rememberSaveable { mutableStateOf(false) }
    var showPendingSheet by rememberSaveable { mutableStateOf(false) }
    var focusedPendingTxId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showScanChooser by rememberSaveable { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }

    val appStrings = remember(settings.language) { stringsForLanguage(settings.language) }

    // Shared Floating Liquid Glass Navigation Controller across all tabs
    val navController = remember { FloatingNavController() }

    val snackbarHostState = remember { SnackbarHostState() }

    // Refresh notification listener permission & desktop widgets on resume
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshNotificationPermission()
        WidgetUpdater.refreshAllAsync(context)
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
                selectedDateFilter = MalaysiaTime.today()
                currentTab = AppTab.BILLS
            }
            WidgetIntents.ACTION_OPEN_DATE_BILLS -> {
                selectedDateFilter = cmd.date ?: MalaysiaTime.today()
                currentTab = AppTab.BILLS
            }
            WidgetIntents.ACTION_OPEN_SCAN_RECEIPT -> {
                currentTab = AppTab.HOME
                showScanChooser = true
            }
            WidgetIntents.ACTION_OPEN_MANUAL_ENTRY -> {
                currentTab = AppTab.HOME
                showManualSheet = true
            }
            WidgetIntents.ACTION_OPEN_SENTENCE_ENTRY -> {
                currentTab = AppTab.HOME
                viewModel.resetSentenceState()
                showSentenceSheet = true
            }
            WidgetIntents.ACTION_OPEN_PENDING_REVIEW -> {
                currentTab = AppTab.HOME
                focusedPendingTxId = null
                showPendingSheet = true
            }
            WidgetIntents.ACTION_OPEN_PENDING_TX -> {
                val txId = cmd.transactionId
                if (txId != null) {
                    val tx = viewModel.getTransactionById(txId)
                    when {
                        tx == null -> viewModel.showMessage(appStrings.pendingNotification.notFoundToast)
                        tx.status == TransactionStatus.PENDING -> {
                            currentTab = AppTab.HOME
                            focusedPendingTxId = tx.id
                            showPendingSheet = true
                        }
                        else -> {
                            viewModel.showMessage(appStrings.pendingNotification.alreadyPostedToast)
                            editingTransaction = tx
                        }
                    }
                } else {
                    currentTab = AppTab.HOME
                    focusedPendingTxId = null
                    showPendingSheet = true
                }
            }
        }
        onConsumeWidgetCommand()
    }

    // Back press switches tab to HOME without expanding collapsed nav
    BackHandler(enabled = currentTab != AppTab.HOME) {
        navController.onDismissMenu()
        currentTab = AppTab.HOME
    }

    // Camera capture URI state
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
            viewModel.showMessage("未授予相机权限，您仍可使用「截图/相册」导入收据。")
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

    CompositionLocalProvider(LocalAppStrings provides appStrings) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                Box(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 86.dp)
                ) {
                    SnackbarHost(hostState = snackbarHostState)
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavigationRail) {
                        NavigationRail {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val tabLabel = when (tab) {
                                    AppTab.HOME -> appStrings.tabHome
                                    AppTab.BILLS -> appStrings.tabBills
                                    AppTab.STATS -> appStrings.tabStats
                                    AppTab.SETTINGS -> appStrings.tabSettings
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab != AppTab.BILLS) selectedDateFilter = null
                                        if (tab == AppTab.SETTINGS) settingsSubPage = SettingsSubPage.MAIN
                                        currentTab = tab
                                    },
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

                    // PointerEventPass.Initial captures real user finger drag on ANY screen (scrollable or short/non-scrollable),
                    // while ignoring tab switches, data updates, and programmatic scrolls.
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .pointerInput(useNavigationRail) {
                                if (useNavigationRail) return@pointerInput
                                awaitPointerEventScope {
                                    var activePointerId: Long? = null
                                    var lastY = 0f
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull() ?: continue
                                        if (change.pressed) {
                                            if (activePointerId != change.id.value) {
                                                activePointerId = change.id.value
                                                lastY = change.position.y
                                                navController.onTouchStart()
                                            } else {
                                                val dyPx = change.position.y - lastY
                                                lastY = change.position.y
                                                if (dyPx != 0f) {
                                                    val dyDp = with(density) { dyPx.toDp().value }
                                                    navController.onDragDeltaDp(dyDp)
                                                }
                                            }
                                        } else {
                                            activePointerId = null
                                        }
                                    }
                                }
                            }
                    ) {
                        when (currentTab) {
                            AppTab.HOME -> HomeScreen(
                                summary = summary,
                                transactions = transactions,
                                settings = settings,
                                glassTransparencyPercent = glassTransparency,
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
                                onOpenSettings = {
                                    settingsSubPage = SettingsSubPage.MAIN
                                    currentTab = AppTab.SETTINGS
                                },
                                onOpenAllBills = {
                                    selectedDateFilter = null
                                    currentTab = AppTab.BILLS
                                },
                                onTransactionClick = { editingTransaction = it }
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
                                            putExtra(Intent.EXTRA_SUBJECT, "随手记账单导出 CSV")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "导出 CSV 账单"))
                                    }
                                }
                            )

                            AppTab.STATS -> StatsScreen(
                                summary = summary,
                                queryState = queryState,
                                onRunQuery = viewModel::runNaturalQuery,
                                onOpenApiKeySettings = {
                                    currentTab = AppTab.SETTINGS
                                    settingsSubPage = SettingsSubPage.GEMINI_API_KEY
                                },
                                onTransactionClick = { editingTransaction = it }
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                configuredProviders = configuredProviders,
                                activeAiReady = activeAiReady,
                                apiKeyTestState = apiKeyTestState,
                                glassTransparencyPercent = glassTransparency,
                                notificationPermissionGranted = notificationGranted,
                                postNotificationGranted = postNotificationGranted,
                                onRequestPostNotificationPermission = requestOrManagePostNotifications,
                                subPage = settingsSubPage,
                                onSubPageChange = { settingsSubPage = it },
                                onSelectLanguage = viewModel::setAppLanguage,
                                onLoadStoredApiKey = viewModel::loadStoredApiKey,
                                onSaveProviderConfig = viewModel::saveProviderConfig,
                                onClearProviderKey = viewModel::clearProviderKey,
                                onTestProviderConnection = viewModel::testProviderConnection,
                                onListModels = viewModel::listProviderModels,
                                onResetApiKeyTestState = viewModel::resetApiKeyTestState,
                                onShowMessage = viewModel::showMessage,
                                onGlassTransparencyChange = viewModel::updateGlassTransparency,
                                onSetHideWidgetAmount = viewModel::setHideWidgetAmount,
                                onSetAutoRecordEnabled = viewModel::setAutoRecordEnabled,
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
                                onAddCustomPackage = viewModel::addCustomPackage
                            )
                        }
                    }
                }

                if (!useNavigationRail) {
                    FloatingLiquidNavOverlay(
                        currentTab = currentTab,
                        navController = navController,
                        transparencyPercent = glassTransparency,
                        onSelectTab = { newTab ->
                            if (newTab != AppTab.BILLS) selectedDateFilter = null
                            if (newTab == AppTab.SETTINGS) settingsSubPage = SettingsSubPage.MAIN
                            currentTab = newTab
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }

    if (showScanChooser) {
        ScanSourceChooserDialog(
            transparencyPercent = glassTransparency,
            onTakePhoto = handleTakePhoto,
            onPickGallery = handlePickGallery,
            onDismiss = { showScanChooser = false }
        )
    }

    if (showManualSheet) {
        ManualEntrySheet(
            transparencyPercent = glassTransparency,
            onSave = { type, amountCents, merchant, category, method, ts, note ->
                viewModel.saveManualTransaction(type, amountCents, merchant, category, method, ts, note)
            },
            onDismiss = { showManualSheet = false }
        )
    }

    if (showSentenceSheet) {
        SentenceEntrySheet(
            sentenceState = sentenceState,
            transparencyPercent = glassTransparency,
            onParseSentence = viewModel::parseSentence,
            onConfirmItems = { items ->
                viewModel.confirmSentenceItems(items)
                showSentenceSheet = false
            },
            onOpenApiKeySettings = {
                currentTab = AppTab.SETTINGS
                settingsSubPage = SettingsSubPage.GEMINI_API_KEY
            },
            onDismiss = { showSentenceSheet = false }
        )
    }

    if (receiptScanState !is ReceiptScanState.Idle) {
        ReceiptScanSheet(
            state = receiptScanState,
            transparencyPercent = glassTransparency,
            onSaveReview = { amountCents, merchant, category, type, method, ts, ref, imgUri, note ->
                viewModel.submitReceiptReview(
                    amountCents = amountCents,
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
                currentTab = AppTab.SETTINGS
                settingsSubPage = SettingsSubPage.GEMINI_API_KEY
            },
            onDismiss = viewModel::dismissReceiptScan
        )
    }

    pendingDuplicate?.let { dup ->
        DuplicateMatchDialog(
            pending = dup,
            transparencyPercent = glassTransparency,
            onAttachToExisting = { viewModel.attachReceiptToDuplicate {} },
            onSaveAsSeparate = { viewModel.saveReceiptAsSeparate {} },
            onDismiss = viewModel::dismissDuplicateDialog
        )
    }

    if (showPendingSheet) {
        val pendingList = transactions.filter { it.status == TransactionStatus.PENDING }
        PendingReviewSheet(
            pendingTransactions = pendingList,
            focusedTransactionId = focusedPendingTxId,
            onShowAllPending = { focusedPendingTxId = null },
            transparencyPercent = glassTransparency,
            onConfirmPending = viewModel::confirmPending,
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
            transparencyPercent = glassTransparency,
            onUpdate = viewModel::updateTransaction,
            onDelete = viewModel::deleteTransaction,
            onDismiss = { editingTransaction = null }
        )
    }
    }
}
