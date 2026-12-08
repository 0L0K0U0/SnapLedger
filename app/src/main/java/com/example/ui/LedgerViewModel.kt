package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.domain.DuplicateCandidate
import com.example.domain.LedgerQueryAnswer
import com.example.domain.LedgerQueryExecutor
import com.example.domain.MalaysiaTime
import com.example.domain.ParsedSentenceItem
import com.example.domain.ReceiptParseResult
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.notification.NotificationPermissionHelper
import com.example.notification.PendingTransactionNotifier
import com.example.ui.i18n.stringsForLanguage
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

data class MonthlySummary(
    val yearMonth: YearMonth = MalaysiaTime.currentYearMonth(),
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

    private val _selectedMonth = MutableStateFlow(MalaysiaTime.currentYearMonth())
    val selectedMonth: StateFlow<YearMonth> = _selectedMonth.asStateFlow()

    val allTransactions: StateFlow<List<TransactionEntity>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AutoRecordSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AutoRecordSettings())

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

    // Immediate in-memory preview state for 120Hz slider smoothness while persisting asynchronously
    private val _previewTransparency = MutableStateFlow<Int?>(null)
    val effectiveGlassTransparency: StateFlow<Int> = combine(
        settings,
        _previewTransparency
    ) { saved, preview ->
        (preview ?: saved.glassTransparencyPercent).coerceIn(0, 80)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 35)

    private var transparencyPersistJob: Job? = null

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
        selectedMonth
    ) { transactions, month ->
        computeMonthlySummary(transactions, month)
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

    fun refreshNotificationPermission() {
        val app = getApplication<Application>()
        _notificationPermissionGranted.value =
            NotificationPermissionHelper.isNotificationListenerEnabled(app)
        _postNotificationPermissionGranted.value =
            NotificationPermissionHelper.canPostNotifications(app)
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

    fun updateGlassTransparency(percent: Int) {
        val clamped = percent.coerceIn(0, 80)
        _previewTransparency.value = clamped
        transparencyPersistJob?.cancel()
        transparencyPersistJob = viewModelScope.launch(Dispatchers.IO) {
            settingsRepository.setGlassTransparencyPercent(clamped)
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
            _snackbarMessage.value = if (enabled) "已开启付款通知自动记账" else "已暂停付款通知自动记账"
        }
    }

    fun setAutoRecordMode(mode: AutoRecordMode) {
        viewModelScope.launch {
            settingsRepository.setAutoRecordMode(mode)
        }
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
            _snackbarMessage.value = "已添加监听应用：$packageName"
        }
    }

    fun saveManualTransaction(
        type: TransactionType,
        amountCents: Long,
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
                source = RecordSource.MANUAL
            )
            WidgetUpdater.refreshAllAsync(getApplication())
            _snackbarMessage.value = "已记录：${merchant.ifBlank { category }}"
        }
    }

    fun parseSentence(input: String) {
        if (input.isBlank()) return
        viewModelScope.launch {
            _sentenceState.value = SentenceParseState.Parsing
            try {
                val result = aiRepository.parseSentence(input.trim())
                if (result.items.isEmpty()) {
                    _sentenceState.value = SentenceParseState.Error("未能识别金额，请输入例如“午餐 12 块，搭 Grab 8 块”。")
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
                val strings = stringsForLanguage(settings.value.language)
                val provider = settings.value.activeAiProvider
                val msg = when (e.category) {
                    GeminiErrorCategory.INVALID_KEY -> strings.aiErrorInvalidKeyHintFor(provider)
                    GeminiErrorCategory.QUOTA_EXCEEDED -> strings.aiErrorQuotaHintFor(provider)
                    GeminiErrorCategory.INVALID_ENDPOINT -> strings.aiErrorEndpointHint
                    GeminiErrorCategory.MODEL_NOT_FOUND -> strings.aiErrorModelNotFoundHint
                    else -> e.localizedMessage ?: "智能拆分失败，请使用手动记账。"
                }
                _sentenceState.value = SentenceParseState.Error(msg)
            } catch (e: Exception) {
                Log.e(TAG, "Sentence parsing failed", e)
                _sentenceState.value = SentenceParseState.Error(
                    e.localizedMessage ?: "智能拆分失败，请检查网络或使用手动记账。"
                )
            }
        }
    }

    fun confirmSentenceItems(items: List<ParsedSentenceItem>) {
        viewModelScope.launch {
            repository.insertSentenceItems(items)
            WidgetUpdater.refreshAllAsync(getApplication())
            _sentenceState.value = SentenceParseState.Idle
            _snackbarMessage.value = "已入账 ${items.size} 笔记录"
        }
    }

    fun resetSentenceState() {
        _sentenceState.value = SentenceParseState.Idle
    }

    fun processReceiptUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    ImageStorageHelper.persistReceiptImage(getApplication(), uri)
                }
                if (saved == null) {
                    _snackbarMessage.value = "无法读取所选图片，请重新拍摄或选择"
                    return@launch
                }
                val (savedUri, aiBitmap) = saved
                _receiptScanState.value = ReceiptScanState.Recognizing(savedUri)
                recognizeBitmap(savedUri, aiBitmap)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load receipt image", e)
                _snackbarMessage.value = e.localizedMessage ?: "图片处理失败"
            }
        }
    }

    private suspend fun recognizeBitmap(savedUri: String, bitmap: Bitmap) {
        try {
            val result = aiRepository.parseReceiptImage(bitmap)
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
                    unclearFields = listOf("金额", "商家", "日期")
                ),
                missingApiKey = true
            )
        } catch (e: VisionNotSupportedException) {
            val strings = stringsForLanguage(settings.value.language)
            _receiptScanState.value = ReceiptScanState.Review(
                imageUri = savedUri,
                parsed = ReceiptParseResult(
                    unclearFields = listOf("金额", "商家", "日期")
                ),
                errorNotice = strings.aiVisionNotSupportedNotice(e.provider, e.model)
            )
        } catch (e: GeminiApiException) {
            val strings = stringsForLanguage(settings.value.language)
            val provider = settings.value.activeAiProvider
            val msg = when (e.category) {
                GeminiErrorCategory.INVALID_KEY -> strings.aiErrorInvalidKeyHintFor(provider)
                GeminiErrorCategory.QUOTA_EXCEEDED -> strings.aiErrorQuotaHintFor(provider)
                GeminiErrorCategory.INVALID_ENDPOINT -> strings.aiErrorEndpointHint
                GeminiErrorCategory.MODEL_NOT_FOUND -> strings.aiErrorModelNotFoundHint
                else -> "自动识图暂不可用（${e.localizedMessage ?: "请检查网络"}），请看图手动补填。"
            }
            _receiptScanState.value = ReceiptScanState.Review(
                imageUri = savedUri,
                parsed = ReceiptParseResult(
                    unclearFields = listOf("金额", "商家", "日期")
                ),
                errorNotice = msg
            )
        } catch (e: Exception) {
            Log.e(TAG, "Receipt OCR failed", e)
            _receiptScanState.value = ReceiptScanState.Review(
                imageUri = savedUri,
                parsed = ReceiptParseResult(
                    unclearFields = listOf("金额", "商家", "日期")
                ),
                errorNotice = "自动识别暂不可用（${e.localizedMessage ?: "请检查网络"}），请直接核对图片手动补填。"
            )
        }
    }

    fun dismissReceiptScan() {
        _receiptScanState.value = ReceiptScanState.Idle
        _pendingDuplicate.value = null
    }

    fun submitReceiptReview(
        amountCents: Long,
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
            val duplicate = repository.findDuplicateForReceipt(
                amountCents = amountCents,
                merchant = merchant,
                timestampMillis = timestampMillis,
                transactionRef = transactionRef,
                type = type
            )
            if (duplicate != null) {
                _pendingDuplicate.value = PendingReceiptSave(
                    amountCents = amountCents,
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
                    receiptImageUri = receiptImageUri
                )
                WidgetUpdater.refreshAllAsync(getApplication())
                _receiptScanState.value = ReceiptScanState.Idle
                _snackbarMessage.value = "已保存收据账单"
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
            _snackbarMessage.value = "已把收据附到已有账单，未重复扣款"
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
                receiptImageUri = pending.receiptImageUri
            )
            WidgetUpdater.refreshAllAsync(getApplication())
            _pendingDuplicate.value = null
            _receiptScanState.value = ReceiptScanState.Idle
            _snackbarMessage.value = "已另存为一笔新账单"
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
            _snackbarMessage.value = "已确认入账"
        }
    }

    fun updateTransaction(entity: TransactionEntity) {
        viewModelScope.launch {
            repository.updateTransaction(entity)
            if (entity.status == TransactionStatus.POSTED) {
                PendingTransactionNotifier.cancelForTransaction(getApplication(), entity.id)
            }
            WidgetUpdater.refreshAllAsync(getApplication())
            _snackbarMessage.value = "已更新账单"
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
            PendingTransactionNotifier.cancelForTransaction(getApplication(), id)
            WidgetUpdater.refreshAllAsync(getApplication())
            _snackbarMessage.value = "已删除账单"
        }
    }

    fun runNaturalQuery(question: String) {
        if (question.isBlank()) return
        viewModelScope.launch {
            _queryState.value = QueryUiState.Searching
            try {
                val aiResult = aiRepository.parseNaturalQuery(question.trim())
                val snapshot = repository.getAllSnapshot()
                val answer = withContext(Dispatchers.Default) {
                    LedgerQueryExecutor.execute(snapshot, aiResult.spec)
                }
                _queryState.value = QueryUiState.Answered(
                    answer = answer,
                    usedOfflineFallback = aiResult.usedOfflineFallback,
                    missingApiKey = aiResult.missingApiKey
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiApiException) {
                val strings = stringsForLanguage(settings.value.language)
                val provider = settings.value.activeAiProvider
                val msg = when (e.category) {
                    GeminiErrorCategory.INVALID_KEY -> strings.aiErrorInvalidKeyHintFor(provider)
                    GeminiErrorCategory.QUOTA_EXCEEDED -> strings.aiErrorQuotaHintFor(provider)
                    GeminiErrorCategory.INVALID_ENDPOINT -> strings.aiErrorEndpointHint
                    GeminiErrorCategory.MODEL_NOT_FOUND -> strings.aiErrorModelNotFoundHint
                    else -> e.localizedMessage ?: "查账失败，请稍后重试"
                }
                _queryState.value = QueryUiState.Error(msg)
            } catch (e: Exception) {
                Log.e(TAG, "Natural query failed", e)
                _queryState.value = QueryUiState.Error(
                    e.localizedMessage ?: "查账失败，请稍后重试"
                )
            }
        }
    }

    fun createCsvExportUri(transactions: List<TransactionEntity>): Uri? {
        return try {
            val csv = repository.buildCsvContent(transactions)
            val fileName = "suishouji_${MalaysiaTime.today()}.csv"
            ImageStorageHelper.createCsvShareUri(getApplication(), csv, fileName)
        } catch (e: Exception) {
            Log.e(TAG, "CSV export failed", e)
            _snackbarMessage.value = "导出 CSV 失败：${e.localizedMessage}"
            null
        }
    }

    private fun computeMonthlySummary(
        transactions: List<TransactionEntity>,
        month: YearMonth
    ): MonthlySummary {
        val (startMs, endMs) = MalaysiaTime.monthRangeMillis(month)
        val pendingCount = transactions.count { it.status == TransactionStatus.PENDING }

        val monthPosted = transactions.filter {
            it.status == TransactionStatus.POSTED && it.timestampMillis in startMs..endMs
        }

        val incomeCents = monthPosted.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents }
        val expenseItems = monthPosted.filter { it.type == TransactionType.EXPENSE }
        val expenseCents = expenseItems.sumOf { it.amountCents }
        val transferCents = monthPosted.filter { it.type == TransactionType.TRANSFER }.sumOf { it.amountCents }

        val categoryBreakdown = expenseItems
            .groupBy { it.category }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amountCents }
                CategoryBreakdownItem(
                    category = cat,
                    amountCents = sum,
                    ratio = if (expenseCents > 0) sum.toFloat() / expenseCents.toFloat() else 0f,
                    count = list.size
                )
            }
            .sortedByDescending { it.amountCents }

        val paymentBreakdown = expenseItems
            .groupBy { it.paymentMethod }
            .map { (method, list) ->
                val sum = list.sumOf { it.amountCents }
                CategoryBreakdownItem(
                    category = method,
                    amountCents = sum,
                    ratio = if (expenseCents > 0) sum.toFloat() / expenseCents.toFloat() else 0f,
                    count = list.size
                )
            }
            .sortedByDescending { it.amountCents }

        return MonthlySummary(
            yearMonth = month,
            incomeCents = incomeCents,
            expenseCents = expenseCents,
            balanceCents = incomeCents - expenseCents,
            transferCents = transferCents,
            pendingCount = pendingCount,
            categoryBreakdown = categoryBreakdown,
            paymentBreakdown = paymentBreakdown
        )
    }
}
