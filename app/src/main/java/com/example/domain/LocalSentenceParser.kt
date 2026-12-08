package com.example.domain

import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

object LocalSentenceParser {

    private const val CUR_PREFIX =
        """(?:RM|MYR|USD|US\$|SGD|S\$|THB|฿|IDR|Rp|TWD|NT\$|JPY|CNY|RMB|KRW|GBP|£|EUR|€|KWD|BHD|AUD|HKD)"""
    private const val CUR_SUFFIX =
        """(?:块|元|令吉|蚊|ringgit|rupiah|baht|บาท|RM|MYR|USD|SGD|THB|IDR|TWD|JPY|CNY|KRW|GBP|EUR|KWD|BHD|AUD|HKD)"""

    private val amountRegex = Regex(
        """(?:($CUR_PREFIX)\s*([0-9]+(?:[.,][0-9]{1,3})?)|([0-9]+(?:[.,][0-9]{1,3})?)\s*($CUR_SUFFIX))""",
        RegexOption.IGNORE_CASE
    )

    fun parse(
        input: String,
        today: LocalDate? = null,
        zoneId: ZoneId = MalaysiaTime.ZONE_ID,
        defaultCurrency: String = CurrencyCatalog.DEFAULT_CODE
    ): List<ParsedSentenceItem> {
        val effectiveToday = today ?: LedgerTime.today(zoneId)
        val normalizedDefaultCur = CurrencyCatalog.normalizeCode(defaultCurrency)

        val clauses = input
            .split(Regex("""[，,；;。\n]|然后|還有|还有|以及"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val sharedDate = detectDate(input, effectiveToday, effectiveToday)
        val results = mutableListOf<ParsedSentenceItem>()

        for (clause in clauses) {
            val match = amountRegex.find(clause) ?: continue
            val prefixCur = match.groupValues[1]
            val suffixCur = match.groupValues[4]
            val numStr = match.groupValues[2].ifBlank { match.groupValues[3] }
            val clauseCurrency = resolveClauseCurrency(prefixCur.ifBlank { suffixCur }, normalizedDefaultCur)

            val cents = MoneyFormatter.parseInputToMinorUnits(numStr, clauseCurrency, Locale.US) ?: continue
            if (cents <= 0L) continue

            val clauseDate = detectDate(clause, sharedDate, effectiveToday)
            val timestampMillis = clauseDate.atTime(12, 0)
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()

            val type = when {
                clause.contains("收入") || clause.contains("工资") || clause.contains("工資") ||
                    clause.contains("收到") || clause.contains("退款") ||
                    clause.contains("salary", ignoreCase = true) || clause.contains("refund", ignoreCase = true) ->
                    TransactionType.INCOME
                (clause.contains("充值") || clause.contains("top up", ignoreCase = true)) && !clause.contains("话费") && !clause.contains("話費") ->
                    TransactionType.TRANSFER
                else -> TransactionType.EXPENSE
            }

            val paymentMethod = when {
                clause.contains("tng", ignoreCase = true) || clause.contains("touch", ignoreCase = true) -> "Touch 'n Go eWallet"
                clause.contains("mae", ignoreCase = true) || clause.contains("maybank", ignoreCase = true) -> "Maybank MAE"
                clause.contains("grabpay", ignoreCase = true) -> "GrabPay"
                clause.contains("卡") || clause.contains("visa", ignoreCase = true) || clause.contains("card", ignoreCase = true) -> "银行卡"
                else -> "现金"
            }

            val description = clause
                .replace(match.value, "")
                .replace(Regex("""今天|昨天|前天|花了|花費|花费|用了|消費|消费|買了|买了|付了|用现金|用現金|现金|現金|块|塊|元|令吉|ringgit|baht|บาท"""), "")
                .trim()
                .ifBlank { CategorySuggester.suggest(clause, type) }

            val category = CategorySuggester.suggest("$clause $description", type)

            results.add(
                ParsedSentenceItem(
                    amountCents = cents,
                    currency = clauseCurrency,
                    merchant = description.take(36),
                    category = category,
                    type = type,
                    paymentMethod = paymentMethod,
                    timestampMillis = timestampMillis,
                    note = clause
                )
            )
        }
        return results
    }

    private fun resolveClauseCurrency(token: String, defaultCurrency: String): String {
        val clean = token.trim().uppercase(Locale.ROOT)
        return when (clean) {
            "RM", "MYR", "RINGGIT" -> "MYR"
            "USD", "US$" -> "USD"
            "SGD", "S$" -> "SGD"
            "THB", "฿", "BAHT", "บาท" -> "THB"
            "IDR", "RP", "RUPIAH" -> "IDR"
            "TWD", "NT$" -> "TWD"
            "JPY" -> "JPY"
            "CNY", "RMB" -> "CNY"
            "KRW" -> "KRW"
            "GBP", "£" -> "GBP"
            "EUR", "€" -> "EUR"
            "KWD", "BHD", "AUD", "HKD" -> clean
            else -> defaultCurrency
        }
    }

    private fun detectDate(text: String, fallback: LocalDate, anchorToday: LocalDate): LocalDate {
        return when {
            text.contains("前天") -> anchorToday.minusDays(2)
            text.contains("昨天") || text.contains("yesterday", ignoreCase = true) -> anchorToday.minusDays(1)
            text.contains("今天") || text.contains("today", ignoreCase = true) -> anchorToday
            else -> fallback
        }
    }
}
