package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val englishHint: String
) {
    ZH("zh", "简体中文", "Simplified Chinese"),
    EN("en", "English", "英文"),
    MS("ms", "Bahasa Melayu", "马来文")
}

enum class AiProvider(
    val id: String,
    val shortName: String,
    val defaultModel: String,
    val defaultBaseUrl: String,
    val requiresApiKey: Boolean,
    val supportsVisionByDefault: Boolean,
    val suggestedModels: List<String>,
    val consoleUrl: String,
    val keyPrefixHint: String?
) {
    GEMINI(
        id = "gemini",
        shortName = "Gemini",
        defaultModel = "gemini-2.5-flash",
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        requiresApiKey = true,
        supportsVisionByDefault = true,
        suggestedModels = listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.5-pro"),
        consoleUrl = "https://aistudio.google.com/apikey",
        keyPrefixHint = "AIza"
    ),
    OPENAI(
        id = "openai",
        shortName = "GPT",
        defaultModel = "gpt-4o-mini",
        defaultBaseUrl = "https://api.openai.com",
        requiresApiKey = true,
        supportsVisionByDefault = true,
        suggestedModels = listOf("gpt-4o-mini", "gpt-4.1-mini", "gpt-4o"),
        consoleUrl = "https://platform.openai.com/api-keys",
        keyPrefixHint = "sk-"
    ),
    CLAUDE(
        id = "claude",
        shortName = "Claude",
        defaultModel = "claude-sonnet-4-20250514",
        defaultBaseUrl = "https://api.anthropic.com",
        requiresApiKey = true,
        supportsVisionByDefault = true,
        suggestedModels = listOf("claude-sonnet-4-20250514", "claude-3-5-haiku-latest", "claude-3-7-sonnet-latest"),
        consoleUrl = "https://console.anthropic.com/settings/keys",
        keyPrefixHint = "sk-ant-"
    ),
    DEEPSEEK(
        id = "deepseek",
        shortName = "DeepSeek",
        defaultModel = "deepseek-chat",
        defaultBaseUrl = "https://api.deepseek.com",
        requiresApiKey = true,
        supportsVisionByDefault = false,
        suggestedModels = listOf("deepseek-chat", "deepseek-flash", "deepseek-reasoner"),
        consoleUrl = "https://platform.deepseek.com/api_keys",
        keyPrefixHint = "sk-"
    ),
    OLLAMA(
        id = "ollama",
        shortName = "Ollama",
        defaultModel = "qwen2.5vl",
        defaultBaseUrl = "http://10.0.2.2:11434",
        requiresApiKey = false,
        supportsVisionByDefault = true,
        suggestedModels = listOf("qwen2.5vl", "qwen2.5:7b", "llama3.2", "gemma3"),
        consoleUrl = "https://ollama.com/download",
        keyPrefixHint = null
    );

    companion object {
        fun fromId(id: String?): AiProvider = entries.firstOrNull { it.id == id } ?: GEMINI
    }
}

enum class TransactionType(val labelZh: String) {
    EXPENSE("支出"),
    INCOME("收入"),
    TRANSFER("账户转账")
}

enum class TransactionStatus(val labelZh: String) {
    POSTED("已入账"),
    PENDING("待确认")
}

enum class RecordSource(val labelZh: String) {
    NOTIFICATION("付款通知"),
    RECEIPT("拍照/截图"),
    MANUAL("手动输入"),
    NATURAL_LANGUAGE("一句话记账")
}

enum class AutoRecordMode(val labelZh: String, val descriptionZh: String) {
    DIRECT("直接入账", "信息明确的成功付款直接保存并计入统计；金额或状态不明确时放入待确认。"),
    CONFIRM_FIRST("先确认", "所有自动识别到的付款通知先放入待确认列表，由您核对后入账。")
}

data class MonitoredAppInfo(
    val packageName: String,
    val displayName: String,
    val paymentMethodLabel: String,
    val isDefaultSelected: Boolean = false
)

object MalaysianPaymentApps {
    val presets: List<MonitoredAppInfo> = listOf(
        MonitoredAppInfo("my.com.tngdigital.ewallet", "Touch 'n Go eWallet", "Touch 'n Go eWallet", true),
        MonitoredAppInfo("my.com.maybank2u.m2umobile", "MAE by Maybank2u", "Maybank MAE", true),
        MonitoredAppInfo("com.grabtaxi.passenger", "Grab (GrabPay)", "GrabPay", true),
        MonitoredAppInfo("com.cimbmalaysia.octo", "CIMB OCTO", "CIMB OCTO", false),
        MonitoredAppInfo("com.cimbclicks.android", "CIMB Clicks", "CIMB", false),
        MonitoredAppInfo("my.com.myboost", "Boost", "Boost", false),
        MonitoredAppInfo("com.shopee.my", "Shopee / ShopeePay", "ShopeePay", false),
        MonitoredAppInfo("com.publicbank.pbengage", "PB engage MY", "Public Bank", false),
        MonitoredAppInfo("com.rhb.rhbmobilebanking", "RHB Mobile Banking", "RHB", false),
        MonitoredAppInfo("my.com.hongleongbank.hlbconnect", "HLB Connect", "Hong Leong", false),
        MonitoredAppInfo("com.bigpayme.app", "BigPay", "BigPay", false),
        MonitoredAppInfo("com.bankislam.bimbmobile", "GO by Bank Islam", "Bank Islam", false),
        MonitoredAppInfo("com.ambank.amonline", "AmOnline", "AmBank", false)
    )

    val defaultPackageSet: Set<String> = presets.filter { it.isDefaultSelected }.map { it.packageName }.toSet()

    fun resolvePaymentMethod(packageName: String, fallbackLabel: String? = null): String {
        return presets.firstOrNull { it.packageName == packageName }?.paymentMethodLabel
            ?: fallbackLabel?.takeIf { it.isNotBlank() }
            ?: packageName
    }
}

object CategoryCatalog {
    val expenseCategories = listOf("餐饮", "交通", "购物", "日用", "居住", "娱乐", "医疗", "其他")
    val incomeCategories = listOf("工资", "退款", "收款", "奖金", "其他收入")
    val transferCategories = listOf("充值转账")
    val allCategories = (expenseCategories + incomeCategories + transferCategories).distinct()
}

object PaymentMethodCatalog {
    val methods = listOf(
        "Touch 'n Go eWallet",
        "Maybank MAE",
        "GrabPay",
        "CIMB OCTO",
        "银行卡",
        "现金",
        "Boost",
        "ShopeePay",
        "其他"
    )
}

object MalaysiaTime {
    val ZONE_ID: ZoneId = ZoneId.of("Asia/Kuala_Lumpur")
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.CHINA)
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.CHINA)
    private val shortDateTimeFormatter = DateTimeFormatter.ofPattern("MM月dd日 HH:mm", Locale.CHINA)
    private val monthFormatter = DateTimeFormatter.ofPattern("yyyy年M月", Locale.CHINA)

    fun nowMillis(): Long = System.currentTimeMillis()

    fun today(): LocalDate = LocalDate.now(ZONE_ID)

    fun currentYearMonth(): YearMonth = YearMonth.now(ZONE_ID)

    fun toZonedDateTime(epochMillis: Long): LocalDateTime =
        Instant.ofEpochMilli(epochMillis).atZone(ZONE_ID).toLocalDateTime()

    fun toLocalDate(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(ZONE_ID).toLocalDate()

    fun formatFullDateTime(epochMillis: Long): String =
        dateTimeFormatter.format(toZonedDateTime(epochMillis))

    fun formatShortDateTime(epochMillis: Long): String =
        shortDateTimeFormatter.format(toZonedDateTime(epochMillis))

    fun formatDate(epochMillis: Long): String =
        dateFormatter.format(toLocalDate(epochMillis))

    fun formatMonth(yearMonth: YearMonth): String = monthFormatter.format(yearMonth)

    fun formatMonth(yearMonth: YearMonth, language: AppLanguage): String = when (language) {
        AppLanguage.ZH -> monthFormatter.format(yearMonth)
        AppLanguage.EN -> DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH).format(yearMonth)
        AppLanguage.MS -> DateTimeFormatter.ofPattern("MMM yyyy", Locale.forLanguageTag("ms-MY")).format(yearMonth)
    }

    fun monthRangeMillis(yearMonth: YearMonth): Pair<Long, Long> {
        val start = yearMonth.atDay(1).atStartOfDay(ZONE_ID).toInstant().toEpochMilli()
        val end = yearMonth.plusMonths(1).atDay(1).atStartOfDay(ZONE_ID).toInstant().toEpochMilli() - 1L
        return start to end
    }

    fun dateRangeMillis(startDate: LocalDate, endDateInclusive: LocalDate): Pair<Long, Long> {
        val start = startDate.atStartOfDay(ZONE_ID).toInstant().toEpochMilli()
        val end = endDateInclusive.plusDays(1).atStartOfDay(ZONE_ID).toInstant().toEpochMilli() - 1L
        return start to end
    }

    fun parseDateTimeOrNull(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().replace("T", " ")
        val candidates = listOf(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm")
        )
        for (fmt in candidates) {
            try {
                return LocalDateTime.parse(cleaned, fmt).atZone(ZONE_ID).toInstant().toEpochMilli()
            } catch (_: Exception) {
            }
        }
        val dateOnly = listOf(
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy")
        )
        for (fmt in dateOnly) {
            try {
                val d = LocalDate.parse(cleaned.take(10), fmt)
                return d.atTime(12, 0).atZone(ZONE_ID).toInstant().toEpochMilli()
            } catch (_: Exception) {
            }
        }
        return null
    }
}

object MoneyFormatter {
    private val formatter = DecimalFormat("#,##0.00")

    fun formatRm(amountCents: Long, showPlusForPositive: Boolean = false): String {
        val absValue = BigDecimal(kotlin.math.abs(amountCents)).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)
        val formatted = formatter.format(absValue)
        return when {
            amountCents < 0 -> "-RM $formatted"
            showPlusForPositive && amountCents > 0 -> "+RM $formatted"
            else -> "RM $formatted"
        }
    }

    fun centsToDecimalInput(amountCents: Long): String {
        if (amountCents <= 0L) return ""
        return BigDecimal(amountCents).divide(BigDecimal(100), 2, RoundingMode.HALF_UP).toPlainString()
    }

    fun parseInputToCents(input: String): Long? {
        val normalized = input.trim().replace(",", "").replace("RM", "", ignoreCase = true).trim()
        if (normalized.isEmpty()) return null
        return try {
            val bd = BigDecimal(normalized)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toLong()
        } catch (_: Exception) {
            null
        }
    }
}

data class ReceiptParseResult(
    val merchant: String = "",
    val amountCents: Long? = null,
    val currency: String = "MYR",
    val timestampMillis: Long? = null,
    val paymentMethod: String = "",
    val transactionRef: String? = null,
    val suggestedCategory: String = "其他",
    val type: TransactionType = TransactionType.EXPENSE,
    val unclearFields: List<String> = emptyList(),
    val note: String = ""
)

data class ParsedSentenceItem(
    val amountCents: Long,
    val merchant: String,
    val category: String,
    val type: TransactionType = TransactionType.EXPENSE,
    val paymentMethod: String = "现金",
    val timestampMillis: Long = MalaysiaTime.nowMillis(),
    val note: String = ""
)

data class LedgerQuerySpec(
    val originalQuestion: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val keyword: String? = null,
    val category: String? = null,
    val paymentMethod: String? = null,
    val type: TransactionType? = TransactionType.EXPENSE,
    val summaryLabel: String = ""
)

data class DuplicateCandidate(
    val id: Long,
    val merchant: String,
    val amountCents: Long,
    val timestampMillis: Long,
    val source: RecordSource,
    val paymentMethod: String,
    val transactionRef: String?,
    val status: TransactionStatus,
    val matchReason: String
)
