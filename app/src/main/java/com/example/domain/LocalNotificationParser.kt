package com.example.domain

import java.security.MessageDigest

sealed interface NotificationParseOutcome {
    data class Ignored(val reason: String) : NotificationParseOutcome

    data class ParsedTransaction(
        val type: TransactionType,
        val amountCents: Long,
        val isAmountUnclear: Boolean,
        val isStatusUnclear: Boolean,
        val merchant: String,
        val category: String,
        val paymentMethod: String,
        val transactionRef: String?,
        val timestampMillis: Long,
        val textHash: String,
        val summaryNote: String,
        val unclearReason: String?
    ) : NotificationParseOutcome
}

object LocalNotificationParser {

    private val noiseKeywords = listOf(
        "otp", "tac", "verification code", "one-time password", "one time password",
        "passcode", "security code", "do not share", "never share",
        "验证码", "动态码", "校验码", "请勿泄露",
        "promo", "promotion", "cashback up to", "win a ", "voucher", "discount",
        "flash sale", "limited time", "exclusive deal", "earn points", "reward points",
        "优惠", "广告", "抽奖", "免费领", "立减", "折扣券", "promosi"
    )

    private val failedKeywords = listOf(
        "failed", "unsuccessful", "declined", "rejected", "cancelled", "canceled",
        "insufficient balance", "insufficient funds", "expired", "timed out",
        "could not be processed", "unable to process",
        "失败", "未成功", "已取消", "余额不足", "交易被拒",
        "gagal", "tidak berjaya", "dibatalkan", "baki tidak mencukupi"
    )

    private val unclearStatusKeywords = listOf(
        "pending", "processing", "in progress", "awaiting", "verifying",
        "处理中", "待处理", "审核中", "dalam proses"
    )

    private val reloadTransferKeywords = listOf(
        "top up", "top-up", "topup", "reload successful", "reloaded", "wallet reload",
        "added to your wallet", "cash in", "self transfer", "transfer to own",
        "ewallet reload", "tng reload", "mae reload",
        "充值成功", "钱包充值", "加额", "账户充值", "tambah nilai", "tambahan nilai"
    )

    private val telcoExpenseKeywords = listOf(
        "prepaid", "mobile reload", "hotlink", "xpax", "digi", "umobile", "u mobile",
        "celcom", "maxis", "unifi", "bill payment", "话费"
    )

    private val incomeKeywords = listOf(
        "you received", "received rm", "received myr", "money received", "payment received",
        "credited", "duitnow received", "incoming transfer", "refund", "cashback credited",
        "已收款", "到账", "转入", "退款", "diterima", "terima bayaran", "dikreditkan"
    )

    private val expenseKeywords = listOf(
        "you paid", "paid rm", "paid myr", "payment of", "payment successful",
        "successful payment", "purchase", "spent", "charged", "debited",
        "duitnow qr", "qrpay", "transferred", "sent rm", "sent myr",
        "bayar", "pembayaran berjaya", "telah membayar",
        "付款成功", "已付款", "支付成功", "消费", "扣款", "成功向"
    )

    private val amountAfterVerbRegex = Regex(
        """(?:paid|payment\s+of|spent|charged|debited|received|reloaded|top\s*up|transferred|sent|bayar|sebanyak|付款|支付|消费|充值|收款)\s*(?:of|amount)?\s*(?:RM|MYR)\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val generalAmountRegex = Regex(
        """(?:RM|MYR)\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val suffixAmountRegex = Regex(
        """([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)\s*(?:RM|MYR)""",
        RegexOption.IGNORE_CASE
    )

    private val refRegex = Regex(
        """(?:Ref(?:erence)?(?:\s*(?:No|ID|#))?|Txn(?:\s*ID)?|Transaction\s*ID|Order\s*ID|Rujukan|交易编号|交易号|参考号)\s*[:#\-]?\s*([A-Z0-9][A-Z0-9\-]{4,31})""",
        RegexOption.IGNORE_CASE
    )

    private val merchantPatterns = listOf(
        Regex("""(?:paid|payment(?:\s+of)?|sent|transferred)\s+(?:RM|MYR)\s*[0-9.,]+\s+(?:to|at|for)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:spent|charged|debited)\s+(?:RM|MYR)\s*[0-9.,]+\s+(?:at|to|on)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:received)\s+(?:RM|MYR)\s*[0-9.,]+\s+(?:from)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:bayar|pembayaran)\s+(?:RM|MYR)\s*[0-9.,]+\s+(?:kepada|di)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:merchant|recipient|to|at|kepada|di|商家)\s*[:\-]\s*(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:向|在)\s*([^，。,.\n]+?)\s*(?:付款|支付|消费)""")
    )

    fun parse(
        packageName: String,
        title: String?,
        text: String?,
        bigText: String? = null,
        postTimeMillis: Long = MalaysiaTime.nowMillis(),
        appLabel: String? = null
    ): NotificationParseOutcome {
        val combinedParts = listOfNotNull(title?.trim(), bigText?.trim()?.takeIf { it.isNotBlank() } ?: text?.trim())
            .filter { it.isNotEmpty() }
        if (combinedParts.isEmpty()) {
            return NotificationParseOutcome.Ignored("空通知")
        }

        val fullText = combinedParts.joinToString(" ").replace(Regex("\\s+"), " ").trim()
        val lower = fullText.lowercase()

        if (failedKeywords.any { lower.contains(it) }) {
            return NotificationParseOutcome.Ignored("付款失败或已取消通知")
        }
        if (noiseKeywords.any { lower.contains(it) }) {
            return NotificationParseOutcome.Ignored("验证码或推广广告通知")
        }

        val isUnclearStatus = unclearStatusKeywords.any { lower.contains(it) }
        val isTelcoPrepaid = telcoExpenseKeywords.any { lower.contains(it) }
        val isReloadTransfer = !isTelcoPrepaid && reloadTransferKeywords.any { lower.contains(it) }
        val isIncome = incomeKeywords.any { lower.contains(it) }
        val isExpense = expenseKeywords.any { lower.contains(it) }

        val hasCurrencyHint = lower.contains("rm") || lower.contains("myr")
        if (!isReloadTransfer && !isIncome && !isExpense && !isUnclearStatus) {
            if (!hasCurrencyHint) {
                return NotificationParseOutcome.Ignored("非交易类通知")
            }
        }

        val type = when {
            isReloadTransfer -> TransactionType.TRANSFER
            isIncome && !isExpense -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }

        val amountCents = extractTransactionAmountCents(fullText)
        val isAmountUnclear = amountCents == null || amountCents <= 0L

        if (!isReloadTransfer && !isIncome && !isExpense && isAmountUnclear) {
            return NotificationParseOutcome.Ignored("非付款或金额通知")
        }

        val paymentMethod = MalaysianPaymentApps.resolvePaymentMethod(packageName, appLabel)
        val transactionRef = extractTransactionRef(fullText)
        val merchant = extractMerchant(fullText, type, paymentMethod)
        val category = CategorySuggester.suggest("$merchant $fullText", type)

        val unclearReason = when {
            isAmountUnclear && isUnclearStatus -> "金额和交易状态均不明确"
            isAmountUnclear -> "未能识别准确金额"
            isUnclearStatus -> "交易状态为处理中，请核实是否成功"
            else -> null
        }

        val safeSummary = fullText.take(140)
        return NotificationParseOutcome.ParsedTransaction(
            type = type,
            amountCents = amountCents ?: 0L,
            isAmountUnclear = isAmountUnclear,
            isStatusUnclear = isUnclearStatus,
            merchant = merchant,
            category = category,
            paymentMethod = paymentMethod,
            transactionRef = transactionRef,
            timestampMillis = postTimeMillis,
            textHash = sha256("$packageName|$fullText"),
            summaryNote = safeSummary,
            unclearReason = unclearReason
        )
    }

    private fun extractTransactionAmountCents(fullText: String): Long? {
        val verbMatch = amountAfterVerbRegex.find(fullText)
        if (verbMatch != null) {
            MoneyFormatter.parseInputToCents(verbMatch.groupValues[1])?.let { return it }
        }

        // Ignore amounts that directly follow balance / baki / 余额
        val balanceSplit = fullText.split(Regex("""\b(?:balance|baki|avail(?:able)?\s*bal)\b|余额""", RegexOption.IGNORE_CASE))
        val primarySegment = balanceSplit.firstOrNull().orEmpty()

        val prefixMatch = generalAmountRegex.find(primarySegment)
        if (prefixMatch != null) {
            MoneyFormatter.parseInputToCents(prefixMatch.groupValues[1])?.let { return it }
        }
        val suffixMatch = suffixAmountRegex.find(primarySegment)
        if (suffixMatch != null) {
            MoneyFormatter.parseInputToCents(suffixMatch.groupValues[1])?.let { return it }
        }
        return null
    }

    private fun extractTransactionRef(fullText: String): String? {
        val match = refRegex.find(fullText) ?: return null
        return match.groupValues[1].trim().uppercase()
    }

    private fun extractMerchant(
        fullText: String,
        type: TransactionType,
        paymentMethod: String
    ): String {
        if (type == TransactionType.TRANSFER) {
            return "$paymentMethod 充值"
        }
        for (regex in merchantPatterns) {
            val match = regex.find(fullText)
            if (match != null) {
                val raw = match.groupValues[1]
                val cleaned = cleanMerchantTail(raw)
                if (cleaned.isNotBlank()) return cleaned
            }
        }
        return if (type == TransactionType.INCOME) "收款入账" else "$paymentMethod 消费"
    }

    private fun cleanMerchantTail(raw: String): String {
        val stopRegex = Regex(
            """\s+(?:on\s+\d|at\s+\d|via\s+|using\s+|with\s+|ref(?:erence)?\b|txn\b|rujukan\b|bal(?:ance)?\b|baki\b)|[.,;\n]|余额|交易号|参考号""",
            RegexOption.IGNORE_CASE
        )
        val cut = stopRegex.find(raw)?.range?.first ?: raw.length
        return raw.substring(0, cut).trim().trimEnd('.', ',', '-', ':').take(48)
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}
