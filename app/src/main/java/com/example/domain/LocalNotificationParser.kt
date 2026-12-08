package com.example.domain

import java.security.MessageDigest
import java.util.Locale

sealed interface NotificationParseOutcome {
    data class Ignored(val reason: String) : NotificationParseOutcome

    data class ParsedTransaction(
        val type: TransactionType,
        val amountCents: Long,
        val currency: String = CurrencyCatalog.DEFAULT_CODE,
        val isAmountUnclear: Boolean,
        val isStatusUnclear: Boolean,
        val merchant: String,
        val category: String,
        val paymentMethod: String,
        val transactionRef: String?,
        val timestampMillis: Long,
        val textHash: String,
        val summaryNote: String,
        val unclearReason: String?,
        val walletTransferSide: WalletTransferSide? = null,
        val identifiesWalletTransfer: Boolean = false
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
        "successful payment", "transaction successful", "payment completed", "payment confirmed",
        "purchase", "spent", "charged", "debited", "deducted",
        "duitnow qr", "qrpay", "transferred", "sent rm", "sent myr",
        "bayar", "pembayaran berjaya", "pembayaran", "telah membayar", "transaksi berjaya",
        "付款成功", "已付款", "支付成功", "已支付", "支付完成", "消费", "扣款", "扣费", "成功向"
    )

    private val standalonePaidRegex = Regex("""\bpaid\b""")

    private val nonPaymentOrderKeywords = listOf(
        "准备发货", "待发货", "已发货", "派送中", "配送中", "运输中",
        "已送达", "已签收", "待收货", "待评价", "物流", "快递", "揽收",
        "preparing to ship", "ready to ship", "being packed", "order packed",
        "has shipped", "shipped out", "out for delivery", "in transit",
        "parcel delivered", "has been delivered", "track your order", "rate your order",
        "sedang dihantar", "sedang dikemas", "dalam pengiriman", "siap dikirim"
    )

    private val explicitSettledPaymentKeywords = listOf(
        "payment successful", "successful payment", "transaction successful",
        "payment completed", "payment confirmed", "you paid", "debited", "charged", "deducted",
        "pembayaran berjaya", "telah membayar", "transaksi berjaya",
        "付款成功", "已付款", "支付成功", "已支付", "支付完成", "扣款", "扣费"
    )

    private const val CUR_TOKENS =
        """RM|MYR|SGD|S\$|USD|US\$|THB|฿|IDR|Rp|TWD|NT\$|JPY|CNY|RMB|KRW|GBP|£|EUR|€|KWD|BHD|AUD|HKD"""
    private const val AMT_NUM =
        """([0-9]{1,3}(?:,[0-9]{3})+(?:\.[0-9]{1,3})?|[0-9]{1,3}(?:\.[0-9]{3})+(?:,[0-9]{1,3})?|[0-9]+(?:[.,][0-9]{1,3})?)"""

    private val amountAfterVerbRegex = Regex(
        """(?:paid|payment\s+of|spent|charged|debited|received|reloaded|top\s*up|transferred|sent|bayar|sebanyak|付款|支付|消费|充值|收款)\s*(?:of|amount)?\s*($CUR_TOKENS)\s*$AMT_NUM""",
        RegexOption.IGNORE_CASE
    )

    private val generalAmountRegex = Regex(
        """($CUR_TOKENS)\s*$AMT_NUM""",
        RegexOption.IGNORE_CASE
    )

    private val suffixAmountRegex = Regex(
        """$AMT_NUM\s*($CUR_TOKENS)""",
        RegexOption.IGNORE_CASE
    )

    private val refRegex = Regex(
        """(?:Ref(?:erence)?(?:\s*(?:No|ID|#))?|Txn(?:\s*ID)?|Transaction\s*ID|Order\s*ID|Rujukan|交易编号|交易号|参考号)\s*[:#\-]?\s*([A-Z0-9][A-Z0-9\-]{4,31})""",
        RegexOption.IGNORE_CASE
    )

    private val merchantPatterns = listOf(
        Regex("""(?:paid|payment(?:\s+of)?|sent|transferred)\s+(?:$CUR_TOKENS)\s*[0-9.,]+\s+(?:to|at|for)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:spent|charged|debited)\s+(?:$CUR_TOKENS)\s*[0-9.,]+\s+(?:at|to|on)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:received)\s+(?:$CUR_TOKENS)\s*[0-9.,]+\s+(?:from)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:bayar|pembayaran)\s+(?:$CUR_TOKENS)\s*[0-9.,]+\s+(?:kepada|di)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:merchant|recipient|to|at|kepada|di|商家)\s*[:\-]\s*(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:向|在)\s*([^，。,.\n]+?)\s*(?:付款|支付|消费)""")
    )

    fun parse(
        packageName: String,
        title: String?,
        text: String?,
        bigText: String? = null,
        postTimeMillis: Long = LedgerTime.nowMillis(),
        appLabel: String? = null
    ): NotificationParseOutcome {
        val combinedParts = listOfNotNull(title?.trim(), bigText?.trim()?.takeIf { it.isNotBlank() } ?: text?.trim())
            .filter { it.isNotEmpty() }
        if (combinedParts.isEmpty()) {
            return NotificationParseOutcome.Ignored("Empty notification")
        }

        val fullText = combinedParts.joinToString(" ").replace(Regex("\\s+"), " ").trim()
        val lower = fullText.lowercase()

        if (failedKeywords.any { lower.contains(it) }) {
            return NotificationParseOutcome.Ignored("Failed or cancelled payment")
        }
        if (noiseKeywords.any { lower.contains(it) }) {
            return NotificationParseOutcome.Ignored("OTP or promo notification")
        }

        val isOrderLogistics = nonPaymentOrderKeywords.any { lower.contains(it) }
        val hasExplicitSettledPayment = explicitSettledPaymentKeywords.any { lower.contains(it) }
        if (isOrderLogistics && !hasExplicitSettledPayment) {
            return NotificationParseOutcome.Ignored("Order status or logistics notification")
        }

        val isUnclearStatus = unclearStatusKeywords.any { lower.contains(it) }
        val isTelcoPrepaid = telcoExpenseKeywords.any { lower.contains(it) }
        val isReloadTransfer = !isTelcoPrepaid && reloadTransferKeywords.any { lower.contains(it) }
        val isIncome = incomeKeywords.any { lower.contains(it) }
        val hasStandalonePaid = standalonePaidRegex.containsMatchIn(lower) &&
            !lower.contains("not paid") &&
            !lower.contains("to be paid")
        val isExpense = expenseKeywords.any { lower.contains(it) } || hasStandalonePaid

        if (!isReloadTransfer && !isIncome && !isExpense && !isUnclearStatus && !isTelcoPrepaid) {
            return NotificationParseOutcome.Ignored("Non-transaction notification")
        }

        val extracted = extractAmountAndCurrency(fullText)

        val parsedType = when {
            isReloadTransfer -> TransactionType.TRANSFER
            isIncome && !isExpense -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }
        val walletTransferSide = WalletTransfers.identify(packageName, fullText, parsedType)
        val type = if (walletTransferSide == WalletTransferSide.SHOPEE_PAY_IN &&
            parsedType == TransactionType.EXPENSE
        ) TransactionType.INCOME else parsedType

        val amountCents = extracted?.first
        val detectedCurrency = extracted?.second ?: CurrencyCatalog.DEFAULT_CODE
        val isAmountUnclear = amountCents == null || amountCents <= 0L

        if (!isReloadTransfer && !isIncome && !isExpense && !isTelcoPrepaid && isAmountUnclear) {
            return NotificationParseOutcome.Ignored("No payment intent or amount")
        }

        val paymentMethod = MalaysianPaymentApps.resolvePaymentMethod(packageName, appLabel)
        val transactionRef = extractTransactionRef(fullText)
        val merchant = extractMerchant(fullText, type, paymentMethod)
        val category = CategorySuggester.suggest("$merchant $fullText", type)

        val unclearReason = when {
            isAmountUnclear && isUnclearStatus -> CanonicalReasons.UNCLEAR_BOTH
            isAmountUnclear -> CanonicalReasons.UNCLEAR_AMOUNT
            isUnclearStatus -> CanonicalReasons.UNCLEAR_STATUS
            else -> null
        }

        val safeSummary = fullText.take(140)
        return NotificationParseOutcome.ParsedTransaction(
            type = type,
            amountCents = amountCents ?: 0L,
            currency = detectedCurrency,
            isAmountUnclear = isAmountUnclear,
            isStatusUnclear = isUnclearStatus,
            merchant = merchant,
            category = category,
            paymentMethod = paymentMethod,
            transactionRef = transactionRef,
            timestampMillis = postTimeMillis,
            textHash = sha256("$packageName|$fullText"),
            summaryNote = safeSummary,
            unclearReason = unclearReason,
            walletTransferSide = walletTransferSide,
            identifiesWalletTransfer = WalletTransfers.identifiesBothWallets(walletTransferSide, fullText)
        )
    }

    private fun normalizeCurrencyToken(token: String): String {
        return when (token.trim().uppercase(Locale.ROOT)) {
            "RM", "MYR" -> "MYR"
            "SGD", "S$" -> "SGD"
            "USD", "US$" -> "USD"
            "THB", "฿" -> "THB"
            "IDR", "RP" -> "IDR"
            "TWD", "NT$" -> "TWD"
            "JPY" -> "JPY"
            "CNY", "RMB" -> "CNY"
            "KRW" -> "KRW"
            "GBP", "£" -> "GBP"
            "EUR", "€" -> "EUR"
            "KWD" -> "KWD"
            "BHD" -> "BHD"
            "AUD" -> "AUD"
            "HKD" -> "HKD"
            else -> CurrencyCatalog.normalizeCode(token)
        }
    }

    private fun extractAmountAndCurrency(fullText: String): Pair<Long, String>? {
        val verbMatch = amountAfterVerbRegex.find(fullText)
        if (verbMatch != null) {
            val cur = normalizeCurrencyToken(verbMatch.groupValues[1])
            val parseLocale = if (cur == "IDR") Locale.forLanguageTag("in-ID") else Locale.US
            MoneyFormatter.parseInputToMinorUnits(verbMatch.groupValues[2], cur, parseLocale)
                ?.takeIf { it > 0L }
                ?.let { return it to cur }
        }

        // Ignore amounts that directly follow balance / baki / 余额
        val balanceSplit = fullText.split(Regex("""\b(?:balance|baki|avail(?:able)?\s*bal)\b|余额""", RegexOption.IGNORE_CASE))
        val primarySegment = balanceSplit.firstOrNull().orEmpty()

        val prefixMatch = generalAmountRegex.find(primarySegment)
        if (prefixMatch != null) {
            val cur = normalizeCurrencyToken(prefixMatch.groupValues[1])
            val parseLocale = if (cur == "IDR") Locale.forLanguageTag("in-ID") else Locale.US
            MoneyFormatter.parseInputToMinorUnits(prefixMatch.groupValues[2], cur, parseLocale)
                ?.takeIf { it > 0L }
                ?.let { return it to cur }
        }
        val suffixMatch = suffixAmountRegex.find(primarySegment)
        if (suffixMatch != null) {
            val cur = normalizeCurrencyToken(suffixMatch.groupValues[2])
            val parseLocale = if (cur == "IDR") Locale.forLanguageTag("in-ID") else Locale.US
            MoneyFormatter.parseInputToMinorUnits(suffixMatch.groupValues[1], cur, parseLocale)
                ?.takeIf { it > 0L }
                ?.let { return it to cur }
        }
        return null
    }

    private fun extractTransactionRef(fullText: String): String? {
        val match = refRegex.find(fullText) ?: return null
        return match.groupValues[1].trim().uppercase(Locale.ROOT)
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
