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

    private val securityOtpRegex = Regex(
        """\b(?:otp|tac|verification\s+code|one[- ]time\s+password|passcode|security\s+code)\b|(?:do\s+not|never)\s+share|验证码|动态码|校验码|请勿泄露""",
        RegexOption.IGNORE_CASE
    )

    private val promoNoiseKeywords = listOf(
        "promo", "promotion", "cashback up to", "win a ", "voucher", "discount",
        "flash sale", "limited time", "exclusive deal", "earn points", "reward points",
        "优惠", "广告", "抽奖", "免费领", "立减", "折扣券", "promosi"
    )

    private val failedKeywords = listOf(
        "failed", "unsuccessful", "declined", "rejected", "cancelled", "canceled",
        "insufficient balance", "insufficient funds", "timed out",
        "could not be processed", "unable to process",
        "payment expired", "transaction expired", "otp expired", "tac expired",
        "失败", "未成功", "已取消", "余额不足", "交易被拒",
        "gagal", "tidak berjaya", "dibatalkan", "baki tidak mencukupi"
    )

    private val unclearStatusKeywords = listOf(
        "pending", "processing", "in progress", "awaiting", "verifying",
        "please approve", "approve/reject", "approve your transaction", "tap to approve",
        "tap to view securetac", "transaction authorisation", "transaction authorization",
        "secure2u", "securetac", "appauthorise", "securesign", "securepac",
        "secure plus", "amsecure",
        "处理中", "待处理", "审核中", "等待批准", "请求批准", "确认授权", "dalam proses"
    )

    private val reloadTransferKeywords = listOf(
        "top up", "top-up", "topup", "top-up successful", "reload successful", "reloaded",
        "wallet reload", "added to your wallet", "added via", "cash in", "cash-in",
        "self transfer", "transfer to own", "ewallet reload", "tng reload", "mae reload",
        "充值成功", "钱包充值", "加额", "账户充值", "tambah nilai", "tambahan nilai"
    )

    private val telcoExpenseKeywords = listOf(
        "prepaid", "mobile reload", "hotlink", "xpax", "digi", "umobile", "u mobile",
        "celcom", "maxis", "unifi", "bill payment", "话费"
    )

    private val incomeKeywords = listOf(
        "you received", "you've received", "received rm", "received myr",
        "received from", "money received", "payment received", "transfer received",
        "funds received", "amount received", "credited", "credited to",
        "duitnow received", "incoming transfer", "refund", "cashback credited",
        "已收款", "已收到", "收到付款", "收到转账", "收到转帐", "收到汇款", "收到款", "收款成功",
        "收到rm", "收到myr", "收到", "入账", "入帐", "到账", "到帐", "转入", "转入成功",
        "汇入", "进账", "退款",
        "diterima", "terima bayaran", "duit diterima", "bayaran diterima", "wang diterima",
        "pemindahan diterima", "berjaya diterima", "telah dikreditkan", "dikreditkan"
    )

    // Outgoing/payment cues that explicitly indicate spending or sending money out.
    private val explicitOutgoingKeywords = listOf(
        "you paid", "you've paid", "paid rm", "paid myr", "payment of", "purchase", "spent",
        "spend alert", "card spending alert", "charged", "debited", "deducted",
        "auto-debit", "auto debit", "paydirect", "jompay",
        "sent rm", "sent myr", "sent to", "transferred to",
        "bayar", "pembayaran berjaya", "pembayaran", "telah membayar",
        "付款成功", "成功付款", "已付款", "支付成功", "成功支付", "已支付", "支付完成", "付款完成",
        "您已支付", "您已付款", "消费成功", "消费", "扣款成功", "扣款", "扣费", "扣账",
        "成功向", "转出", "转至", "转账至", "转帐至",
        "转给", "转账给", "转帐给", "扫码付款", "扫一扫付款", "扫码支付", "付款给", "支付给"
    )

    // Settlement or transfer wording that can represent an outgoing payment unless paired with incoming cues.
    private val transferOrSuccessKeywords = listOf(
        "payment successful", "successful payment", "transaction successful",
        "payment completed", "payment confirmed", "transfer successful", "successful transfer",
        "transfer completed", "fund transfer", "instant transfer",
        "duitnow qr", "qrpay", "duitnow transfer", "duitnow instant", "duitnow", "transferred",
        "transaksi berjaya", "pemindahan berjaya", "pindahan wang", "pemindahan",
        "转账成功", "转帐成功", "已转账", "已转帐", "转账完成", "汇款成功",
        "成功转账", "成功转帐", "转账", "转帐", "汇款"
    )

    private val standalonePaidRegex = Regex("""\bpaid\b""")

    private val nonPaymentOrderKeywords = listOf(
        "准备发货", "待发货", "已发货", "派送中", "配送中", "运输中",
        "已送达", "已签收", "待收货", "待评价", "物流", "快递", "揽收",
        "订单动态", "商品价格",
        "preparing to ship", "ready to ship", "being packed", "order packed",
        "has shipped", "shipped out", "out for delivery", "in transit",
        "parcel delivered", "has been delivered", "track your order", "rate your order",
        "order update", "order status", "product price", "item price", "price drop",
        "sedang dihantar", "sedang dikemas", "dalam pengiriman", "siap dikirim"
    )

    private val explicitSettledPaymentKeywords = listOf(
        "payment successful", "successful payment", "transaction successful",
        "payment completed", "payment confirmed", "transfer successful", "successful transfer",
        "you paid", "you've paid", "debited", "charged", "deducted",
        "payment received", "money received", "duitnow received", "credited",
        "pembayaran berjaya", "telah membayar", "transaksi berjaya", "pemindahan berjaya",
        "diterima", "dikreditkan",
        "付款成功", "成功付款", "已付款", "支付成功", "已支付", "支付完成", "扣款", "扣费", "扣账",
        "转账成功", "转帐成功", "已转账", "已转帐", "转账完成", "汇款成功",
        "成功转账", "成功转帐", "duitnow转账", "duitnow 转账",
        "已收到", "已收款", "收款成功", "收到付款", "收到转账"
    )

    private const val CUR_TOKENS =
        """RM|MYR|SGD|S\$|USD|US\$|THB|฿|IDR|Rp|TWD|NT\$|JPY|CNY|RMB|KRW|GBP|£|EUR|€|KWD|BHD|AUD|HKD"""
    private const val AMT_NUM =
        """([0-9]{1,3}(?:,[0-9]{3})+(?:\.[0-9]{1,3})?|[0-9]{1,3}(?:\.[0-9]{3})+(?:,[0-9]{1,3})?|[0-9]+(?:[.,][0-9]{1,3})?)"""

    private val amountAfterVerbRegex = Regex(
        """(?:paid|payment\s+of|spent|charged|debited|received|reloaded|top\s*up|transferred|transfer\s+of|sent|bayar|sebanyak|付款|支付|消费|充值|收款|已收到|收到|入账|入帐|到账|到帐|转账成功|转帐成功|转账|转帐|转出|汇款)\s*(?:of|amount|金额)?\s*[:：]?\s*($CUR_TOKENS)\s*$AMT_NUM""",
        RegexOption.IGNORE_CASE
    )

    private val plusSignAmountRegex = Regex(
        """\+\s*(?:$CUR_TOKENS)\s*$AMT_NUM""",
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
        Regex("""(?:was\s+)?charged\s+to\s+.*?\s+(?:at|to)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:deducted|paid)\s+(?:via|using|with)\s+\S+(?:\s+\S+)?\s+(?:for|at|to)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:paid|payment(?:\s+of)?|sent|transferred)\s*[:：]?\s*(?:$CUR_TOKENS)\s*[0-9.,]+\s+(?:to|at|for)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:spent|charged|debited)\s*[:：]?\s*(?:$CUR_TOKENS)\s*[0-9.,]+\s+(?:at|to|on)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:received)\s*[:：]?\s*(?:$CUR_TOKENS)\s*[0-9.,]+\s+(?:from)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:bayar|pembayaran)\s+(?:$CUR_TOKENS)\s*[0-9.,]+\s+(?:kepada|di)\s+(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:merchant|recipient|to|at|kepada|di|商家)\s*[:\-]\s*(.+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:向|在|转至|转账至|转给|转账给|付款给|支付给)\s*([^，。,.\n]+?)\s*(?:转账|转帐|付款|支付|消费)"""),
        Regex("""(?:来自|从)\s*([^，。,.\n]+?)\s*(?:收到|的转账|的转帐|的付款|的汇款|转入)""")
    )

    fun buildCombinedMessage(
        title: String?,
        text: String?,
        bigText: String? = null
    ): String? {
        val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }
        val cleanBody = bigText?.trim()?.takeIf { it.isNotBlank() } ?: text?.trim()?.takeIf { it.isNotEmpty() }
        val combinedParts = when {
            cleanTitle == null -> listOfNotNull(cleanBody)
            cleanBody == null -> listOf(cleanTitle)
            cleanBody.startsWith(cleanTitle, ignoreCase = true) -> listOf(cleanBody)
            cleanTitle.equals(cleanBody, ignoreCase = true) -> listOf(cleanTitle)
            else -> listOf(cleanTitle, cleanBody)
        }
        if (combinedParts.isEmpty()) return null
        return NotificationBlockMatcher.normalizeMessage(combinedParts.joinToString(" "))
            .takeIf { it.isNotEmpty() }
    }

    fun computeTextHash(packageName: String, fullText: String): String =
        sha256("$packageName|${NotificationBlockMatcher.normalizeMessage(fullText)}")

    fun parse(
        packageName: String,
        title: String?,
        text: String?,
        bigText: String? = null,
        postTimeMillis: Long = LedgerTime.nowMillis(),
        appLabel: String? = null
    ): NotificationParseOutcome {
        val fullText = buildCombinedMessage(title, text, bigText)
            ?: return NotificationParseOutcome.Ignored("Empty notification")
        val lower = fullText.lowercase()

        if (failedKeywords.any { lower.contains(it) }) {
            return NotificationParseOutcome.Ignored("Failed or cancelled payment")
        }

        val hasExplicitSettledPayment = explicitSettledPaymentKeywords.any { lower.contains(it) }
        if (securityOtpRegex.containsMatchIn(fullText) && !hasExplicitSettledPayment) {
            return NotificationParseOutcome.Ignored("OTP or promo notification")
        }
        if (promoNoiseKeywords.any { lower.contains(it) } && !hasExplicitSettledPayment) {
            return NotificationParseOutcome.Ignored("OTP or promo notification")
        }

        val isOrderLogistics = nonPaymentOrderKeywords.any { lower.contains(it) }
        if (isOrderLogistics && !hasExplicitSettledPayment) {
            return NotificationParseOutcome.Ignored("Order status or logistics notification")
        }

        val extracted = extractAmountAndCurrency(fullText)
        val isUnclearStatus = unclearStatusKeywords.any { lower.contains(it) }
        val isTelcoPrepaid = telcoExpenseKeywords.any { lower.contains(it) }
        val isReloadTransfer = !isTelcoPrepaid && reloadTransferKeywords.any { lower.contains(it) }
        val isIncome = incomeKeywords.any { lower.contains(it) }
        val hasStandalonePaid = standalonePaidRegex.containsMatchIn(lower) &&
            !lower.contains("not paid") &&
            !lower.contains("to be paid")
        val hasExplicitOutgoing = explicitOutgoingKeywords.any { lower.contains(it) } || hasStandalonePaid
        val hasTransferOrSuccess = transferOrSuccessKeywords.any { lower.contains(it) }
        val isExpense = hasExplicitOutgoing || (!isIncome && hasTransferOrSuccess)
        val hasSignedIncomeAmount = extracted != null && plusSignAmountRegex.containsMatchIn(fullText)

        if (!isReloadTransfer && !isIncome && !isExpense && !isUnclearStatus && !isTelcoPrepaid) {
            return NotificationParseOutcome.Ignored("Non-transaction notification")
        }

        val parsedType = when {
            isReloadTransfer -> TransactionType.TRANSFER
            (isIncome && !hasExplicitOutgoing) || (hasSignedIncomeAmount && !hasExplicitOutgoing) -> TransactionType.INCOME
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

        val safeSummary = fullText.take(180)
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
            textHash = computeTextHash(packageName, fullText),
            summaryNote = safeSummary,
            unclearReason = unclearReason,
            walletTransferSide = walletTransferSide,
            identifiesWalletTransfer = WalletTransfers.identifiesBothWallets(walletTransferSide, fullText)
        )
    }

    fun buildRetainedCandidate(
        packageName: String,
        title: String?,
        text: String?,
        bigText: String? = null,
        postTimeMillis: Long = LedgerTime.nowMillis(),
        appLabel: String? = null
    ): NotificationParseOutcome.ParsedTransaction? {
        val fullText = buildCombinedMessage(title, text, bigText) ?: return null
        val lower = fullText.lowercase()

        val extracted = extractAmountAndCurrency(fullText)
        val amountCents = extracted?.first ?: 0L
        val detectedCurrency = extracted?.second ?: CurrencyCatalog.DEFAULT_CODE
        val isAmountUnclear = amountCents <= 0L

        val isTelcoPrepaid = telcoExpenseKeywords.any { lower.contains(it) }
        val isReloadTransfer = !isTelcoPrepaid && reloadTransferKeywords.any { lower.contains(it) }
        val isIncome = incomeKeywords.any { lower.contains(it) }
        val hasStandalonePaid = standalonePaidRegex.containsMatchIn(lower) &&
            !lower.contains("not paid") &&
            !lower.contains("to be paid")
        val hasExplicitOutgoing = explicitOutgoingKeywords.any { lower.contains(it) } || hasStandalonePaid

        val type = when {
            isReloadTransfer -> TransactionType.TRANSFER
            (isIncome && !hasExplicitOutgoing) ||
                (extracted != null && plusSignAmountRegex.containsMatchIn(fullText) && !hasExplicitOutgoing) ->
                TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }

        val paymentMethod = MalaysianPaymentApps.resolvePaymentMethod(packageName, appLabel)
        val transactionRef = extractTransactionRef(fullText)
        val matchedMerchant = extractMatchedMerchant(fullText)
        val merchant = matchedMerchant
            ?: title?.trim()?.takeIf { it.isNotBlank() }?.take(48)
            ?: "$paymentMethod 通知"
        val category = CategorySuggester.suggest("$merchant $fullText", type)

        return NotificationParseOutcome.ParsedTransaction(
            type = type,
            amountCents = amountCents,
            currency = detectedCurrency,
            isAmountUnclear = isAmountUnclear,
            isStatusUnclear = true,
            merchant = merchant,
            category = category,
            paymentMethod = paymentMethod,
            transactionRef = transactionRef,
            timestampMillis = postTimeMillis,
            textHash = computeTextHash(packageName, fullText),
            summaryNote = fullText.take(180),
            unclearReason = CanonicalReasons.RETAINED_NOTIFICATION,
            walletTransferSide = null,
            identifiesWalletTransfer = false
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

    private fun extractMatchedMerchant(fullText: String): String? {
        for (regex in merchantPatterns) {
            val match = regex.find(fullText)
            if (match != null) {
                val raw = match.groupValues[1]
                val cleaned = cleanMerchantTail(raw)
                if (cleaned.isNotBlank()) return cleaned
            }
        }
        return null
    }

    private fun extractMerchant(
        fullText: String,
        type: TransactionType,
        paymentMethod: String
    ): String {
        if (type == TransactionType.TRANSFER) {
            return "$paymentMethod 充值"
        }
        extractMatchedMerchant(fullText)?.let { return it }
        val lower = fullText.lowercase()
        val isDuitNow = lower.contains("duitnow")
        return when (type) {
            TransactionType.INCOME -> if (isDuitNow) "DuitNow 收款" else "$paymentMethod 收款"
            TransactionType.EXPENSE -> when {
                isDuitNow -> "DuitNow 转账"
                lower.contains("转账") || lower.contains("转帐") || lower.contains("transfer") -> "$paymentMethod 转账"
                else -> "$paymentMethod 消费"
            }
            TransactionType.TRANSFER -> "$paymentMethod 充值"
        }
    }

    private fun cleanMerchantTail(raw: String): String {
        val stopRegex = Regex(
            """\s+(?:has\s+been|was\s+successfully|on\s+\d|at\s+\d|via\s+|using\s+|with\s+|tap\s+to\b|if\s+you\b|if\s+unauthori|ref(?:erence)?\b|txn\b|rujukan\b|bal(?:ance)?\b|baki\b)|[.,;\n]|余额|交易号|参考号""",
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
