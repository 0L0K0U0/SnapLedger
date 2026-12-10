package com.example.data

import com.example.domain.AutoRecordMode
import com.example.domain.CanonicalReasons
import com.example.domain.CurrencyCatalog
import com.example.domain.DeduplicationEngine
import com.example.domain.DuplicateCandidate
import com.example.domain.LedgerTime
import com.example.domain.MalaysiaTime
import com.example.domain.MoneyFormatter
import com.example.domain.NotificationMatchResult
import com.example.domain.NotificationParseOutcome
import com.example.domain.ParsedSentenceItem
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.domain.WalletTransfers
import com.example.ui.i18n.AppResourceAccessor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId
import java.util.Locale

data class IngestNotificationOutcome(
    val transactionId: Long,
    val status: TransactionStatus,
    val entity: TransactionEntity,
    val isNewlyRecorded: Boolean = false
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
        receiptImageUri: String? = null,
        currency: String = CurrencyCatalog.DEFAULT_CODE
    ): Long {
        val now = LedgerTime.nowMillis()
        val cleanMerchant = merchant.trim().ifBlank { category }
        val normalizedCurrency = CurrencyCatalog.normalizeCode(currency)
        val entity = TransactionEntity(
            type = type,
            status = TransactionStatus.POSTED,
            amountCents = amountCents,
            currency = normalizedCurrency,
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
        val now = LedgerTime.nowMillis()
        val entities = items.map { item ->
            TransactionEntity(
                type = item.type,
                status = TransactionStatus.POSTED,
                amountCents = item.amountCents,
                currency = CurrencyCatalog.normalizeCode(item.currency),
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
        type: TransactionType,
        currency: String = CurrencyCatalog.DEFAULT_CODE
    ): DuplicateCandidate? {
        val existing = dao.getAllSnapshot()
        return DeduplicationEngine.findDuplicateForReceipt(
            existing = existing,
            amountCents = amountCents,
            merchant = merchant,
            timestampMillis = timestampMillis,
            transactionRef = transactionRef,
            type = type,
            currency = currency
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
        val now = LedgerTime.nowMillis()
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
        val parsedCurrency = CurrencyCatalog.normalizeCode(parsed.currency)
        val delivery = WalletTransfers.deliveryKey(notificationKey, parsed.textHash, parsed.timestampMillis)
        if (parsed.walletTransferSide != null) {
            val linked = existing.firstOrNull { tx ->
                tx.walletTransferSide != parsed.walletTransferSide && (
                    tx.walletTransferPeerDelivery == delivery ||
                        (!parsed.transactionRef.isNullOrBlank() &&
                            tx.walletTransferPeerReference.equals(parsed.transactionRef, ignoreCase = true))
                    )
            }
            if (linked != null) return@withLock linked.ingestOutcome()
        }
        val match = DeduplicationEngine.matchNotification(
            existing = existing,
            notificationKey = notificationKey,
            textHash = parsed.textHash,
            transactionRef = parsed.transactionRef,
            amountCents = parsed.amountCents,
            merchant = parsed.merchant,
            paymentMethod = parsed.paymentMethod,
            timestampMillis = parsed.timestampMillis,
            currency = parsedCurrency
        )
        val now = LedgerTime.nowMillis()

        val shouldBePending = parsed.isAmountUnclear ||
            parsed.isStatusUnclear ||
            mode == AutoRecordMode.CONFIRM_FIRST

        val targetStatus = if (shouldBePending) TransactionStatus.PENDING else TransactionStatus.POSTED
        val reviewReason = parsed.unclearReason ?: if (mode == AutoRecordMode.CONFIRM_FIRST) {
            CanonicalReasons.CONFIRM_FIRST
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
                val updatedCurrency = if (useIncomingAmount) parsedCurrency else duplicate.currency
                val needsWalletReview = duplicate.needsReviewReason == CanonicalReasons.WALLET_TRANSFER_REVIEW
                val updatedShouldBePending = needsWalletReview || updatedIsAmountUnclear ||
                    updatedIsStatusUnclear ||
                    mode == AutoRecordMode.CONFIRM_FIRST
                val updatedStatus = if (duplicate.status == TransactionStatus.PENDING && !updatedShouldBePending) {
                    TransactionStatus.POSTED
                } else {
                    duplicate.status
                }
                val updatedReviewReason = when {
                    updatedStatus == TransactionStatus.POSTED -> null
                    needsWalletReview -> CanonicalReasons.WALLET_TRANSFER_REVIEW
                    !updatedIsAmountUnclear && !updatedIsStatusUnclear ->
                        if (mode == AutoRecordMode.CONFIRM_FIRST) CanonicalReasons.CONFIRM_FIRST else null
                    else -> parsed.unclearReason ?: duplicate.needsReviewReason
                }
                val upgradingFromRetained = duplicate.needsReviewReason == CanonicalReasons.RETAINED_NOTIFICATION &&
                    parsed.unclearReason != CanonicalReasons.RETAINED_NOTIFICATION
                val updatedMerchant = if (
                    upgradingFromRetained ||
                    ((duplicate.merchant.endsWith("消费") || duplicate.merchant.isBlank()) &&
                        parsed.merchant.isNotBlank())
                ) {
                    parsed.merchant
                } else {
                    duplicate.merchant
                }
                val identifiedTransfer = duplicate.isConfirmedWalletTransfer || parsed.identifiesWalletTransfer
                val updatedType = when {
                    identifiedTransfer -> TransactionType.TRANSFER
                    upgradingFromRetained -> parsed.type
                    else -> duplicate.type
                }
                val updatedCategory = when {
                    identifiedTransfer -> "充值转账"
                    upgradingFromRetained -> parsed.category
                    else -> duplicate.category
                }
                val updatedNote = if (upgradingFromRetained && parsed.summaryNote.isNotBlank()) {
                    parsed.summaryNote
                } else {
                    duplicate.note
                }
                val updated = duplicate.copy(
                    type = updatedType,
                    amountCents = updatedAmountCents,
                    currency = updatedCurrency,
                    isAmountUnclear = updatedIsAmountUnclear,
                    isStatusUnclear = updatedIsStatusUnclear,
                    merchant = if (identifiedTransfer) WalletTransfers.ROUTE else updatedMerchant,
                    category = updatedCategory,
                    note = updatedNote,
                    walletTransferSide = duplicate.walletTransferSide ?: parsed.walletTransferSide,
                    isWalletTransfer = identifiedTransfer,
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

            is NotificationMatchResult.SuspectedDuplicate, NotificationMatchResult.Unique -> {
                val isRetained = parsed.unclearReason == CanonicalReasons.RETAINED_NOTIFICATION
                val recognized = !isRetained && parsed.identifiesWalletTransfer
                val entity = TransactionEntity(
                    type = if (recognized) TransactionType.TRANSFER else parsed.type,
                    status = targetStatus,
                    amountCents = parsed.amountCents,
                    currency = parsedCurrency,
                    merchant = if (recognized) WalletTransfers.ROUTE else parsed.merchant,
                    category = if (recognized) "充值转账" else parsed.category,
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
                    updatedAtMillis = now,
                    walletTransferSide = if (isRetained) null else parsed.walletTransferSide,
                    isWalletTransfer = recognized
                )
                val candidates = if (isRetained) emptyList() else WalletTransfers.candidatesFor(entity, existing)
                val sameReference = candidates.filter { peer ->
                    !entity.transactionRef.isNullOrBlank() &&
                        entity.transactionRef.equals(peer.transactionRef, ignoreCase = true)
                }
                val confirmed = if (sameReference.isNotEmpty()) {
                    sameReference.singleOrNull()
                } else {
                    candidates.singleOrNull()?.takeIf { recognized && it.isConfirmedWalletTransfer }
                }
                if (confirmed != null) {
                    val status = when {
                        confirmed.isConfirmedWalletTransfer && confirmed.status == TransactionStatus.POSTED ->
                            TransactionStatus.POSTED
                        confirmed.status == TransactionStatus.PENDING || targetStatus == TransactionStatus.PENDING ->
                            TransactionStatus.PENDING
                        else -> TransactionStatus.POSTED
                    }
                    val updated = confirmed.withWalletPeer(entity, status)
                    dao.update(updated)
                    return@withLock updated.ingestOutcome()
                }
                val toSave = when {
                    candidates.isNotEmpty() -> entity.copy(
                        status = TransactionStatus.PENDING,
                        needsReviewReason = CanonicalReasons.WALLET_TRANSFER_REVIEW
                    )
                    match is NotificationMatchResult.SuspectedDuplicate -> entity.copy(
                        status = TransactionStatus.PENDING,
                        needsReviewReason = parsed.unclearReason ?: CanonicalReasons.SUSPECTED_DUPLICATE
                    )
                    else -> entity
                }
                if (toSave.status == TransactionStatus.PENDING) {
                    val alreadyRecorded = DeduplicationEngine.findAlreadyAutoRecordedMatch(
                        existing = existing,
                        candidate = toSave
                    )
                    if (alreadyRecorded != null) {
                        return@withLock alreadyRecorded.ingestOutcome(isNewlyRecorded = false)
                    }
                }
                return@withLock toSave.copy(id = dao.insert(toSave)).ingestOutcome(isNewlyRecorded = true)
            }
        }
    }

    private fun TransactionEntity.ingestOutcome(isNewlyRecorded: Boolean = false) =
        IngestNotificationOutcome(id, status, this, isNewlyRecorded = isNewlyRecorded)

    private fun TransactionEntity.withWalletPeer(peer: TransactionEntity, targetStatus: TransactionStatus) = copy(
        type = TransactionType.TRANSFER,
        status = targetStatus,
        merchant = WalletTransfers.ROUTE,
        category = "充值转账",
        isWalletTransfer = true,
        walletTransferPeerDelivery = WalletTransfers.deliveryKey(
            peer.notificationKey, peer.notificationTextHash, peer.timestampMillis
        ),
        walletTransferPeerReference = peer.transactionRef,
        needsReviewReason = CanonicalReasons.CONFIRM_FIRST.takeIf { targetStatus == TransactionStatus.PENDING },
        updatedAtMillis = LedgerTime.nowMillis()
    )

    suspend fun confirmWalletTransfer(pendingId: Long, counterpartId: Long): Boolean = writeMutex.withLock {
        val pending = dao.getById(pendingId) ?: return@withLock false
        if (pending.status != TransactionStatus.PENDING ||
            pending.needsReviewReason != CanonicalReasons.WALLET_TRANSFER_REVIEW
        ) return@withLock false
        val counterpart = dao.getById(counterpartId) ?: return@withLock false
        if (WalletTransfers.candidatesFor(pending, listOf(counterpart)).isEmpty()) return@withLock false
        dao.finishWalletTransfer(counterpart.withWalletPeer(pending, TransactionStatus.POSTED), pendingId)
        true
    }

    suspend fun confirmPendingByIdIfEligible(id: Long): ConfirmByIdOutcome = writeMutex.withLock {
        val existing = dao.getById(id) ?: return@withLock ConfirmByIdOutcome.NotFound
        if (existing.status != TransactionStatus.PENDING) {
            return@withLock ConfirmByIdOutcome.AlreadyPosted(existing)
        }
        if (!existing.canQuickConfirm()) {
            return@withLock ConfirmByIdOutcome.RequiresReview(existing)
        }
        val now = LedgerTime.nowMillis()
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
        dao.update(entity.copy(updatedAtMillis = LedgerTime.nowMillis()))
    }

    suspend fun confirmPendingTransaction(
        entity: TransactionEntity,
        amountCents: Long,
        merchant: String,
        category: String,
        type: TransactionType,
        paymentMethod: String
    ) = writeMutex.withLock {
        val latest = dao.getById(entity.id) ?: return@withLock
        if (latest.status != TransactionStatus.PENDING) return@withLock
        dao.update(
            latest.copy(
                amountCents = amountCents,
                merchant = merchant.trim().ifBlank { category },
                category = category,
                type = type,
                paymentMethod = paymentMethod,
                status = TransactionStatus.POSTED,
                isAmountUnclear = false,
                isStatusUnclear = false,
                isWalletTransfer = latest.isWalletTransfer && type == TransactionType.TRANSFER,
                walletTransferSide = latest.walletTransferSide.takeUnless {
                    latest.needsReviewReason == CanonicalReasons.WALLET_TRANSFER_REVIEW
                },
                needsReviewReason = null,
                updatedAtMillis = LedgerTime.nowMillis()
            )
        )
    }

    suspend fun deleteTransaction(id: Long) = writeMutex.withLock {
        dao.deleteById(id)
    }

    fun buildCsvContent(
        transactions: List<TransactionEntity>,
        zoneId: ZoneId = MalaysiaTime.ZONE_ID,
        regionLocale: Locale = Locale.getDefault(),
        use24Hour: Boolean = true,
        appRes: AppResourceAccessor? = null
    ): String {
        val sb = StringBuilder()
        // UTF-8 BOM for clean UTF-8 display in Excel/WPS
        sb.append('\uFEFF')
        sb.append("Time(${zoneId.id}),Type,Status,Currency,Amount,Merchant,Category,PaymentMethod,Source,Reference,Receipt,Note\n")
        for (tx in transactions) {
            val timeStr = LedgerTime.formatFullDateTime(tx.timestampMillis, zoneId, regionLocale, use24Hour)
            val cur = CurrencyCatalog.normalizeCode(tx.currency)
            val zeroStr = if (CurrencyCatalog.fractionDigits(cur) == 0) "0" else "0." + "0".repeat(CurrencyCatalog.fractionDigits(cur))
            val amountStr = MoneyFormatter.minorUnitsToDecimalInput(tx.amountCents, cur).ifBlank { zeroStr }
            val hasReceipt = if (!tx.receiptImageUri.isNullOrBlank()) "Yes" else "No"
            val typeStr = appRes?.typeLabel(tx.type) ?: tx.type.labelZh
            val statusStr = appRes?.statusLabel(tx.status) ?: tx.status.labelZh
            val catStr = appRes?.categoryLabel(tx.category) ?: tx.category
            val pmStr = appRes?.paymentMethodLabel(tx.paymentMethod) ?: tx.paymentMethod
            val srcStr = appRes?.sourceLabel(tx.source) ?: tx.source.labelZh
            val row = listOf(
                timeStr,
                typeStr,
                statusStr,
                cur,
                amountStr,
                tx.merchant,
                catStr,
                pmStr,
                srcStr,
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
