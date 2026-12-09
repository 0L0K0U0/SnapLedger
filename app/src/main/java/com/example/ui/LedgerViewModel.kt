package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.AiRepository
import com.example.ai.ConnectionTestOutcome
import com.example.ai.GeminiApiException
import com.example.ai.GeminiErrorCategory
import com.example.ai.MissingApiKeyException
import com.example.ai.VisionNotSupportedException
import com.example.data.AndroidApiKeySecureStore
import com.example.data.AppDatabase
import com.example.data.AutoRecordSettings
import com.example.data.SettingsRepository
import com.example.data.TransactionEntity
import com.example.data.TransactionRepository
import com.example.domain.AiProvider
import com.example.domain.AppLanguage
import com.example.domain.AutoRecordMode
import com.example.domain.CurrencyCatalog
import com.example.domain.DuplicateCandidate
import com.example.domain.LedgerDisplayConfig
import com.example.domain.LedgerQueryAnswer
import com.example.domain.LedgerQueryExecutor
import com.example.domain.LedgerTime
import com.example.domain.MalaysianPaymentApps
import com.example.domain.NotificationBlockMatcher
import com.example.domain.NotificationBlockRule
import com.example.domain.ParsedSentenceItem
import com.example.domain.ReceiptParseResult
import com.example.domain.RecordSource
import com.example.domain.TimeFormatMode
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.domain.WalletTransfers
import com.example.notification.NotificationPermissionHelper
import com.example.notification.NotificationScanOutcome
import com.example.notification.PaymentNotificationListenerService
import com.example.notification.PendingTransactionNotifier
import com.example.ui.i18n.AppResourceAccessor
import com.example.ui.i18n.DisplayConfigResolver
import com.example.ui.i18n.LocalizedContextHelper
import com.example.util.ImageStorageHelper
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

private const val TAG = "LedgerViewModel"

sealed interface ReceiptScanState {
    data object Idle : ReceiptScanState
    data class Recognizing(val imageUri: String) : ReceiptScanState
    data class Review(
        val imageUri: String,
        val parsed: ReceiptParseResult,
        val errorNotice: String? = null,
        val missingApiKey: Boolean = false
    ) : ReceiptScanState
}

sealed interface SentenceParseState {
    data object Idle : SentenceParseState
    data object Parsing : SentenceParseState
    data class DraftReady(
        val items: List<ParsedSentenceItem>,
        val notice: String? = null,
        val missingApiKey: Boolean = false
    ) : SentenceParseState
    data class Error(val message: String) : SentenceParseState
}

sealed interface QueryUiState {
    data object Idle : QueryUiState
    data object Searching : QueryUiState
    data class Answered(
        val answer: LedgerQueryAnswer,
        val usedOfflineFallback: Boolean,
        val missingApiKey: Boolean = false
    ) : QueryUiState
    data class Error(val message: String) : QueryUiState
}

sealed interface ApiKeyTestUiState {
    data object Idle : ApiKeyTestUiState
    data object Testing : ApiKeyTestUiState
    data class Success(
        val provider: AiProvider,
        val modelName: String,
        val latencyMs: Long,
        val receipt: Boolean
    ) : ApiKeyTestUiState
    data class Failure(
        val provider: AiProvider,
        val category: GeminiErrorCategory,
        val httpStatus: Int? = null
    ) : ApiKeyTestUiState
}

data class PendingReceiptSave(
    val amountCents: Long,
    val currency: String,
    val merchant: String,
    val category: String,
    val type: TransactionType,
    val paymentMethod: String,
    val timestampMillis: Long,
    val transactionRef: String?,
    val receiptImageUri: String?,
    val note: String,
    val duplicate: DuplicateCandidate
)

data class CategoryBreakdownItem(
    val category: String,
    val amountCents: Long,
    val ratio: Float,
    val count: Int
)

data class CurrencySummary(
    val currency: String,
    val incomeCents: Long = 0L,
    val expenseCents: Long = 0L,
    val balanceCents: Long = 0L,
    val transferCents: Long = 0L,
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val paymentBreakdown: List<CategoryBreakdownItem> = emptyList()
)

data class MonthlySummary(
    val yearMonth: YearMonth = LedgerTime.currentYearMonth(),
    val defaultCurrency: String = CurrencyCatalog.DEFAULT_CODE,
    val currencySummaries: List<CurrencySummary> = emptyList(),
    val incomeCents: Long = 0L,
    val expenseCents: Long = 0L,
    val balanceCents: Long = 0L,
    val transferCents: Long = 0L,
    val pendingCount: Int = 0,
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val paymentBreakdown: List<CategoryBreakdownItem> = emptyList()
)

class LedgerViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = TransactionRepository(database.transactionDao())
    private val settingsRepository = SettingsRepository(application)
    private val apiKeyStorage = AndroidApiKeySecureStore(application)
    private val aiRepository = AiRepository(
        apiKeyStorage = apiKeyStorage,
        configProvider = settingsRepository
    )

    private val _selectedMonth = MutableStateFlow(LedgerTime.currentYearMonth())
    val selectedMonth: StateFlow<YearMonth> = _selectedMonth.asStateFlow()

    val allTransactions: StateFlow<List<TransactionEntity>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AutoRecordSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AutoRecordSettings(hideMonthlyAmounts = true))

    val displayConfig: StateFlow<LedgerDisplayConfig> = settings
        .map { DisplayConfigResolver.resolve(getApplication(), it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            DisplayConfigResolver.resolve(application, AutoRecordSettings())
        )

    val configuredProviders: StateFlow<Set<AiProvider>> = apiKeyStorage.configuredProvidersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val activeAiReady: StateFlow<Boolean> = combine(
        settings,
        configuredProviders
    ) { currentSettings, configured ->
        val active = currentSettings.activeAiProvider
        if (!active.requiresApiKey) {
            currentSettings.baseUrlFor(active).isNotBlank()
        } else {
            active in configured
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _apiKeyTestState = MutableStateFlow<ApiKeyTestUiState>(ApiKeyTestUiState.Idle)
    val apiKeyTestState: StateFlow<ApiKeyTestUiState> = _apiKeyTestState.asStateFlow()

    private val _notificationPermissionGranted = MutableStateFlow(
        NotificationPermissionHelper.isNotificationListenerEnabled(application)
    )
    val notificationPermissionGranted: StateFlow<Boolean> = _notificationPermissionGranted.asStateFlow()

    private val _postNotificationPermissionGranted = MutableStateFlow(
        NotificationPermissionHelper.canPostNotifications(application)
    )
    val postNotificationPermissionGranted: StateFlow<Boolean> = _postNotificationPermissionGranted.asStateFlow()

    // Heavy summary aggregation runs on Dispatchers.Default to keep UI thread at 120fps
    val monthlySummary: StateFlow<MonthlySummary> = combine(
        allTransactions,
        selectedMonth,
        displayConfig
    ) { transactions, month, config ->
        computeMonthlySummary(transactions, month, config)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonthlySummary())

    private val _receiptScanState = MutableStateFlow<ReceiptScanState>(ReceiptScanState.Idle)
    val receiptScanState: StateFlow<ReceiptScanState> = _receiptScanState.asStateFlow()

    private val _pendingDuplicate = MutableStateFlow<PendingReceiptSave?>(null)
    val pendingDuplicate: StateFlow<PendingReceiptSave?> = _pendingDuplicate.asStateFlow()

    private val _sentenceState = MutableStateFlow<SentenceParseState>(SentenceParseState.Idle)
    val sentenceState: StateFlow<SentenceParseState> = _sentenceState.asStateFlow()

    private val _queryState = MutableStateFlow<QueryUiState>(QueryUiState.Idle)
    val queryState: StateFlow<QueryUiState> = _queryState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isCheckingNotifications = MutableStateFlow(false)
    val isCheckingNotifications: StateFlow<Boolean> = _isCheckingNotifications.asStateFlow()

    private fun appRes(): AppResourceAccessor {
        val config = displayConfig.value
        val localized = LocalizedContextHelper.createLocalizedContext(getApplication(), config.resolvedLanguage)
        return AppResourceAccessor(localized, config)
    }

    fun refreshNotificationPermission() {
        val app = getApplication<Application>()
        _notificationPermissionGranted.value =
            NotificationPermissionHelper.isNotificationListenerEnabled(app)
        _postNotificationPermissionGranted.value =
            NotificationPermissionHelper.canPostNotifications(app)
    }

    fun checkNotificationsNow() {
        if (_isCheckingNotifications.value) return
        viewModelScope.launch {
            _isCheckingNotifications.value = true
            try {
                val app = getApplication<Application>()
                refreshNotificationPermission()
                val outcome = withContext(Dispatchers.IO) {
                    PaymentNotificationListenerService.scanActiveNotificationsNow(app)
                }
                val res = appRes()
                _snackbarMessage.value = when (outcome) {
                    NotificationScanOutcome.PermissionMissing ->
                        res.str(R.string.check_notif_result_missing_perm)
                    NotificationScanOutcome.AutoRecordPaused ->
                        res.str(R.string.check_notif_result_paused)
                    NotificationScanOutcome.ReadUnavailable ->
                        res.str(R.string.check_notif_result_rebind)
                    is NotificationScanOutcome.Scanned -> {
                        if (outcome.inspectedCount == 0) {
                            res.str(R.string.check_notif_no_source)
                        } else {
                            res.str(
                                R.string.check_notif_breakdown,
                                outcome.recordedCount,
                                outcome.existingCount,
                                outcome.inspectedCount - outcome.recordedCount - outcome.existingCount - outcome.failedCount,
                                outcome.failedCount
                            )
                        }
                    }
                }
            } finally {
                _isCheckingNotifications.value = false
            }
        }
    }

    suspend fun getTransactionById(id: Long): TransactionEntity? = withContext(Dispatchers.IO) {
        repository.getById(id)
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun previousMonth() {
        _selectedMonth.value = _selectedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        _selectedMonth.value = _selectedMonth.value.plusMonths(1)
    }

    fun toggleMonthlyAmounts() {
        viewModelScope.launch {
            settingsRepository.toggleMonthlyAmounts()
        }
    }

    fun setHideWidgetAmount(hide: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setHideWidgetAmount(hide)
            WidgetUpdater.refreshAllSync(getApplication())
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setAppLanguage(language)
            val updated = settingsRepository.getCurrentSettings()
            val config = DisplayConfigResolver.resolve(getApplication(), updated)
            val localized = LocalizedContextHelper.createLocalizedContext(getApplication(), config.resolvedLanguage)
            PendingTransactionNotifier.ensureChannel(localized, AppResourceAccessor(localized, config))
            WidgetUpdater.refreshAllSync(getApplication())
        }
    }

    fun setRegionCode(regionCode: String) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setRegionCode(regionCode)
            WidgetUpdater.refreshAllSync(getApplication())
        }
    }

    fun setTimezoneId(timezoneId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setTimezoneId(timezoneId)
            WidgetUpdater.refreshAllSync(getApplication())
        }
    }

    fun setTimeFormat(timeFormat: TimeFormatMode) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setTimeFormat(timeFormat)
        }
    }

    fun setDefaultCurrency(currencyCode: String) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setDefaultCurrency(currencyCode)
            WidgetUpdater.refreshAllSync(getApplication())
        }
    }

    suspend fun loadStoredApiKey(provider: AiProvider = settings.value.activeAiProvider): String =
        withContext(Dispatchers.IO) {
            apiKeyStorage.getApiKey(provider).orEmpty()
        }

    fun selectAiProvider(provider: AiProvider) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setActiveAiProvider(provider)
            _apiKeyTestState.value = ApiKeyTestUiState.Idle
        }
    }

    fun saveProviderConfig(
        provider: AiProvider,
        rawKey: String,
        model: String,
        baseUrl: String,
        toastMessage: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val trimmedKey = rawKey.trim()
            if (trimmedKey.isNotEmpty()) {
                apiKeyStorage.saveApiKey(trimmedKey, provider)
            } else if (!provider.requiresApiKey) {
                apiKeyStorage.clearApiKey(provider)
            }
            settingsRepository.setProviderModel(provider, model)
            settingsRepository.setProviderBaseUrl(provider, baseUrl)
            settingsRepository.setActiveAiProvider(provider)
            _snackbarMessage.value = toastMessage
        }
    }

    fun clearProviderKey(provider: AiProvider, toastMessage: String) {
        viewModelScope.launch(Dispatchers.IO) {
            apiKeyStorage.clearApiKey(provider)
            _apiKeyTestState.value = ApiKeyTestUiState.Idle
            _snackbarMessage.value = toastMessage
        }
    }

    suspend fun listProviderModels(provider: AiProvider, key: String, baseUrl: String): List<String> =
        aiRepository.listModels(provider, key, baseUrl)

    private var connectionTestJob: Job? = null

    fun testProviderConnection(
        provider: AiProvider,
        candidateKey: String,
        model: String,
        baseUrl: String,
        testReceipt: Boolean
    ) {
        connectionTestJob?.cancel()
        connectionTestJob = viewModelScope.launch {
            _apiKeyTestState.value = ApiKeyTestUiState.Testing
            val probe = if (testReceipt) withContext(Dispatchers.Default) { ImageStorageHelper.receiptProbeJpeg() } else null
            when (val outcome = aiRepository.testConnection(provider, candidateKey, model, baseUrl, probe)) {
                is ConnectionTestOutcome.Success -> {
                    _apiKeyTestState.value = ApiKeyTestUiState.Success(
                        provider = outcome.provider,
                        modelName = outcome.modelName,
                        latencyMs = outcome.latencyMs,
                        receipt = testReceipt
                    )
                }
                is ConnectionTestOutcome.Failure -> {
                    _apiKeyTestState.value = ApiKeyTestUiState.Failure(
                        provider = outcome.provider,
                        category = outcome.category,
                        httpStatus = outcome.httpStatus
                    )
                }
            }
        }
    }

    fun resetApiKeyTestState() {
        connectionTestJob?.cancel()
        _apiKeyTestState.value = ApiKeyTestUiState.Idle
    }

    fun setAutoRecordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoRecordEnabled(enabled)
            val res = appRes()
            _snackbarMessage.value = res.str(
                if (enabled) R.string.msg_auto_record_enabled else R.string.msg_auto_record_paused
            )
        }
    }

    fun setAutoRecordMode(mode: AutoRecordMode) {
        viewModelScope.launch {
            settingsRepository.setAutoRecordMode(mode)
        }
    }

    fun setCountWalletTransfersInTotals(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setCountWalletTransfersInTotals(enabled) }
    }

    fun toggleMonitoredPackage(packageName: String) {
        viewModelScope.launch {
            settingsRepository.togglePackage(packageName)
        }
    }

    fun resetMonitoredPackages() {
        viewModelScope.launch {
            settingsRepository.resetDefaultPackages()
        }
    }

    fun addCustomPackage(packageName: String) {
        viewModelScope.launch {
            settingsRepository.addCustomPackage(packageName)
            _snackbarMessage.value = appRes().str(R.string.msg_custom_package_added, packageName.trim())
        }
    }

    fun blockPendingNotification(entity: TransactionEntity) {
        viewModelScope.launch {
            val pkg = entity.notificationKey?.substringBefore('|')?.trim()?.takeIf { it.isNotEmpty() }
            val messagePattern = NotificationBlockMatcher.normalizeMessage(
                entity.note.ifBlank { entity.merchant }
            )
            if (messagePattern.isNotEmpty() || !entity.notificationTextHash.isNullOrBlank()) {
                val appLabel = pkg?.let { MalaysianPaymentApps.resolvePaymentMethod(it, entity.paymentMethod) }
                    ?: entity.paymentMethod
                settingsRepository.addBlockedNotificationRule(
                    NotificationBlockRule(
                        id = java.util.UUID.randomUUID().toString(),
                        messagePattern = messagePattern,
                        packageName = pkg,
                        appLabel = appLabel,
                        exactHash = entity.notificationTextHash
                    )
                )
            }
            repository.deleteTransaction(entity.id)
            PendingTransactionNotifier.cancelForTransaction(getApplication(), entity.id)
            WidgetUpdater.refreshAllAsync(getApplication())
            _snackbarMessage.value = appRes().str(R.string.msg_notification_blocked)
        }
    }

    fun addBlockedNotificationRule(messagePattern: String, packageName: String?) {
        val normalized = NotificationBlockMatcher.normalizeMessage(messagePattern)
        if (normalized.isEmpty()) return
        val pkg = packageName?.trim()?.takeIf { it.isNotEmpty() }
        val appLabel = pkg?.let { MalaysianPaymentApps.resolvePaymentMethod(it) }.orEmpty()
        viewModelScope.launch {
            settingsRepository.addBlockedNotificationRule(
                NotificationBlockRule(
                    id = java.util.UUID.randomUUID().toString(),
                    messagePattern = normalized,
                    packageName = pkg,
                    appLabel = appLabel,
                    exactHash = null
                )
            )
            _snackbarMessage.value = appRes().str(R.string.msg_block_rule_added)
        }
    }

    fun updateBlockedNotificationRule(id: String, messagePattern: String, packageName: String?) {
        val normalized = NotificationBlockMatcher.normalizeMessage(messagePattern)
        if (normalized.isEmpty()) return
        val pkg = packageName?.trim()?.takeIf { it.isNotEmpty() }
        val appLabel = pkg?.let { MalaysianPaymentApps.resolvePaymentMethod(it) }.orEmpty()
        viewModelScope.launch {
            settingsRepository.updateBlockedNotificationRule(
                id = id,
                messagePattern = normalized,
                packageName = pkg,
                appLabel = appLabel
            )
            _snackbarMessage.value = appRes().str(R.string.msg_block_rule_updated)
        }
    }

    fun deleteBlockedNotificationRule(id: String) {
        viewModelScope.launch {
            settingsRepository.removeBlockedNotificationRule(id)
            _snackbarMessage.value = appRes().str(R.string.msg_block_rule_deleted)
        }
    }

    fun saveManualTransaction(
        type: TransactionType,
        amountCents: Long,
        currency: String = displayConfig.value.defaultCurrency,
        merchant: String,
        category: String,
        paymentMethod: String,
        timestampMillis: Long,
        note: String
    ) {
        viewModelScope.launch {
            repository.insertManualTransaction(
                type = type,
                amountCents = amountCents,
                merchant = merchant,
                category = category,
                paymentMethod = paymentMethod,
                timestampMillis = timestampMillis,
                note = note,
                source = RecordSource.MANUAL,
                currency = currency
            )
            WidgetUpdater.refreshAllAsync(getApplication())
            val res = appRes()
            val label = merchant.ifBlank { res.categoryLabel(category) }
            _snackbarMessage.value = res.str(R.string.msg_manual_saved, label)
        }
    }

    fun parseSentence(input: String) {
        if (input.isBlank()) return
        viewModelScope.launch {
            _sentenceState.value = SentenceParseState.Parsing
            val config = displayConfig.value
            val res = appRes()
            try {
                val result = aiRepository.parseSentence(
                    input = input.trim(),
                    zoneId = config.zoneId,
                    defaultCurrency = config.defaultCurrency
                )
                if (result.items.isEmpty()) {
                    _sentenceState.value = SentenceParseState.Error(res.str(R.string.msg_sentence_error_empty))
                } else {
                    _sentenceState.value = SentenceParseState.DraftReady(
                        items = result.items,
                        notice = result.notice,
                        missingApiKey = result.missingApiKey
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiApiException) {
                val provider = settings.value.activeAiProvider
                val msg = when (e.category) {
                    GeminiErrorCategory.INVALID_KEY -> res.aiErrorInvalidKeyHint(provider)
                    GeminiErrorCategory.QUOTA_EXCEEDED -> res.aiErrorQuotaHint(provider)
                    GeminiErrorCategory.INVALID_ENDPOINT -> res.str(R.string.ai_error_endpoint_hint)
                    GeminiErrorCategory.MODEL_NOT_FOUND -> res.str(R.string.ai_error_model_not_found_hint)
                    else -> e.localizedMessage ?: res.str(R.string.msg_sentence_error_generic)
                }
                _sentenceState.value = SentenceParseState.Error(msg)
            } catch (e: Exception) {
                Log.e(TAG, "Sentence parsing failed", e)
                _sentenceState.value = SentenceParseState.Error(
                    e.localizedMessage ?: res.str(R.string.msg_sentence_error_generic)
                )
            }
        }
    }

    fun confirmSentenceItems(items: List<ParsedSentenceItem>) {
        viewModelScope.launch {
            repository.insertSentenceItems(items)
            WidgetUpdater.refreshAllAsync(getApplication())
            _sentenceState.value = SentenceParseState.Idle
            _snackbarMessage.value = appRes().plurals(R.plurals.msg_sentence_saved, items.size, items.size)
        }
    }

    fun resetSentenceState() {
        _sentenceState.value = SentenceParseState.Idle
    }

    fun processReceiptUri(uri: Uri) {
        viewModelScope.launch {
            val res = appRes()
            try {
                val saved = withContext(Dispatchers.IO) {
                    ImageStorageHelper.persistReceiptImage(getApplication(), uri)
                }
                if (saved == null) {
                    _snackbarMessage.value = res.str(R.string.msg_image_read_failed)
                    return@launch
                }
                val (savedUri, aiBitmap) = saved
                _receiptScanState.value = ReceiptScanState.Recognizing(savedUri)
                recognizeBitmap(savedUri, aiBitmap)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load receipt image", e)
                _snackbarMessage.value = e.localizedMessage ?: res.str(R.string.msg_image_process_failed)
            }
        }
    }

    private suspend fun recognizeBitmap(savedUri: String, bitmap: Bitmap) {
        val config = displayConfig.value
        val res = appRes()
        try {
            val result = aiRepository.parseReceiptImage(
                bitmap = bitmap,
                zoneId = config.zoneId,
                defaultCurrency = config.defaultCurrency
            )
            _receiptScanState.value = ReceiptScanState.Review(
                imageUri = savedUri,
                parsed = result
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: MissingApiKeyException) {
            _receiptScanState.value = ReceiptScanState.Review(
                imageUri = savedUri,
                parsed = ReceiptParseResult(
                    currency = config.defaultCurrency,
                    unclearFields = listOf("金额", "商家", "日期")
                ),
                missingApiKey = true
            )
        } catch (e: VisionNotSupportedException) {
            _receiptScanState.value = ReceiptScanState.Review(
                imageUri = savedUri,
                parsed = ReceiptParseResult(
                    currency = config.defaultCurrency,
                    unclearFields = listOf("金额", "商家", "日期")
                ),
                errorNotice = res.str(R.string.ai_vision_not_supported_notice, e.provider.shortName, e.model)
            )
        } catch (e: GeminiApiException) {
            val provider = settings.value.activeAiProvider
            val msg = when (e.category) {
                GeminiErrorCategory.INVALID_KEY -> res.aiErrorInvalidKeyHint(provider)
                GeminiErrorCategory.QUOTA_EXCEEDED -> res.aiErrorQuotaHint(provider)
                GeminiErrorCategory.INVALID_ENDPOINT -> res.str(R.string.ai_error_endpoint_hint)
                GeminiErrorCategory.MODEL_NOT_FOUND -> res.str(R.string.ai_error_model_not_found_hint)
                else -> res.str(
                    R.string.msg_receipt_ocr_error,
                    e.localizedMessage ?: res.str(R.string.msg_network_check)
                )
            }
            _receiptScanState.value = ReceiptScanState.Review(
                imageUri = savedUri,
                parsed = ReceiptParseResult(
                    currency = config.defaultCurrency,
                    unclearFields = listOf("金额", "商家", "日期")
                ),
                errorNotice = msg
            )
        } catch (e: Exception) {
            Log.e(TAG, "Receipt OCR failed", e)
            _receiptScanState.value = ReceiptScanState.Review(
                imageUri = savedUri,
                parsed = ReceiptParseResult(
                    currency = config.defaultCurrency,
                    unclearFields = listOf("金额", "商家", "日期")
                ),
                errorNotice = res.str(
                    R.string.msg_receipt_ocr_error,
                    e.localizedMessage ?: res.str(R.string.msg_network_check)
                )
            )
        }
    }

    fun dismissReceiptScan() {
        _receiptScanState.value = ReceiptScanState.Idle
        _pendingDuplicate.value = null
    }

    fun submitReceiptReview(
        amountCents: Long,
        currency: String = displayConfig.value.defaultCurrency,
        merchant: String,
        category: String,
        type: TransactionType,
        paymentMethod: String,
        timestampMillis: Long,
        transactionRef: String?,
        receiptImageUri: String?,
        note: String,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            val normCur = CurrencyCatalog.normalizeCode(currency)
            val duplicate = repository.findDuplicateForReceipt(
                amountCents = amountCents,
                merchant = merchant,
                timestampMillis = timestampMillis,
                transactionRef = transactionRef,
                type = type,
                currency = normCur
            )
            if (duplicate != null) {
                _pendingDuplicate.value = PendingReceiptSave(
                    amountCents = amountCents,
                    currency = normCur,
                    merchant = merchant,
                    category = category,
                    type = type,
                    paymentMethod = paymentMethod,
                    timestampMillis = timestampMillis,
                    transactionRef = transactionRef,
                    receiptImageUri = receiptImageUri,
                    note = note,
                    duplicate = duplicate
                )
            } else {
                repository.insertManualTransaction(
                    type = type,
                    amountCents = amountCents,
                    merchant = merchant,
                    category = category,
                    paymentMethod = paymentMethod,
                    timestampMillis = timestampMillis,
                    note = note,
                    source = RecordSource.RECEIPT,
                    transactionRef = transactionRef,
                    receiptImageUri = receiptImageUri,
                    currency = normCur
                )
                WidgetUpdater.refreshAllAsync(getApplication())
                _receiptScanState.value = ReceiptScanState.Idle
                _snackbarMessage.value = appRes().str(R.string.msg_receipt_saved)
                onSaved()
            }
        }
    }

    fun attachReceiptToDuplicate(onDone: () -> Unit) {
        val pending = _pendingDuplicate.value ?: return
        viewModelScope.launch {
            repository.attachReceiptToExisting(
                existingId = pending.duplicate.id,
                receiptImageUri = pending.receiptImageUri,
                merchantFromReceipt = pending.merchant,
                categoryFromReceipt = pending.category,
                transactionRefFromReceipt = pending.transactionRef,
                noteFromReceipt = pending.note
            )
            WidgetUpdater.refreshAllAsync(getApplication())
            _pendingDuplicate.value = null
            _receiptScanState.value = ReceiptScanState.Idle
            _snackbarMessage.value = appRes().str(R.string.msg_receipt_attached)
            onDone()
        }
    }

    fun saveReceiptAsSeparate(onDone: () -> Unit) {
        val pending = _pendingDuplicate.value ?: return
        viewModelScope.launch {
            repository.insertManualTransaction(
                type = pending.type,
                amountCents = pending.amountCents,
                merchant = pending.merchant,
                category = pending.category,
                paymentMethod = pending.paymentMethod,
                timestampMillis = pending.timestampMillis,
                note = pending.note,
                source = RecordSource.RECEIPT,
                transactionRef = pending.transactionRef,
                receiptImageUri = pending.receiptImageUri,
                currency = pending.currency
            )
            WidgetUpdater.refreshAllAsync(getApplication())
            _pendingDuplicate.value = null
            _receiptScanState.value = ReceiptScanState.Idle
            _snackbarMessage.value = appRes().str(R.string.msg_receipt_saved_separate)
            onDone()
        }
    }

    fun dismissDuplicateDialog() {
        _pendingDuplicate.value = null
    }

    fun confirmPending(
        entity: TransactionEntity,
        amountCents: Long,
        merchant: String,
        category: String,
        type: TransactionType,
        paymentMethod: String
    ) {
        viewModelScope.launch {
            repository.confirmPendingTransaction(
                entity = entity,
                amountCents = amountCents,
                merchant = merchant,
                category = category,
                type = type,
                paymentMethod = paymentMethod
            )
            PendingTransactionNotifier.cancelForTransaction(getApplication(), entity.id)
            WidgetUpdater.refreshAllAsync(getApplication())
            _snackbarMessage.value = appRes().str(R.string.msg_pending_confirmed)
        }
    }

    fun updateTransaction(entity: TransactionEntity) {
        viewModelScope.launch {
            repository.updateTransaction(entity)
            if (entity.status == TransactionStatus.POSTED) {
                PendingTransactionNotifier.cancelForTransaction(getApplication(), entity.id)
            }
            WidgetUpdater.refreshAllAsync(getApplication())
            _snackbarMessage.value = appRes().str(R.string.msg_tx_updated)
        }
    }

    fun confirmWalletTransfer(pendingId: Long, counterpartId: Long) {
        viewModelScope.launch {
            if (repository.confirmWalletTransfer(pendingId, counterpartId)) {
                PendingTransactionNotifier.cancelForTransaction(getApplication(), pendingId)
                PendingTransactionNotifier.cancelForTransaction(getApplication(), counterpartId)
                WidgetUpdater.refreshAllAsync(getApplication())
                _snackbarMessage.value = appRes().str(R.string.msg_pending_confirmed)
            } else {
                _snackbarMessage.value = appRes().str(R.string.wallet_transfer_no_longer_matches)
            }
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
            PendingTransactionNotifier.cancelForTransaction(getApplication(), id)
            WidgetUpdater.refreshAllAsync(getApplication())
            _snackbarMessage.value = appRes().str(R.string.msg_tx_deleted)
        }
    }

    fun runNaturalQuery(question: String) {
        if (question.isBlank()) return
        viewModelScope.launch {
            _queryState.value = QueryUiState.Searching
            val config = displayConfig.value
            val res = appRes()
            try {
                val aiResult = aiRepository.parseNaturalQuery(question.trim(), config.zoneId)
                val snapshot = repository.getAllSnapshot()
                val answer = withContext(Dispatchers.Default) {
                    LedgerQueryExecutor.execute(snapshot, aiResult.spec, config.zoneId)
                }
                _queryState.value = QueryUiState.Answered(
                    answer = answer,
                    usedOfflineFallback = aiResult.usedOfflineFallback,
                    missingApiKey = aiResult.missingApiKey
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiApiException) {
                val provider = settings.value.activeAiProvider
                val msg = when (e.category) {
                    GeminiErrorCategory.INVALID_KEY -> res.aiErrorInvalidKeyHint(provider)
                    GeminiErrorCategory.QUOTA_EXCEEDED -> res.aiErrorQuotaHint(provider)
                    GeminiErrorCategory.INVALID_ENDPOINT -> res.str(R.string.ai_error_endpoint_hint)
                    GeminiErrorCategory.MODEL_NOT_FOUND -> res.str(R.string.ai_error_model_not_found_hint)
                    else -> e.localizedMessage ?: res.str(R.string.msg_query_failed)
                }
                _queryState.value = QueryUiState.Error(msg)
            } catch (e: Exception) {
                Log.e(TAG, "Natural query failed", e)
                _queryState.value = QueryUiState.Error(
                    e.localizedMessage ?: res.str(R.string.msg_query_failed)
                )
            }
        }
    }

    fun createCsvExportUri(transactions: List<TransactionEntity>): Uri? {
        val res = appRes()
        val config = res.config
        return try {
            val csv = repository.buildCsvContent(
                transactions = transactions,
                zoneId = config.zoneId,
                regionLocale = config.regionLocale,
                use24Hour = config.use24Hour,
                appRes = res
            )
            val fileName = "snapledger_${LedgerTime.today(config.zoneId)}.csv"
            ImageStorageHelper.createCsvShareUri(getApplication(), csv, fileName)
        } catch (e: Exception) {
            Log.e(TAG, "CSV export failed", e)
            _snackbarMessage.value = res.str(R.string.msg_csv_export_failed, e.localizedMessage.orEmpty())
            null
        }
    }

    internal fun computeMonthlySummary(
        transactions: List<TransactionEntity>,
        month: YearMonth,
        config: LedgerDisplayConfig
    ): MonthlySummary {
        val (startMs, endMs) = LedgerTime.monthRangeMillis(month, config.zoneId)
        val pendingCount = transactions.count { it.status == TransactionStatus.PENDING }

        val monthPosted = transactions.filter {
            it.status == TransactionStatus.POSTED && it.timestampMillis in startMs..endMs
        }

        val groupedByCurrency = monthPosted.groupBy { CurrencyCatalog.normalizeCode(it.currency) }
        val orderedCurrencies = groupedByCurrency.keys.sortedWith(
            compareByDescending<String> { it == config.defaultCurrency }
                .thenByDescending { groupedByCurrency[it]?.size ?: 0 }
                .thenBy { it }
        )

        val currencySummaries = orderedCurrencies.map { cur ->
            val curItems = groupedByCurrency[cur].orEmpty()
            val walletTransfers = if (config.countWalletTransfersInTotals) {
                curItems.filter { it.isConfirmedWalletTransfer }
            } else {
                emptyList()
            }
            val income = curItems.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents } +
                walletTransfers.sumOf { it.amountCents }
            val expenses = curItems.filter { it.type == TransactionType.EXPENSE } +
                walletTransfers.map { it.copy(paymentMethod = WalletTransfers.TNG) }
            val expenseSum = expenses.sumOf { it.amountCents }
            val transfer = curItems.filter { it.type == TransactionType.TRANSFER }.sumOf { it.amountCents }

            val catBreakdown = expenses
                .groupBy { it.category }
                .map { (cat, list) ->
                    val sum = list.sumOf { it.amountCents }
                    CategoryBreakdownItem(
                        category = cat,
                        amountCents = sum,
                        ratio = if (expenseSum > 0L) sum.toFloat() / expenseSum.toFloat() else 0f,
                        count = list.size
                    )
                }
                .sortedByDescending { it.amountCents }

            val payBreakdown = expenses
                .groupBy { it.paymentMethod }
                .map { (method, list) ->
                    val sum = list.sumOf { it.amountCents }
                    CategoryBreakdownItem(
                        category = method,
                        amountCents = sum,
                        ratio = if (expenseSum > 0L) sum.toFloat() / expenseSum.toFloat() else 0f,
                        count = list.size
                    )
                }
                .sortedByDescending { it.amountCents }

            CurrencySummary(
                currency = cur,
                incomeCents = income,
                expenseCents = expenseSum,
                balanceCents = income - expenseSum,
                transferCents = transfer,
                categoryBreakdown = catBreakdown,
                paymentBreakdown = payBreakdown
            )
        }

        val primary = currencySummaries.firstOrNull { it.currency == config.defaultCurrency }
            ?: currencySummaries.firstOrNull()

        return MonthlySummary(
            yearMonth = month,
            defaultCurrency = config.defaultCurrency,
            currencySummaries = currencySummaries,
            incomeCents = primary?.incomeCents ?: 0L,
            expenseCents = primary?.expenseCents ?: 0L,
            balanceCents = primary?.balanceCents ?: 0L,
            transferCents = primary?.transferCents ?: 0L,
            pendingCount = pendingCount,
            categoryBreakdown = primary?.categoryBreakdown ?: emptyList(),
            paymentBreakdown = primary?.paymentBreakdown ?: emptyList()
        )
    }
}
