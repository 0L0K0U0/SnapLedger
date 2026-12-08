package com.example.data

import com.example.domain.AutoRecordMode
import com.example.domain.DeduplicationEngine
import com.example.domain.DuplicateCandidate
import com.example.domain.MalaysiaTime
import com.example.domain.MoneyFormatter
import com.example.domain.NotificationMatchResult
import com.example.domain.NotificationParseOutcome
import com.example.domain.ParsedSentenceItem
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class IngestNotificationOutcome(
    val transactionId: Long,
    val status: TransactionStatus,
    val entity: TransactionEntity
)

sealed interface ConfirmByIdOutcome {
    data class Confirmed(val entity: TransactionEntity) : ConfirmByIdOutcome
    data class AlreadyPosted(val entity: TransactionEntity) : ConfirmByIdOutcome
    data class RequiresReview(val entity: TransactionEntity) : ConfirmByIdOutcome
    data object NotFound : ConfirmByIdOutcome
}

class TransactionRepository(private val dao: TransactionDao) {

    companion object {
        // Shared across ViewModel, NotificationListenerService, and BroadcastReceiver instances
        // so concurrent check-then-write operations on the ledger never race.
        private val writeMutex = Mutex()
    }

    val allTransactions: Flow<List<TransactionEntity>> = dao.observeAll()

    suspend fun getAllSnapshot(): List<TransactionEntity> = dao.getAllSnapshot()

    suspend fun getById(id: Long): TransactionEntity? = dao.getById(id)

    suspend fun insertManualTransaction(
        type: TransactionType,
        amountCents: Long,
        merchant: String,
        category: String,
        paymentMethod: String,
        timestampMillis: Long,
        note: String = "",
        source: RecordSource = RecordSource.MANUAL,
        transactionRef: String? = null,
        receiptImageUri: String? = null
    ): Long {
        val now = MalaysiaTime.nowMillis()
        val cleanMerchant = merchant.trim().ifBlank { category }
        val entity = TransactionEntity(
            type = type,
            status = TransactionStatus.POSTED,
            amountCents = amountCents,
            currency = "MYR",
            merchant = cleanMerchant,
            category = category,
            paymentMethod = paymentMethod,
            timestampMillis = timestampMillis,
            source = source,
            transactionRef = transactionRef?.trim()?.takeIf { it.isNotBlank() },
            receiptImageUri = receiptImageUri,
            note = note.trim(),
            createdAtMillis = now,
            updatedAtMillis = now
        )
        return dao.insert(entity)
    }

    suspend fun insertSentenceItems(items: List<ParsedSentenceItem>): List<Long> {
        val now = MalaysiaTime.nowMillis()
        val entities = items.map { item ->
            TransactionEntity(
                type = item.type,
                status = TransactionStatus.POSTED,
                amountCents = item.amountCents,
                currency = "MYR",
                merchant = item.merchant.ifBlank { item.category },
                category = item.category,
                paymentMethod = item.paymentMethod,
                timestampMillis = item.timestampMillis,
                source = RecordSource.NATURAL_LANGUAGE,
                note = item.note,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        }
        return dao.insertAll(entities)
    }

    suspend fun findDuplicateForReceipt(
        amountCents: Long,
        merchant: String,
        timestampMillis: Long,
        transactionRef: String?,
        type: TransactionType
    ): DuplicateCandidate? {
        val existing = dao.getAllSnapshot()
        return DeduplicationEngine.findDuplicateForReceipt(
            existing = existing,
            amountCents = amountCents,
            merchant = merchant,
            timestampMillis = timestampMillis,
            transactionRef = transactionRef,
            type = type
        )
    }

    suspend fun attachReceiptToExisting(
        existingId: Long,
        receiptImageUri: String?,
        merchantFromReceipt: String,
        categoryFromReceipt: String,
        transactionRefFromReceipt: String?,
        noteFromReceipt: String
    ): Boolean {
        val existing = dao.getById(existingId) ?: return false
        val now = MalaysiaTime.nowMillis()
        val updatedMerchant = if (
            existing.merchant.endsWith("消费") || existing.merchant.isBlank()
        ) {
            merchantFromReceipt.ifBlank { existing.merchant }
        } else {
            existing.merchant
        }
        val updatedRef = existing.transactionRef?.takeIf { it.isNotBlank() }
            ?: transactionRefFromReceipt?.trim()?.takeIf { it.isNotBlank() }
        val updatedCategory = if (existing.category == "其他" && categoryFromReceipt.isNotBlank()) {
            categoryFromReceipt
        } else {
            existing.category
        }
        val mergedNote = listOf(existing.note, noteFromReceipt)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" | ")
            .take(200)

        val updated = existing.copy(
            status = if (existing.amountCents > 0L) TransactionStatus.POSTED else existing.status,
            merchant = updatedMerchant,
            category = updatedCategory,
            transactionRef = updatedRef,
            receiptImageUri = receiptImageUri ?: existing.receiptImageUri,
            note = mergedNote,
            needsReviewReason = if (existing.amountCents > 0L) null else existing.needsReviewReason,
            isAmountUnclear = if (existing.amountCents > 0L) false else existing.isAmountUnclear,
            updatedAtMillis = now
        )
        dao.update(updated)
        return true
    }

    suspend fun ingestNotification(
        parsed: NotificationParseOutcome.ParsedTransaction,
        notificationKey: String,
        mode: AutoRecordMode
    ): Long? = ingestNotificationWithOutcome(parsed, notificationKey, mode)?.transactionId

    suspend fun ingestNotificationWithOutcome(
        parsed: NotificationParseOutcome.ParsedTransaction,
        notificationKey: String,
        mode: AutoRecordMode
    ): IngestNotificationOutcome? = writeMutex.withLock {
        val existing = dao.getAllSnapshot()
        val match = DeduplicationEngine.matchNotification(
            existing = existing,
            notificationKey = notificationKey,
            textHash = parsed.textHash,
            transactionRef = parsed.transactionRef,
            amountCents = parsed.amountCents,
            merchant = parsed.merchant,
            paymentMethod = parsed.paymentMethod,
            timestampMillis = parsed.timestampMillis
        )
        val now = MalaysiaTime.nowMillis()

        val shouldBePending = parsed.isAmountUnclear ||
            parsed.isStatusUnclear ||
            mode == AutoRecordMode.CONFIRM_FIRST

        val targetStatus = if (shouldBePending) TransactionStatus.PENDING else TransactionStatus.POSTED
        val reviewReason = parsed.unclearReason ?: if (mode == AutoRecordMode.CONFIRM_FIRST) {
            "已开启“先确认”模式，待您核对后入账"
        } else {
            null
        }

        when (match) {
            is NotificationMatchResult.ExactDuplicate -> {
                val duplicate = match.existing
                val sameDelivery = duplicate.notificationKey == notificationKey &&
                    duplicate.notificationTextHash == parsed.textHash &&
                    duplicate.timestampMillis == parsed.timestampMillis
                if (duplicate.status == TransactionStatus.POSTED || sameDelivery) {
                    return@withLock IngestNotificationOutcome(duplicate.id, duplicate.status, duplicate)
                }
                val updatedIsAmountUnclear = duplicate.isAmountUnclear && parsed.isAmountUnclear
                val updatedIsStatusUnclear = duplicate.isStatusUnclear && parsed.isStatusUnclear
                val useIncomingAmount = !parsed.isAmountUnclear && parsed.amountCents > 0L &&
                    (!parsed.isStatusUnclear || duplicate.isAmountUnclear)
                val updatedAmountCents = if (useIncomingAmount) {
                    parsed.amountCents
                } else {
                    duplicate.amountCents
                }
                val updatedShouldBePending = updatedIsAmountUnclear ||
                    updatedIsStatusUnclear ||
                    mode == AutoRecordMode.CONFIRM_FIRST
                val updatedStatus = if (duplicate.status == TransactionStatus.PENDING && !updatedShouldBePending) {
                    TransactionStatus.POSTED
                } else {
                    duplicate.status
                }
                val updatedReviewReason = when {
                    updatedStatus == TransactionStatus.POSTED -> null
                    !updatedIsAmountUnclear && !updatedIsStatusUnclear ->
                        if (mode == AutoRecordMode.CONFIRM_FIRST) "已开启“先确认”模式，待您核对后入账" else null
                    else -> parsed.unclearReason ?: duplicate.needsReviewReason
                }
                val updatedMerchant = if (
                    (duplicate.merchant.endsWith("消费") || duplicate.merchant.isBlank()) &&
                    parsed.merchant.isNotBlank()
                ) {
                    parsed.merchant
                } else {
                    duplicate.merchant
                }
                val updated = duplicate.copy(
                    amountCents = updatedAmountCents,
                    isAmountUnclear = updatedIsAmountUnclear,
                    isStatusUnclear = updatedIsStatusUnclear,
                    merchant = updatedMerchant,
                    transactionRef = duplicate.transactionRef ?: parsed.transactionRef,
                    notificationKey = notificationKey,
                    notificationTextHash = parsed.textHash,
                    status = updatedStatus,
                    needsReviewReason = updatedReviewReason,
                    updatedAtMillis = now
                )
                dao.update(updated)
                return@withLock IngestNotificationOutcome(
                    transactionId = duplicate.id,
                    status = updatedStatus,
                    entity = updated
                )
            }

            is NotificationMatchResult.SuspectedDuplicate -> {
                val suspectedReason = parsed.unclearReason
                    ?: "疑似重复付款（缺少交易编号），请核对是否为两笔消费"
                val entity = TransactionEntity(
                    type = parsed.type,
                    status = TransactionStatus.PENDING,
                    amountCents = parsed.amountCents,
                    currency = "MYR",
                    merchant = parsed.merchant,
                    category = parsed.category,
                    paymentMethod = parsed.paymentMethod,
                    timestampMillis = parsed.timestampMillis,
                    source = RecordSource.NOTIFICATION,
                    transactionRef = parsed.transactionRef,
                    notificationKey = notificationKey,
                    notificationTextHash = parsed.textHash,
                    note = parsed.summaryNote,
                    needsReviewReason = suspectedReason,
                    isAmountUnclear = parsed.isAmountUnclear,
                    isStatusUnclear = parsed.isStatusUnclear,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
                val rowId = dao.insert(entity)
                return@withLock IngestNotificationOutcome(
                    transactionId = rowId,
                    status = TransactionStatus.PENDING,
                    entity = entity.copy(id = rowId)
                )
            }

            NotificationMatchResult.Unique -> {
                val entity = TransactionEntity(
                    type = parsed.type,
                    status = targetStatus,
                    amountCents = parsed.amountCents,
                    currency = "MYR",
                    merchant = parsed.merchant,
                    category = parsed.category,
                    paymentMethod = parsed.paymentMethod,
                    timestampMillis = parsed.timestampMillis,
                    source = RecordSource.NOTIFICATION,
                    transactionRef = parsed.transactionRef,
                    notificationKey = notificationKey,
                    notificationTextHash = parsed.textHash,
                    note = parsed.summaryNote,
                    needsReviewReason = reviewReason,
                    isAmountUnclear = parsed.isAmountUnclear,
                    isStatusUnclear = parsed.isStatusUnclear,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
                val rowId = dao.insert(entity)
                return@withLock IngestNotificationOutcome(
                    transactionId = rowId,
                    status = targetStatus,
                    entity = entity.copy(id = rowId)
                )
            }
        }
    }

    suspend fun confirmPendingByIdIfEligible(id: Long): ConfirmByIdOutcome = writeMutex.withLock {
        val existing = dao.getById(id) ?: return@withLock ConfirmByIdOutcome.NotFound
        if (existing.status != TransactionStatus.PENDING) {
            return@withLock ConfirmByIdOutcome.AlreadyPosted(existing)
        }
        if (!existing.canQuickConfirm()) {
            return@withLock ConfirmByIdOutcome.RequiresReview(existing)
        }
        val now = MalaysiaTime.nowMillis()
        val updatedRows = dao.confirmIfEligible(id = id, updatedAtMillis = now)
        if (updatedRows == 0) {
            val latest = dao.getById(id) ?: return@withLock ConfirmByIdOutcome.NotFound
            return@withLock if (latest.status != TransactionStatus.PENDING) {
                ConfirmByIdOutcome.AlreadyPosted(latest)
            } else {
                ConfirmByIdOutcome.RequiresReview(latest)
            }
        }
        val confirmed = dao.getById(id) ?: existing.copy(
            status = TransactionStatus.POSTED,
            isAmountUnclear = false,
            isStatusUnclear = false,
            needsReviewReason = null,
            updatedAtMillis = now
        )
        ConfirmByIdOutcome.Confirmed(confirmed)
    }

    suspend fun updateTransaction(entity: TransactionEntity) {
        dao.update(entity.copy(updatedAtMillis = MalaysiaTime.nowMillis()))
    }

    suspend fun confirmPendingTransaction(
        entity: TransactionEntity,
        amountCents: Long,
        merchant: String,
        category: String,
        type: TransactionType,
        paymentMethod: String
    ) = writeMutex.withLock {
        dao.update(
            entity.copy(
                amountCents = amountCents,
                merchant = merchant.trim().ifBlank { category },
                category = category,
                type = type,
                paymentMethod = paymentMethod,
                status = TransactionStatus.POSTED,
                isAmountUnclear = false,
                isStatusUnclear = false,
                needsReviewReason = null,
                updatedAtMillis = MalaysiaTime.nowMillis()
            )
        )
    }

    suspend fun deleteTransaction(id: Long) = writeMutex.withLock {
        dao.deleteById(id)
    }

    fun buildCsvContent(transactions: List<TransactionEntity>): String {
        val sb = StringBuilder()
        // UTF-8 BOM for clean Chinese display in Excel/WPS
        sb.append('\uFEFF')
        sb.append("时间(Asia/Kuala_Lumpur),类型,状态,金额(MYR),商家,分类,付款方式,来源,交易编号,已附收据,备注\n")
        for (tx in transactions) {
            val timeStr = MalaysiaTime.formatFullDateTime(tx.timestampMillis)
            val amountStr = MoneyFormatter.centsToDecimalInput(tx.amountCents).ifBlank { "0.00" }
            val hasReceipt = if (!tx.receiptImageUri.isNullOrBlank()) "是" else "否"
            val row = listOf(
                timeStr,
                tx.type.labelZh,
                tx.status.labelZh,
                amountStr,
                tx.merchant,
                tx.category,
                tx.paymentMethod,
                tx.source.labelZh,
                tx.transactionRef.orEmpty(),
                hasReceipt,
                tx.note
            ).joinToString(",") { escapeCsv(it) }
            sb.append(row).append('\n')
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}
