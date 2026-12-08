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
