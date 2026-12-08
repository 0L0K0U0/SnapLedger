package com.example.domain

import com.example.data.TransactionEntity
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class LedgerQueryAnswer(
    val summaryTitle: String,
    val totalCents: Long,
    val totalsByCurrency: Map<String, Long> = emptyMap(),
    val count: Int,
    val matchedTransactions: List<TransactionEntity>,
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate = LocalDate.now(),
    val dateRangeLabel: String
)

object LocalQueryParser {

    fun parse(
        question: String,
        today: LocalDate? = null,
        zoneId: ZoneId = MalaysiaTime.ZONE_ID
    ): LedgerQuerySpec {
        val anchorToday = today ?: LedgerTime.today(zoneId)
        val anchorMonth = YearMonth.from(anchorToday)
        val lower = question.lowercase()

        val (startDate, endDate) = when {
            lower.contains("今天") || lower.contains("今日") || lower.contains("today") || lower.contains("hari ini") || lower.contains("วันนี้") ->
                anchorToday to anchorToday
            lower.contains("昨天") || lower.contains("yesterday") || lower.contains("semalam") || lower.contains("เมื่อวาน") ->
                anchorToday.minusDays(1) to anchorToday.minusDays(1)
            lower.contains("最近7天") || lower.contains("近7天") || lower.contains("这周") ||
                lower.contains("7 days") || lower.contains("last 7") || lower.contains("7 hari") || lower.contains("7 วัน") ->
                anchorToday.minusDays(6) to anchorToday
            lower.contains("上个月") || lower.contains("上個月") || lower.contains("上月") || lower.contains("last month") || lower.contains("bulan lepas") -> {
                val lastMonth = anchorMonth.minusMonths(1)
                lastMonth.atDay(1) to lastMonth.atEndOfMonth()
            }
            lower.contains("今年") || lower.contains("this year") ->
                LocalDate.of(anchorToday.year, 1, 1) to anchorToday
            else -> {
                anchorMonth.atDay(1) to anchorMonth.atEndOfMonth()
            }
        }

        val type = when {
            lower.contains("收入") || lower.contains("赚") || lower.contains("进账") ||
                lower.contains("income") || lower.contains("pendapatan") || lower.contains("รายรับ") -> TransactionType.INCOME
            lower.contains("转账") || lower.contains("轉帳") || lower.contains("充值") ||
                lower.contains("transfer") -> TransactionType.TRANSFER
            else -> TransactionType.EXPENSE
        }

        val matchedCategory = matchCategoryFromQuestion(lower)

        val matchedPayment = when {
            lower.contains("tng") || lower.contains("touch") -> "Touch 'n Go"
            lower.contains("mae") || lower.contains("maybank") -> "MAE"
            lower.contains("现金") || lower.contains("現金") || lower.contains("cash") || lower.contains("tunai") -> "现金"
            lower.contains("电子钱包") || lower.contains("電子錢包") || lower.contains("e-wallet") ||
                lower.contains("ewallet") || lower.contains("dompet") || lower.contains("อีวอลเล็ต") -> "电子钱包"
            else -> null
        }

        val knownKeywords = listOf(
            "grab", "mamak", "starbucks", "zus", "tealive", "chagee", "shopee", "lazada",
            "shell", "petronas", "99 speedmart", "mr diy", "停车", "停車", "parking", "parkir",
            "จอดรถ", "咖啡", "coffee", "kopi", "奶茶", "午餐", "晚餐"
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

    private fun matchCategoryFromQuestion(lower: String): String? {
        CategoryCatalog.allCategories.firstOrNull { lower.contains(it.lowercase()) }?.let { return it }
        return when {
            lower.contains("food") || lower.contains("dining") || lower.contains("makan") || lower.contains("อาหาร") -> "餐饮"
            lower.contains("transport") || lower.contains("pengangkutan") || lower.contains("เดินทาง") -> "交通"
            lower.contains("shopping") || lower.contains("belanja") -> "购物"
            lower.contains("groceries") || lower.contains("keperluan") -> "日用"
            lower.contains("housing") || lower.contains("kediaman") -> "居住"
            lower.contains("entertainment") || lower.contains("hiburan") -> "娱乐"
            lower.contains("medical") || lower.contains("perubatan") -> "医疗"
            lower.contains("salary") || lower.contains("gaji") || lower.contains("เงินเดือน") -> "工资"
            else -> null
        }
    }

    private fun extractQuotedOrTargetKeyword(question: String): String? {
        val cleaned = question
            .replace(Regex("""这个月|這個月|本月|上个月|上個月|上月|今天|昨天|最近7天|近7天|今年|一共|總共|总共|花了多少|花多少|消費了多少|消费了多少|多少錢|多少钱|多少|搭|坐|在|去|吃|買|买|用|的|？|\?|how much|did i spend|on|this month|last month|today|yesterday""", RegexOption.IGNORE_CASE), " ")
            .trim()
        val token = cleaned.split(Regex("""\s+""")).firstOrNull { it.length >= 2 } ?: return null
        if (CategoryCatalog.allCategories.any { it.equals(token, ignoreCase = true) }) return null
        if (token.lowercase() in listOf("电子钱包", "電子錢包", "银行卡", "銀行卡", "现金", "現金", "支出", "收入", "food", "makan")) return null
        return token
    }
}

object LedgerQueryExecutor {
    fun execute(
        transactions: List<TransactionEntity>,
        spec: LedgerQuerySpec,
        zoneId: ZoneId = MalaysiaTime.ZONE_ID
    ): LedgerQueryAnswer {
        val (startMs, endMs) = LedgerTime.dateRangeMillis(spec.startDate, spec.endDate, zoneId)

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

        val totalsByCurrency = linkedMapOf<String, Long>()
        for (tx in matched) {
            val cur = CurrencyCatalog.normalizeCode(tx.currency)
            totalsByCurrency[cur] = (totalsByCurrency[cur] ?: 0L) + tx.amountCents
        }
        val totalCents = matched.sumOf { it.amountCents }
        val dateRangeLabel = "${spec.startDate} ~ ${spec.endDate}"
        val title = spec.summaryLabel.ifBlank { spec.originalQuestion }
        return LedgerQueryAnswer(
            summaryTitle = title,
            totalCents = totalCents,
            totalsByCurrency = totalsByCurrency,
            count = matched.size,
            matchedTransactions = matched,
            startDate = spec.startDate,
            endDate = spec.endDate,
            dateRangeLabel = dateRangeLabel
        )
    }
}
