package com.example.domain

import com.example.data.TransactionEntity
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

sealed interface NotificationMatchResult {
    data object Unique : NotificationMatchResult
    data class ExactDuplicate(val existing: TransactionEntity) : NotificationMatchResult
    data class SuspectedDuplicate(val existing: TransactionEntity) : NotificationMatchResult
}

object DeduplicationEngine {

    private const val RECEIPT_MATCH_WINDOW_MS = 48L * 60L * 60L * 1000L
    private const val GENERIC_MERCHANT_WINDOW_MS = 2L * 60L * 60L * 1000L
    private const val NOTIFICATION_REPEAT_WINDOW_MS = 10L * 60L * 1000L
    private const val AUTO_RECORDED_COMPARE_WINDOW_MS = 15L * 60L * 1000L
    private const val AUTO_RECORDED_SUMMARY_WINDOW_MS = 2L * 60L * 1000L

    fun findDuplicateForReceipt(
        existing: List<TransactionEntity>,
        amountCents: Long,
        merchant: String,
        timestampMillis: Long,
        transactionRef: String?,
        type: TransactionType,
        currency: String = CurrencyCatalog.DEFAULT_CODE
    ): DuplicateCandidate? {
        if (amountCents <= 0L) return null

        val normalizedRef = transactionRef?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        val normCurrency = CurrencyCatalog.normalizeCode(currency)

        // Priority 1: Exact transaction reference match
        if (normalizedRef != null) {
            val refMatch = existing.firstOrNull { tx ->
                !tx.transactionRef.isNullOrBlank() &&
                    tx.transactionRef.trim().uppercase() == normalizedRef
            }
            if (refMatch != null) {
                return refMatch.toCandidate("${CanonicalReasons.DUP_EXACT_REF}|$normalizedRef")
            }
        }

        // Priority 2: Combined Currency + Amount + Time + Merchant check (amount alone is NEVER enough!)
        val normalizedCandidateMerchant = normalizeMerchant(merchant)
        val bestMatch = existing
            .filter { tx ->
                tx.type == type &&
                    tx.currency.equals(normCurrency, ignoreCase = true) &&
                    tx.amountCents == amountCents &&
                    abs(tx.timestampMillis - timestampMillis) <= RECEIPT_MATCH_WINDOW_MS
            }
            .mapNotNull { tx ->
                val existingMerchantNorm = normalizeMerchant(tx.merchant)
                val timeDeltaMs = abs(tx.timestampMillis - timestampMillis)
                val similarity = merchantSimilarity(normalizedCandidateMerchant, existingMerchantNorm)
                val eitherGeneric = isGenericMerchant(tx.merchant) || isGenericMerchant(merchant)

                when {
                    similarity >= 0.45 -> tx to CanonicalReasons.DUP_MERCHANT_TIME
                    eitherGeneric && timeDeltaMs <= GENERIC_MERCHANT_WINDOW_MS ->
                        tx to CanonicalReasons.DUP_GENERIC_TIME
                    else -> null
                }
            }
            .minByOrNull { (tx, _) -> abs(tx.timestampMillis - timestampMillis) }

        return bestMatch?.let { (tx, reason) -> tx.toCandidate(reason) }
    }

    fun findDuplicateForNotification(
        existing: List<TransactionEntity>,
        notificationKey: String,
        textHash: String,
        transactionRef: String?,
        amountCents: Long,
        merchant: String,
        paymentMethod: String,
        timestampMillis: Long,
        currency: String = CurrencyCatalog.DEFAULT_CODE
    ): TransactionEntity? = (matchNotification(
        existing = existing,
        notificationKey = notificationKey,
        textHash = textHash,
        transactionRef = transactionRef,
        amountCents = amountCents,
        merchant = merchant,
        paymentMethod = paymentMethod,
        timestampMillis = timestampMillis,
        currency = currency
    ) as? NotificationMatchResult.ExactDuplicate)?.existing

    fun matchNotification(
        existing: List<TransactionEntity>,
        notificationKey: String,
        textHash: String,
        transactionRef: String?,
        amountCents: Long,
        merchant: String,
        paymentMethod: String,
        timestampMillis: Long,
        currency: String = CurrencyCatalog.DEFAULT_CODE
    ): NotificationMatchResult {
        val normRef = transactionRef?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        val normMethod = paymentMethod.trim()
        val normCurrency = CurrencyCatalog.normalizeCode(currency)

        // 1. Same bank/paymentMethod + same transaction reference => definitively the same transaction
        if (normRef != null) {
            existing.firstOrNull { tx ->
                tx.paymentMethod.equals(normMethod, ignoreCase = true) &&
                    !tx.transactionRef.isNullOrBlank() &&
                    tx.transactionRef.trim().uppercase() == normRef
            }?.let { return NotificationMatchResult.ExactDuplicate(it) }
        }

        // 2. Match the original Android delivery. Banks can reuse the same key and text.
        existing.firstOrNull { tx ->
            if (!tx.paymentMethod.equals(normMethod, ignoreCase = true)) return@firstOrNull false
            val existingRef = tx.transactionRef?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
            if (normRef != null && existingRef != null && existingRef != normRef) {
                return@firstOrNull false
            }
            tx.notificationTextHash == textHash &&
                tx.notificationKey == notificationKey &&
                tx.timestampMillis == timestampMillis
        }?.let { return NotificationMatchResult.ExactDuplicate(it) }

        // 3. If both transactions have explicit, different refs, NEVER merge or treat as suspected duplicate
        if (normRef != null) {
            return NotificationMatchResult.Unique
        }

        // 4. Keep similar notifications without a reference as separate records for review.
        val normMerchant = normalizeMerchant(merchant)
        val suspected = existing.firstOrNull { tx ->
            if (!tx.paymentMethod.equals(normMethod, ignoreCase = true)) return@firstOrNull false
            if (!tx.currency.equals(normCurrency, ignoreCase = true)) return@firstOrNull false
            val delta = abs(tx.timestampMillis - timestampMillis)
            delta <= NOTIFICATION_REPEAT_WINDOW_MS &&
                amountCents > 0L &&
                tx.amountCents == amountCents &&
                (tx.notificationTextHash == textHash ||
                    merchantSimilarity(normalizeMerchant(tx.merchant), normMerchant) >= 0.7)
        }
        return if (suspected != null) {
            NotificationMatchResult.SuspectedDuplicate(suspected)
        } else {
            NotificationMatchResult.Unique
        }
    }

    /**
     * Checks whether a candidate transaction that is about to be saved as PENDING
     * matches a transaction that has already been auto-recorded (POSTED).
     */
    fun findAlreadyAutoRecordedMatch(
        existing: List<TransactionEntity>,
        candidate: TransactionEntity
    ): TransactionEntity? {
        val candRef = candidate.transactionRef?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        val candCurrency = CurrencyCatalog.normalizeCode(candidate.currency)
        val candMethod = candidate.paymentMethod.trim()
        val candMerchantNorm = normalizeMerchant(candidate.merchant)
        val candUnclearOrRetained = candidate.isAmountUnclear ||
            candidate.isStatusUnclear ||
            candidate.needsReviewReason == CanonicalReasons.RETAINED_NOTIFICATION

        return existing
            .filter { it.status == TransactionStatus.POSTED }
            .firstOrNull { tx ->
                val txRef = tx.transactionRef?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
                if (candRef != null && txRef != null && candRef != txRef) {
                    return@firstOrNull false
                }
                if (candRef != null && txRef != null && candRef == txRef &&
                    (samePaymentChannel(tx.paymentMethod, candMethod) ||
                        (candidate.amountCents > 0L && tx.amountCents == candidate.amountCents &&
                            tx.currency.equals(candCurrency, ignoreCase = true)))
                ) {
                    return@firstOrNull true
                }

                if (tx.source != RecordSource.NOTIFICATION) return@firstOrNull false
                if (!samePaymentChannel(tx.paymentMethod, candMethod)) return@firstOrNull false

                val delta = abs(tx.timestampMillis - candidate.timestampMillis)
                if (delta > AUTO_RECORDED_COMPARE_WINDOW_MS) return@firstOrNull false
                if (candidate.amountCents > 0L && !tx.currency.equals(candCurrency, ignoreCase = true)) {
                    return@firstOrNull false
                }

                if (!candidate.notificationTextHash.isNullOrBlank() &&
                    tx.notificationTextHash == candidate.notificationTextHash &&
                    (candidate.amountCents == 0L || tx.amountCents == candidate.amountCents)
                ) {
                    return@firstOrNull true
                }

                if (candidate.amountCents > 0L && tx.amountCents == candidate.amountCents) {
                    if (!compatibleAutoRecordedType(tx.type, candidate.type, candUnclearOrRetained)) {
                        return@firstOrNull false
                    }
                    val similarity = merchantSimilarity(normalizeMerchant(tx.merchant), candMerchantNorm)
                    if (similarity >= 0.55) return@firstOrNull true
                    if (merchantMentionedInNote(tx.merchant, candidate.note) ||
                        merchantMentionedInNote(candidate.merchant, tx.note)
                    ) {
                        return@firstOrNull true
                    }
                    if (candUnclearOrRetained && isPlaceholderMerchant(candidate.merchant, candMethod)) {
                        return@firstOrNull true
                    }
                }

                if (candidate.amountCents == 0L &&
                    candUnclearOrRetained &&
                    delta <= AUTO_RECORDED_SUMMARY_WINDOW_MS &&
                    compatibleAutoRecordedType(tx.type, candidate.type, true) &&
                    isCandidateCoveredByExistingNote(candidate, tx.note)
                ) {
                    return@firstOrNull true
                }

                false
            }
    }

    private fun samePaymentChannel(a: String, b: String): Boolean {
        val na = a.trim().lowercase()
        val nb = b.trim().lowercase()
        if (na == nb) return true
        val shopeeFamily = setOf("shopee", "shopeepay")
        return na in shopeeFamily && nb in shopeeFamily
    }

    private fun compatibleAutoRecordedType(
        existingType: TransactionType,
        candidateType: TransactionType,
        candidateUnclearOrRetained: Boolean
    ): Boolean {
        if (existingType == candidateType) return true
        return candidateUnclearOrRetained &&
            candidateType == TransactionType.EXPENSE &&
            existingType == TransactionType.TRANSFER
    }

    private fun merchantMentionedInNote(merchant: String, note: String): Boolean {
        val normMerchant = normalizeMerchant(merchant)
        if (normMerchant.length < 3 || isGenericMerchant(merchant)) return false
        return normalizeMerchant(note).contains(normMerchant)
    }

    private fun isCandidateCoveredByExistingNote(
        candidate: TransactionEntity,
        existingNote: String
    ): Boolean {
        val noteNorm = normalizeForCoverage(existingNote)
        if (noteNorm.length < 4) return false
        val parts = listOf(candidate.note, candidate.merchant)
            .map(::normalizeForCoverage)
            .filter { it.length >= 4 && !isPlaceholderMerchant(it, candidate.paymentMethod) }
        return parts.any { part -> noteNorm.contains(part) }
    }

    private fun normalizeForCoverage(raw: String): String =
        raw.lowercase()
            .replace(Regex("""[|•·]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun isPlaceholderMerchant(merchant: String, paymentMethod: String): Boolean {
        if (isGenericMerchant(merchant)) return true
        val m = merchant.trim().lowercase()
        return m == paymentMethod.trim().lowercase() ||
            m.endsWith("消费") ||
            m.endsWith("转账") ||
            m.endsWith("转帐") ||
            m.endsWith("收款") ||
            m.endsWith("充值") ||
            m.endsWith("通知") ||
            m.contains("alert") ||
            m.contains("notification") ||
            m.contains("payment successful") ||
            m.contains("transaction") ||
            m.contains("securetac") ||
            m.contains("secure2u")
    }

    private fun isGenericMerchant(merchant: String): Boolean {
        val m = merchant.trim().lowercase()
        return m.isBlank() || m.endsWith("消费") || m == "未知商家" || m == "现金消费"
    }

    internal fun normalizeMerchant(raw: String): String {
        return raw.lowercase()
            .replace(Regex("""\b(sdn\s*bhd|bhd|enterprise|trading|restaurant|restoran|cafe|kedai)\b"""), " ")
            .replace(Regex("""[^a-z0-9\u4e00-\u9fa5\u0e00-\u0e7f\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    internal fun merchantSimilarity(a: String, b: String): Double {
        if (a.isBlank() || b.isBlank()) return 0.0
        if (a == b) return 1.0
        if (a.contains(b) || b.contains(a)) return 0.85

        val tokensA = a.split(" ").filter { it.isNotBlank() }.toSet()
        val tokensB = b.split(" ").filter { it.isNotBlank() }.toSet()
        if (tokensA.isNotEmpty() && tokensB.isNotEmpty()) {
            val intersection = tokensA.intersect(tokensB).size
            val union = tokensA.union(tokensB).size
            if (intersection > 0) {
                val jaccard = intersection.toDouble() / union.toDouble()
                if (jaccard >= 0.45) return jaccard
            }
        }

        val dist = levenshtein(a, b)
        val maxLen = max(a.length, b.length)
        return if (maxLen == 0) 0.0 else 1.0 - dist.toDouble() / maxLen.toDouble()
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = temp
            }
        }
        return dp[b.length]
    }

    private fun TransactionEntity.toCandidate(reason: String) = DuplicateCandidate(
        id = id,
        merchant = merchant,
        amountCents = amountCents,
        currency = currency,
        timestampMillis = timestampMillis,
        source = source,
        paymentMethod = paymentMethod,
        transactionRef = transactionRef,
        status = status,
        matchReason = reason
    )
}
