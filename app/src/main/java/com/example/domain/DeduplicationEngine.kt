package com.example.domain

import com.example.data.TransactionEntity
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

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
        type: TransactionType
    ): DuplicateCandidate? {
        if (amountCents <= 0L) return null

        val normalizedRef = transactionRef?.trim()?.uppercase()?.takeIf { it.isNotBlank() }

        // Priority 1: Exact transaction reference match
        if (normalizedRef != null) {
            val refMatch = existing.firstOrNull { tx ->
                !tx.transactionRef.isNullOrBlank() &&
                    tx.transactionRef.trim().uppercase() == normalizedRef
            }
            if (refMatch != null) {
                return refMatch.toCandidate("交易编号一致 ($normalizedRef)")
            }
        }

        // Priority 2: Combined Amount + Time + Merchant check (amount alone is NEVER enough!)
        val normalizedCandidateMerchant = normalizeMerchant(merchant)
        val bestMatch = existing
            .filter { tx ->
                tx.type == type &&
                    tx.amountCents == amountCents &&
                    abs(tx.timestampMillis - timestampMillis) <= RECEIPT_MATCH_WINDOW_MS
            }
            .mapNotNull { tx ->
                val existingMerchantNorm = normalizeMerchant(tx.merchant)
                val timeDeltaMs = abs(tx.timestampMillis - timestampMillis)
                val similarity = merchantSimilarity(normalizedCandidateMerchant, existingMerchantNorm)
                val eitherGeneric = isGenericMerchant(tx.merchant) || isGenericMerchant(merchant)

                when {
                    similarity >= 0.45 -> tx to "金额、时间与商家高度匹配"
                    eitherGeneric && timeDeltaMs <= GENERIC_MERCHANT_WINDOW_MS ->
                        tx to "金额一致且交易时间相近"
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
        timestampMillis: Long
    ): TransactionEntity? {
        // 1. Exact notification key (notification updated / re-delivered by Android)
        existing.firstOrNull { it.notificationKey == notificationKey }?.let { return it }

        // 2. Same transaction reference
        val normRef = transactionRef?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        if (normRef != null) {
            existing.firstOrNull {
                !it.transactionRef.isNullOrBlank() && it.transactionRef.trim().uppercase() == normRef
            }?.let { return it }
        }

        // 3. Same notification content hash or identical amount+method+merchant pushed twice within 10 mins
        return existing.firstOrNull { tx ->
            val delta = abs(tx.timestampMillis - timestampMillis)
            delta <= NOTIFICATION_REPEAT_WINDOW_MS && (
                tx.notificationTextHash == textHash ||
                    (tx.amountCents == amountCents &&
                        tx.paymentMethod.equals(paymentMethod, ignoreCase = true) &&
                        merchantSimilarity(normalizeMerchant(tx.merchant), normalizeMerchant(merchant)) >= 0.7)
                )
        }
    }

    private fun isGenericMerchant(merchant: String): Boolean {
        val m = merchant.trim().lowercase()
        return m.isBlank() || m.endsWith("消费") || m == "未知商家" || m == "现金消费"
    }

    internal fun normalizeMerchant(raw: String): String {
        return raw.lowercase()
            .replace(Regex("""\b(sdn\s*bhd|bhd|enterprise|trading|restaurant|restoran|cafe|kedai)\b"""), " ")
            .replace(Regex("""[^a-z0-9\u4e00-\u9fa5\s]"""), " ")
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
        timestampMillis = timestampMillis,
        source = source,
        paymentMethod = paymentMethod,
        transactionRef = transactionRef,
        status = status,
        matchReason = reason
    )
}
