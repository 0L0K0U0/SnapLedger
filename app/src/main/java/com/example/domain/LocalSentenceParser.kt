package com.example.domain

import java.time.LocalDate

object LocalSentenceParser {

    private val amountRegex = Regex(
        """(?:(?:RM|MYR)\s*([0-9]+(?:\.[0-9]{1,2})?)|([0-9]+(?:\.[0-9]{1,2})?)\s*(?:块|元|令吉|蚊|RM|MYR))""",
        RegexOption.IGNORE_CASE
    )

    fun parse(input: String, today: LocalDate = MalaysiaTime.today()): List<ParsedSentenceItem> {
        val clauses = input
            .split(Regex("""[，,；;。\n]|然后|还有|以及"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val sharedDate = detectDate(input, today)
        val results = mutableListOf<ParsedSentenceItem>()

        for (clause in clauses) {
            val match = amountRegex.find(clause) ?: continue
            val numStr = match.groupValues[1].ifBlank { match.groupValues[2] }
            val cents = MoneyFormatter.parseInputToCents(numStr) ?: continue
            if (cents <= 0L) continue

            val clauseDate = detectDate(clause, sharedDate)
            val timestampMillis = clauseDate.atTime(12, 0)
                .atZone(MalaysiaTime.ZONE_ID)
                .toInstant()
                .toEpochMilli()

            val type = when {
                clause.contains("收入") || clause.contains("工资") || clause.contains("收到") || clause.contains("退款") ->
                    TransactionType.INCOME
                clause.contains("充值") && !clause.contains("话费") ->
                    TransactionType.TRANSFER
                else -> TransactionType.EXPENSE
            }

            val paymentMethod = when {
                clause.contains("tng", ignoreCase = true) || clause.contains("touch") -> "Touch 'n Go eWallet"
                clause.contains("mae", ignoreCase = true) || clause.contains("maybank", ignoreCase = true) -> "Maybank MAE"
                clause.contains("grabpay", ignoreCase = true) -> "GrabPay"
                clause.contains("卡") || clause.contains("visa", ignoreCase = true) -> "银行卡"
                else -> "现金"
            }

            val description = clause
                .replace(match.value, "")
                .replace(Regex("""今天|昨天|前天|花了|花费|用了|消费|买了|付了|用现金|现金|块|元|令吉"""), "")
                .trim()
                .ifBlank { CategorySuggester.suggest(clause, type) }

            val category = CategorySuggester.suggest("$clause $description", type)

            results.add(
                ParsedSentenceItem(
                    amountCents = cents,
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

    private fun detectDate(text: String, fallback: LocalDate): LocalDate {
        return when {
            text.contains("前天") -> MalaysiaTime.today().minusDays(2)
            text.contains("昨天") -> MalaysiaTime.today().minusDays(1)
            text.contains("今天") -> MalaysiaTime.today()
            else -> fallback
        }
    }
}
