package com.example.domain

import com.example.data.TransactionEntity
import java.time.LocalDate

data class LedgerQueryAnswer(
    val summaryTitle: String,
    val totalCents: Long,
    val count: Int,
    val matchedTransactions: List<TransactionEntity>,
    val dateRangeLabel: String
)

object LocalQueryParser {

    fun parse(question: String, today: LocalDate = MalaysiaTime.today()): LedgerQuerySpec {
        val lower = question.lowercase()

        val (startDate, endDate) = when {
            lower.contains("今天") || lower.contains("今日") -> today to today
            lower.contains("昨天") -> today.minusDays(1) to today.minusDays(1)
            lower.contains("最近7天") || lower.contains("近7天") || lower.contains("这周") || lower.contains("本周") ->
                today.minusDays(6) to today
            lower.contains("上个月") || lower.contains("上月") -> {
                val lastMonth = MalaysiaTime.currentYearMonth().minusMonths(1)
                lastMonth.atDay(1) to lastMonth.atEndOfMonth()
            }
            lower.contains("今年") ->
                LocalDate.of(today.year, 1, 1) to today
            else -> {
                val thisMonth = MalaysiaTime.currentYearMonth()
                thisMonth.atDay(1) to thisMonth.atEndOfMonth()
            }
        }

        val type = when {
            lower.contains("收入") || lower.contains("赚") || lower.contains("进账") -> TransactionType.INCOME
            lower.contains("转账") || lower.contains("充值") -> TransactionType.TRANSFER
            else -> TransactionType.EXPENSE
        }

        val matchedCategory = CategoryCatalog.allCategories.firstOrNull { lower.contains(it.lowercase()) }

        val matchedPayment = when {
            lower.contains("tng") || lower.contains("touch") -> "Touch 'n Go"
            lower.contains("mae") || lower.contains("maybank") -> "MAE"
            lower.contains("现金") -> "现金"
            lower.contains("电子钱包") -> "电子钱包"
            else -> null
        }

        val knownKeywords = listOf(
            "grab", "mamak", "starbucks", "zus", "tealive", "chagee", "shopee", "lazada",
            "shell", "petronas", "99 speedmart", "mr diy", "停车", "咖啡", "奶茶", "午餐", "晚餐"
        )
        val keyword = knownKeywords.firstOrNull { lower.contains(it) }
            ?: extractQuotedOrTargetKeyword(question)

        return LedgerQuerySpec(
            originalQuestion = question,
            startDate = startDate,
            endDate = endDate,
            keyword = keyword,
            category = if (keyword != null) null else matchedCategory,
            paymentMethod = matchedPayment,
            type = type,
            summaryLabel = question
        )
    }

    private fun extractQuotedOrTargetKeyword(question: String): String? {
        val cleaned = question
            .replace(Regex("""这个月|本月|上个月|上月|今天|昨天|最近7天|近7天|今年|一共|总共|花了多少|花多少|消费了多少|多少钱|多少|搭|坐|在|去|吃|买|用|的|？|\?"""), " ")
            .trim()
        val token = cleaned.split(Regex("""\s+""")).firstOrNull { it.length >= 2 } ?: return null
        if (CategoryCatalog.allCategories.any { it.equals(token, ignoreCase = true) }) return null
        if (token in listOf("电子钱包", "银行卡", "现金", "支出", "收入")) return null
        return token
    }
}

object LedgerQueryExecutor {
    fun execute(
        transactions: List<TransactionEntity>,
        spec: LedgerQuerySpec
    ): LedgerQueryAnswer {
        val (startMs, endMs) = MalaysiaTime.dateRangeMillis(spec.startDate, spec.endDate)

        val matched = transactions.filter { tx ->
            if (tx.status != TransactionStatus.POSTED) return@filter false
            if (tx.timestampMillis !in startMs..endMs) return@filter false
            if (spec.type != null && tx.type != spec.type) return@filter false

            val keywordMatch = spec.keyword.isNullOrBlank() || run {
                val kw = spec.keyword.trim().lowercase()
                tx.merchant.lowercase().contains(kw) ||
                    tx.category.lowercase().contains(kw) ||
                    tx.note.lowercase().contains(kw) ||
                    tx.paymentMethod.lowercase().contains(kw)
            }

            val categoryMatch = spec.category.isNullOrBlank() ||
                tx.category.equals(spec.category, ignoreCase = true)

            val paymentMatch = spec.paymentMethod.isNullOrBlank() || run {
                val pm = spec.paymentMethod.trim().lowercase()
                if (pm == "电子钱包") {
                    val walletNames = listOf("touch 'n go", "tng", "grabpay", "boost", "shopeepay", "mae", "bigpay")
                    walletNames.any { tx.paymentMethod.lowercase().contains(it) }
                } else {
                    tx.paymentMethod.lowercase().contains(pm)
                }
            }

            keywordMatch && categoryMatch && paymentMatch
        }

        val totalCents = matched.sumOf { it.amountCents }
        val dateRangeLabel = "${spec.startDate} 至 ${spec.endDate}"
        val title = spec.summaryLabel.ifBlank { spec.originalQuestion }
        return LedgerQueryAnswer(
            summaryTitle = title,
            totalCents = totalCents,
            count = matched.size,
            matchedTransactions = matched,
            dateRangeLabel = dateRangeLabel
        )
    }
}
