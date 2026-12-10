package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Currency
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val nativeLabel: String
) {
    SYSTEM("system", "System"),
    ZH_CN("zh-CN", "简体中文"),
    ZH_TW("zh-TW", "繁體中文"),
    EN("en", "English"),
    MS("ms", "Bahasa Melayu"),
    ID("id", "Bahasa Indonesia"),
    TH("th", "ภาษาไทย");

    companion object {
        fun fromCode(code: String?): AppLanguage {
            val norm = code?.trim()?.lowercase().orEmpty()
            return when (norm) {
                "", "system" -> SYSTEM
                "zh", "zh-cn", "zh-hans", "zh_cn" -> ZH_CN
                "zh-tw", "zh-hk", "zh-mo", "zh-hant", "zh_tw", "zh_hk" -> ZH_TW
                "en", "en-us", "en-gb", "en-my" -> EN
                "ms", "ms-my" -> MS
                "id", "in", "id-id", "in-id" -> ID
                "th", "th-th" -> TH
                else -> entries.firstOrNull { it.code.equals(norm, ignoreCase = true) } ?: SYSTEM
            }
        }

        fun fromSystemLocale(locale: Locale = Locale.getDefault()): AppLanguage {
            val lang = locale.language.lowercase()
            val script = locale.script.lowercase()
            val country = locale.country.uppercase()
            return when {
                lang == "zh" && (script == "hant" || country in setOf("TW", "HK", "MO")) -> ZH_TW
                lang == "zh" -> ZH_CN
                lang == "ms" -> MS
                lang == "id" || lang == "in" -> ID
                lang == "th" -> TH
                else -> EN
            }
        }

        fun resolve(
            language: AppLanguage,
            systemLocale: Locale = Locale.getDefault()
        ): AppLanguage = if (language == SYSTEM) fromSystemLocale(systemLocale) else language

        fun toLocale(
            language: AppLanguage,
            systemLocale: Locale = Locale.getDefault()
        ): Locale = when (resolve(language, systemLocale)) {
            SYSTEM -> Locale.ENGLISH
            ZH_CN -> Locale.SIMPLIFIED_CHINESE
            ZH_TW -> Locale.TRADITIONAL_CHINESE
            EN -> Locale.ENGLISH
            MS -> Locale.forLanguageTag("ms-MY")
            ID -> Locale.forLanguageTag("in-ID")
            TH -> Locale.forLanguageTag("th-TH")
        }
    }
}

enum class TimeFormatMode(val code: String) {
    SYSTEM("system"),
    HOUR_12("12h"),
    HOUR_24("24h");

    companion object {
        fun fromCode(code: String?): TimeFormatMode = when (code?.trim()?.lowercase()) {
            "12h", "hour_12" -> HOUR_12
            "24h", "hour_24" -> HOUR_24
            else -> SYSTEM
        }
    }
}

data class LedgerDisplayConfig(
    val selectedLanguage: AppLanguage = AppLanguage.SYSTEM,
    val resolvedLanguage: AppLanguage = AppLanguage.ZH_CN,
    val languageLocale: Locale = Locale.SIMPLIFIED_CHINESE,
    val regionCode: String = RegionCatalog.SYSTEM_CODE,
    val regionLocale: Locale = Locale.getDefault(),
    val timezoneSetting: String = TimezoneCatalog.SYSTEM_ID,
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val timeFormatMode: TimeFormatMode = TimeFormatMode.SYSTEM,
    val use24Hour: Boolean = true,
    val defaultCurrency: String = CurrencyCatalog.DEFAULT_CODE,
    val countWalletTransfersInTotals: Boolean = false
)

data class RegionInfo(
    val code: String,
    val displayName: String
)

object RegionCatalog {
    const val SYSTEM_CODE = "system"

    private val pinnedRegionCodes = listOf(
        "MY", "SG", "CN", "TW", "HK", "ID", "TH", "US", "GB", "JP", "KR", "AU", "DE", "FR", "IN", "PH", "VN"
    )

    fun normalizeCode(code: String?): String {
        val trimmed = code?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.equals(SYSTEM_CODE, ignoreCase = true)) return SYSTEM_CODE
        val upper = trimmed.uppercase(Locale.ROOT)
        return if (upper.length == 2 && upper.all { it in 'A'..'Z' }) upper else SYSTEM_CODE
    }

    fun resolveRegionLocale(
        regionCode: String?,
        systemLocale: Locale = Locale.getDefault()
    ): Locale {
        val normalized = normalizeCode(regionCode)
        if (normalized == SYSTEM_CODE) {
            return if (systemLocale.country.isNotBlank()) {
                systemLocale
            } else {
                Locale.Builder().setLocale(systemLocale).setRegion("MY").build()
            }
        }
        val defaultLangForCountry = when (normalized) {
            "CN" -> "zh"
            "TW", "HK", "MO" -> "zh"
            "ID" -> "in"
            "TH" -> "th"
            "MY" -> "en"
            "DE" -> "de"
            "FR" -> "fr"
            "JP" -> "ja"
            "KR" -> "ko"
            else -> "en"
        }
        return Locale.Builder()
            .setLanguage(defaultLangForCountry)
            .setRegion(normalized)
            .build()
    }

    fun displayNameFor(code: String, languageLocale: Locale): String {
        val normalized = normalizeCode(code)
        if (normalized == SYSTEM_CODE) return ""
        val countryName = Locale.Builder().setRegion(normalized).build()
            .getDisplayCountry(languageLocale)
            .takeIf { it.isNotBlank() && !it.equals(normalized, ignoreCase = true) }
            ?: Locale.Builder().setRegion(normalized).build().getDisplayCountry(Locale.ENGLISH)
                .ifBlank { normalized }
        return countryName
    }

    fun availableRegions(languageLocale: Locale): List<RegionInfo> {
        val allIso = Locale.getISOCountries().toSet()
        val orderedCodes = (pinnedRegionCodes.filter { it in allIso } +
            allIso.filterNot { it in pinnedRegionCodes }.sortedBy { displayNameFor(it, languageLocale) })
        return orderedCodes.map { code ->
            RegionInfo(code = code, displayName = displayNameFor(code, languageLocale))
        }
    }
}

data class TimezoneInfo(
    val id: String,
    val displayName: String,
    val offsetLabel: String
)

object TimezoneCatalog {
    const val SYSTEM_ID = "system"

    private val pinnedTimezoneIds = listOf(
        "Asia/Kuala_Lumpur",
        "Asia/Singapore",
        "Asia/Shanghai",
        "Asia/Taipei",
        "Asia/Hong_Kong",
        "Asia/Jakarta",
        "Asia/Bangkok",
        "Asia/Tokyo",
        "Asia/Seoul",
        "UTC",
        "Europe/London",
        "America/New_York",
        "America/Los_Angeles",
        "Australia/Sydney"
    )

    fun normalizeId(timezoneId: String?): String {
        val trimmed = timezoneId?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.equals(SYSTEM_ID, ignoreCase = true)) return SYSTEM_ID
        return runCatching { ZoneId.of(trimmed).id }.getOrElse { SYSTEM_ID }
    }

    fun resolveZoneId(
        timezoneId: String?,
        systemDefault: ZoneId = ZoneId.systemDefault()
    ): ZoneId {
        val trimmed = timezoneId?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.equals(SYSTEM_ID, ignoreCase = true)) return systemDefault
        return runCatching { ZoneId.of(trimmed) }.getOrElse { systemDefault }
    }

    fun formatOffset(zoneId: ZoneId, instant: Instant = Instant.now()): String {
        val offset = zoneId.rules.getOffset(instant)
        val totalSeconds = offset.totalSeconds
        if (totalSeconds == 0) return "UTC+00:00"
        val sign = if (totalSeconds >= 0) "+" else "-"
        val absSec = kotlin.math.abs(totalSeconds)
        val hours = absSec / 3600
        val mins = (absSec % 3600) / 60
        return String.format(Locale.ROOT, "UTC%s%02d:%02d", sign, hours, mins)
    }

    fun displayNameFor(
        zoneId: ZoneId,
        languageLocale: Locale,
        instant: Instant = Instant.now()
    ): String {
        val city = zoneId.id.substringAfterLast('/').replace('_', ' ')
        val longName = runCatching {
            zoneId.getDisplayName(TextStyle.FULL, languageLocale)
        }.getOrNull().orEmpty()
        return if (longName.isNotBlank() && !longName.equals(zoneId.id, ignoreCase = true)) {
            "$city · $longName"
        } else {
            zoneId.id
        }
    }

    fun availableTimezones(
        languageLocale: Locale,
        instant: Instant = Instant.now()
    ): List<TimezoneInfo> {
        val allIds = ZoneId.getAvailableZoneIds()
            .filter { id ->
                id == "UTC" ||
                    ('/' in id && !id.startsWith("Etc/") && !id.startsWith("SystemV/"))
            }
            .toSet()
        val pinned = pinnedTimezoneIds.filter { it in allIds }
        val others = allIds.filterNot { it in pinned }.sorted()
        return (pinned + others).mapNotNull { id ->
            runCatching {
                val zone = ZoneId.of(id)
                TimezoneInfo(
                    id = id,
                    displayName = displayNameFor(zone, languageLocale, instant),
                    offsetLabel = formatOffset(zone, instant)
                )
            }.getOrNull()
        }
    }
}

data class CurrencyInfo(
    val code: String,
    val displayName: String,
    val symbol: String,
    val fractionDigits: Int
)

object CurrencyCatalog {
    const val DEFAULT_CODE = "MYR"

    private val pinnedCodes = listOf(
        "MYR", "CNY", "TWD", "USD", "SGD", "IDR", "THB", "JPY", "KRW",
        "EUR", "GBP", "HKD", "AUD", "VND", "PHP", "INR", "KWD", "BHD"
    )

    private val explicitPrefixes = mapOf(
        "MYR" to "RM",
        "USD" to "US$",
        "SGD" to "S$",
        "HKD" to "HK$",
        "TWD" to "NT$",
        "AUD" to "A$",
        "CAD" to "C$",
        "NZD" to "NZ$",
        "EUR" to "€",
        "GBP" to "£",
        "CNY" to "CN¥",
        "JPY" to "JP¥",
        "KRW" to "₩",
        "THB" to "฿",
        "IDR" to "Rp",
        "VND" to "₫",
        "PHP" to "₱",
        "INR" to "₹"
    )

    fun normalizeCode(code: String?): String {
        val upper = code?.trim()?.uppercase(Locale.ROOT).orEmpty()
        if (upper.length != 3) return DEFAULT_CODE
        return runCatching { Currency.getInstance(upper).currencyCode }.getOrElse { DEFAULT_CODE }
    }

    fun fractionDigits(code: String?): Int {
        val normalized = normalizeCode(code)
        val digits = runCatching { Currency.getInstance(normalized).defaultFractionDigits }.getOrDefault(2)
        return digits.coerceAtLeast(0)
    }

    fun displayPrefix(code: String?, regionLocale: Locale = Locale.getDefault()): String {
        val normalized = normalizeCode(code)
        explicitPrefixes[normalized]?.let { return it }
        return runCatching {
            Currency.getInstance(normalized).getSymbol(regionLocale)
                .takeIf { it.isNotBlank() } ?: normalized
        }.getOrElse { normalized }
    }

    fun infoFor(
        code: String?,
        languageLocale: Locale = Locale.ENGLISH,
        regionLocale: Locale = Locale.getDefault()
    ): CurrencyInfo {
        val normalized = normalizeCode(code)
        val currency = Currency.getInstance(normalized)
        val name = runCatching {
            currency.getDisplayName(languageLocale)
                .takeIf { it.isNotBlank() } ?: normalized
        }.getOrElse { normalized }
        return CurrencyInfo(
            code = normalized,
            displayName = name,
            symbol = displayPrefix(normalized, regionLocale),
            fractionDigits = currency.defaultFractionDigits.coerceAtLeast(0)
        )
    }

    fun availableCurrencies(
        languageLocale: Locale = Locale.ENGLISH,
        regionLocale: Locale = Locale.getDefault()
    ): List<CurrencyInfo> {
        val all = Currency.getAvailableCurrencies()
            .filter { it.defaultFractionDigits >= 0 && it.currencyCode.length == 3 }
            .associateBy { it.currencyCode }
        val pinned = pinnedCodes.mapNotNull { all[it] }
        val remaining = all.values
            .filterNot { it.currencyCode in pinnedCodes }
            .sortedBy { it.currencyCode }
        return (pinned + remaining).map { cur ->
            infoFor(cur.currencyCode, languageLocale, regionLocale)
        }
    }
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
        defaultModel = "gemini-3.8-flash",
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        requiresApiKey = true,
        supportsVisionByDefault = true,
        suggestedModels = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-neon"),
        consoleUrl = "https://aistudio.google.com/apikey",
        keyPrefixHint = null
    ),
    OPENAI(
        id = "openai",
        shortName = "GPT",
        defaultModel = "gpt-6-luna",
        defaultBaseUrl = "https://api.openai.com",
        requiresApiKey = true,
        supportsVisionByDefault = true,
        suggestedModels = listOf("gpt-6-luna", "gpt-6.1-terra"),
        consoleUrl = "https://platform.openai.com/api-keys",
        keyPrefixHint = "sk-"
    ),
    CLAUDE(
        id = "claude",
        shortName = "Claude",
        defaultModel = "claude-sonnet-5-5",
        defaultBaseUrl = "https://api.anthropic.com",
        requiresApiKey = true,
        supportsVisionByDefault = true,
        suggestedModels = listOf("claude-sonnet-5-5", "claude-haiku-5-5"),
        consoleUrl = "https://console.anthropic.com/settings/keys",
        keyPrefixHint = "sk-ant-"
    ),
    DEEPSEEK(
        id = "deepseek",
        shortName = "DeepSeek",
        defaultModel = "deepseek-flash",
        defaultBaseUrl = "https://api.deepseek.com",
        requiresApiKey = true,
        supportsVisionByDefault = true,
        suggestedModels = listOf("deepseek-flash", "deepseek-v4-pro"),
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
        suggestedModels = listOf("qwen2.5vl", "qwen3-vl:4b", "gemma3", "qwen2.5:7b"),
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

object CanonicalReasons {
    const val CONFIRM_FIRST = "reason:confirm_first"
    const val SUSPECTED_DUPLICATE = "reason:suspected_duplicate"
    const val WALLET_TRANSFER_REVIEW = "reason:wallet_transfer_review"
    const val UNCLEAR_AMOUNT = "reason:unclear_amount"
    const val UNCLEAR_STATUS = "reason:unclear_status"
    const val UNCLEAR_BOTH = "reason:unclear_both"
    const val RETAINED_NOTIFICATION = "reason:retained_notification"
    const val DUP_EXACT_REF = "dup:exact_ref"
    const val DUP_MERCHANT_TIME = "dup:merchant_time"
    const val DUP_GENERIC_TIME = "dup:generic_time"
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
        MonitoredAppInfo("com.maybank2u.life", "MAE by Maybank2u", "Maybank MAE", true),
        MonitoredAppInfo("com.grabtaxi.passenger", "Grab (GrabPay)", "GrabPay", true),
        MonitoredAppInfo("com.shopee.my", "Shopee / ShopeePay", "ShopeePay", true),
        MonitoredAppInfo("com.shopeepay.my", "ShopeePay", "ShopeePay", true),
        MonitoredAppInfo("com.cimb.cimbocto", "CIMB OCTO MY", "CIMB OCTO", false),
        MonitoredAppInfo("com.cimbclicks.android", "CIMB Clicks", "CIMB", false),
        MonitoredAppInfo("my.com.myboost", "Boost", "Boost", false),
        MonitoredAppInfo("com.pbb.mypb", "MyPB (Public Bank)", "Public Bank", false),
        MonitoredAppInfo("com.publicbank.pbengage", "PB engage MY", "Public Bank", false),
        MonitoredAppInfo("com.rhbgroup.rhbmobilebanking", "RHB Mobile Banking", "RHB", false),
        MonitoredAppInfo("my.com.hongleongconnect.mobileconnect", "HLB Connect", "Hong Leong", false),
        MonitoredAppInfo("my.com.gxbank.app", "GXBank", "GXBank", false),
        MonitoredAppInfo("com.bigpayme.app", "BigPay", "BigPay", false),
        MonitoredAppInfo("com.bankislam.bimbmobile", "BIMB Mobile (Bank Islam)", "Bank Islam", false),
        MonitoredAppInfo("com.ambank.ambankonline", "AmOnline", "AmBank", false)
    )

    val defaultPackageSet: Set<String> = presets.filter { it.isDefaultSelected }.map { it.packageName }.toSet()

    fun resolvePaymentMethod(packageName: String, fallbackLabel: String? = null): String {
        return presets.firstOrNull { it.packageName == packageName }?.paymentMethodLabel
            ?: fallbackLabel?.takeIf { it.isNotBlank() }
            ?: packageName
    }
}

data class NotificationBlockRule(
    val id: String,
    val messagePattern: String,
    val packageName: String? = null,
    val appLabel: String = "",
    val exactHash: String? = null,
    val createdAtMillis: Long = LedgerTime.nowMillis()
)

object NotificationBlockMatcher {
    private val whitespaceRegex = Regex("\\s+")

    fun normalizeMessage(raw: String): String =
        raw.replace(whitespaceRegex, " ").trim()

    fun matches(
        rule: NotificationBlockRule,
        packageName: String,
        fullText: String,
        textHash: String? = null
    ): Boolean {
        val rulePkg = rule.packageName?.trim()?.takeIf { it.isNotEmpty() }
        if (rulePkg != null && !rulePkg.equals(packageName, ignoreCase = true)) {
            return false
        }
        if (!rule.exactHash.isNullOrBlank() && !textHash.isNullOrBlank() && rule.exactHash == textHash) {
            return true
        }
        val normalizedRule = normalizeMessage(rule.messagePattern)
        val normalizedMessage = normalizeMessage(fullText)
        return normalizedRule.isNotEmpty() && normalizedMessage == normalizedRule
    }

    fun isBlocked(
        rules: List<NotificationBlockRule>,
        packageName: String,
        fullText: String,
        textHash: String? = null
    ): Boolean = rules.any { matches(it, packageName, fullText, textHash) }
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

object LedgerTime {

    private val isoDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT)
    private val isoDateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT)

    fun nowMillis(): Long = System.currentTimeMillis()

    fun today(zoneId: ZoneId = ZoneId.systemDefault()): LocalDate = LocalDate.now(zoneId)

    fun currentYearMonth(zoneId: ZoneId = ZoneId.systemDefault()): YearMonth = YearMonth.now(zoneId)

    fun toLocalDateTime(epochMillis: Long, zoneId: ZoneId): LocalDateTime =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDateTime()

    fun toLocalDate(epochMillis: Long, zoneId: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()

    fun datePatternForRegion(regionLocale: Locale): String {
        val raw = runCatching {
            DateTimeFormatterBuilder.getLocalizedDateTimePattern(
                FormatStyle.SHORT,
                null,
                IsoChronology.INSTANCE,
                regionLocale
            )
        }.getOrElse { "yyyy-MM-dd" }
        val normalizedYear = raw.replace(Regex("(?<!y)yy(?!y)"), "yyyy")
        return normalizedYear.replace("G", "").trim()
    }

    fun shortDatePatternForRegion(regionLocale: Locale): String {
        val datePat = datePatternForRegion(regionLocale)
        // Strip leading/trailing year component cleanly for compact list timestamps
        val noYear = datePat
            .replace(Regex("""[./\-\s年]*y+[./\-\s年]*"""), "/")
            .trim('/', '-', '.', ' ')
        return noYear.ifBlank { "MM/dd" }
    }

    fun timePattern(use24Hour: Boolean, regionLocale: Locale): String {
        return if (use24Hour) {
            "HH:mm"
        } else {
            val lang = regionLocale.language.lowercase()
            if (lang == "zh") "a h:mm" else "h:mm a"
        }
    }

    fun formatDate(
        epochMillis: Long,
        zoneId: ZoneId,
        regionLocale: Locale = Locale.getDefault()
    ): String {
        val dt = toLocalDate(epochMillis, zoneId)
        val pattern = datePatternForRegion(regionLocale)
        return runCatching {
            DateTimeFormatter.ofPattern(pattern, regionLocale)
                .withChronology(IsoChronology.INSTANCE)
                .format(dt)
        }.getOrElse { isoDateFormatter.format(dt) }
    }

    fun formatLocalDate(
        date: LocalDate,
        regionLocale: Locale = Locale.getDefault()
    ): String {
        val pattern = datePatternForRegion(regionLocale)
        return runCatching {
            DateTimeFormatter.ofPattern(pattern, regionLocale)
                .withChronology(IsoChronology.INSTANCE)
                .format(date)
        }.getOrElse { isoDateFormatter.format(date) }
    }

    fun formatFullDateTime(
        epochMillis: Long,
        zoneId: ZoneId,
        regionLocale: Locale = Locale.getDefault(),
        use24Hour: Boolean = true
    ): String {
        val dt = toLocalDateTime(epochMillis, zoneId)
        val pattern = "${datePatternForRegion(regionLocale)} ${timePattern(use24Hour, regionLocale)}"
        return runCatching {
            DateTimeFormatter.ofPattern(pattern, regionLocale)
                .withChronology(IsoChronology.INSTANCE)
                .format(dt)
        }.getOrElse { isoDateTimeFormatter.format(dt) }
    }

    fun formatShortDateTime(
        epochMillis: Long,
        zoneId: ZoneId,
        regionLocale: Locale = Locale.getDefault(),
        use24Hour: Boolean = true
    ): String {
        val dt = toLocalDateTime(epochMillis, zoneId)
        val pattern = "${shortDatePatternForRegion(regionLocale)} ${timePattern(use24Hour, regionLocale)}"
        return runCatching {
            DateTimeFormatter.ofPattern(pattern, regionLocale)
                .withChronology(IsoChronology.INSTANCE)
                .format(dt)
        }.getOrElse { DateTimeFormatter.ofPattern("MM/dd HH:mm", Locale.ROOT).format(dt) }
    }

    fun formatIsoDate(epochMillis: Long, zoneId: ZoneId): String =
        isoDateFormatter.format(toLocalDate(epochMillis, zoneId))

    fun formatIsoDateTime(epochMillis: Long, zoneId: ZoneId): String =
        isoDateTimeFormatter.format(toLocalDateTime(epochMillis, zoneId))

    fun formatMonth(
        yearMonth: YearMonth,
        language: AppLanguage,
        systemLocale: Locale = Locale.getDefault()
    ): String {
        val resolved = AppLanguage.resolve(language, systemLocale)
        return when (resolved) {
            AppLanguage.ZH_CN -> DateTimeFormatter.ofPattern("yyyy年M月", Locale.SIMPLIFIED_CHINESE)
                .withChronology(IsoChronology.INSTANCE).format(yearMonth)
            AppLanguage.ZH_TW -> DateTimeFormatter.ofPattern("yyyy年M月", Locale.TRADITIONAL_CHINESE)
                .withChronology(IsoChronology.INSTANCE).format(yearMonth)
            AppLanguage.TH -> DateTimeFormatter.ofPattern("MMM yyyy", Locale.forLanguageTag("th-TH"))
                .withChronology(IsoChronology.INSTANCE).format(yearMonth)
            AppLanguage.ID -> DateTimeFormatter.ofPattern("MMM yyyy", Locale.forLanguageTag("in-ID"))
                .withChronology(IsoChronology.INSTANCE).format(yearMonth)
            AppLanguage.MS -> DateTimeFormatter.ofPattern("MMM yyyy", Locale.forLanguageTag("ms-MY"))
                .withChronology(IsoChronology.INSTANCE).format(yearMonth)
            AppLanguage.EN, AppLanguage.SYSTEM -> DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
                .withChronology(IsoChronology.INSTANCE).format(yearMonth)
        }
    }

    fun monthRangeMillis(yearMonth: YearMonth, zoneId: ZoneId): Pair<Long, Long> {
        val start = yearMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
        return start to end
    }

    fun dateRangeMillis(
        startDate: LocalDate,
        endDateInclusive: LocalDate,
        zoneId: ZoneId
    ): Pair<Long, Long> {
        val start = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = endDateInclusive.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
        return start to end
    }

    fun parseDateOrNull(raw: String?, regionLocale: Locale = Locale.getDefault()): LocalDate? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim()
        val regionalPat = datePatternForRegion(regionLocale)
        val candidates = listOfNotNull(
            runCatching { DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT) }.getOrNull(),
            runCatching { DateTimeFormatter.ofPattern("yyyy/M/d", Locale.ROOT) }.getOrNull(),
            runCatching { DateTimeFormatter.ofPattern(regionalPat, regionLocale).withChronology(IsoChronology.INSTANCE) }.getOrNull(),
            runCatching { DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT) }.getOrNull(),
            runCatching { DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.ROOT) }.getOrNull(),
            runCatching { DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.ROOT) }.getOrNull()
        )
        for (fmt in candidates) {
            try {
                return LocalDate.parse(cleaned, fmt)
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun parseDateTimeOrNull(
        raw: String?,
        zoneId: ZoneId,
        regionLocale: Locale = Locale.getDefault()
    ): Long? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().replace("T", " ")
        val regDatePat = datePatternForRegion(regionLocale)
        val dateTimePatterns = listOf(
            "yyyy-MM-dd HH:mm:ss" to Locale.ROOT,
            "yyyy-MM-dd HH:mm" to Locale.ROOT,
            "yyyy/M/d HH:mm" to Locale.ROOT,
            "dd/MM/yyyy HH:mm" to Locale.ROOT,
            "dd-MM-yyyy HH:mm" to Locale.ROOT,
            "$regDatePat HH:mm" to regionLocale,
            "$regDatePat h:mm a" to regionLocale,
            "$regDatePat a h:mm" to regionLocale
        )
        for ((pat, loc) in dateTimePatterns) {
            try {
                val fmt = DateTimeFormatter.ofPattern(pat, loc).withChronology(IsoChronology.INSTANCE)
                return LocalDateTime.parse(cleaned, fmt).atZone(zoneId).toInstant().toEpochMilli()
            } catch (_: Exception) {
            }
        }
        val dateOnly = parseDateOrNull(cleaned.take(10), regionLocale) ?: parseDateOrNull(cleaned, regionLocale)
        if (dateOnly != null) {
            return dateOnly.atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()
        }
        return null
    }
}

/**
 * Backward-compatible Malaysia-pinned facade delegating to [LedgerTime].
 */
object MalaysiaTime {
    val ZONE_ID: ZoneId = ZoneId.of("Asia/Kuala_Lumpur")

    fun nowMillis(): Long = LedgerTime.nowMillis()

    fun today(): LocalDate = LedgerTime.today(ZONE_ID)

    fun currentYearMonth(): YearMonth = LedgerTime.currentYearMonth(ZONE_ID)

    fun toZonedDateTime(epochMillis: Long): LocalDateTime =
        LedgerTime.toLocalDateTime(epochMillis, ZONE_ID)

    fun toLocalDate(epochMillis: Long): LocalDate =
        LedgerTime.toLocalDate(epochMillis, ZONE_ID)

    fun formatFullDateTime(epochMillis: Long): String =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.CHINA).format(toZonedDateTime(epochMillis))

    fun formatShortDateTime(epochMillis: Long): String =
        DateTimeFormatter.ofPattern("MM月dd日 HH:mm", Locale.CHINA).format(toZonedDateTime(epochMillis))

    fun formatDate(epochMillis: Long): String =
        DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.CHINA).format(toLocalDate(epochMillis))

    fun formatMonth(yearMonth: YearMonth): String =
        LedgerTime.formatMonth(yearMonth, AppLanguage.ZH_CN)

    fun formatMonth(yearMonth: YearMonth, language: AppLanguage): String =
        LedgerTime.formatMonth(yearMonth, language)

    fun monthRangeMillis(yearMonth: YearMonth): Pair<Long, Long> =
        LedgerTime.monthRangeMillis(yearMonth, ZONE_ID)

    fun dateRangeMillis(startDate: LocalDate, endDateInclusive: LocalDate): Pair<Long, Long> =
        LedgerTime.dateRangeMillis(startDate, endDateInclusive, ZONE_ID)

    fun parseDateTimeOrNull(raw: String?): Long? =
        LedgerTime.parseDateTimeOrNull(raw, ZONE_ID, Locale.CHINA)
}

object MoneyFormatter {

    fun format(
        amountMinor: Long,
        currencyCode: String = CurrencyCatalog.DEFAULT_CODE,
        regionLocale: Locale = Locale.getDefault(),
        showPlusForPositive: Boolean = false
    ): String {
        val code = CurrencyCatalog.normalizeCode(currencyCode)
        val fractionDigits = CurrencyCatalog.fractionDigits(code)
        val prefix = CurrencyCatalog.displayPrefix(code, regionLocale)

        val pattern = if (fractionDigits == 0) {
            "#,##0"
        } else {
            "#,##0." + "0".repeat(fractionDigits)
        }
        val symbols = DecimalFormatSymbols.getInstance(regionLocale)
        val df = DecimalFormat(pattern, symbols)
        val divisor = BigDecimal.TEN.pow(fractionDigits)
        val absValue = BigDecimal(kotlin.math.abs(amountMinor))
            .divide(divisor, fractionDigits, RoundingMode.HALF_UP)
        val formattedNumber = df.format(absValue)
        return when {
            amountMinor < 0L -> "-$prefix $formattedNumber"
            showPlusForPositive && amountMinor > 0L -> "+$prefix $formattedNumber"
            else -> "$prefix $formattedNumber"
        }
    }

    fun formatRm(amountCents: Long, showPlusForPositive: Boolean = false): String =
        format(
            amountMinor = amountCents,
            currencyCode = CurrencyCatalog.DEFAULT_CODE,
            regionLocale = Locale.forLanguageTag("en-MY"),
            showPlusForPositive = showPlusForPositive
        )

    fun minorUnitsToDecimalInput(
        amountMinor: Long,
        currencyCode: String = CurrencyCatalog.DEFAULT_CODE
    ): String {
        if (amountMinor <= 0L) return ""
        val fractionDigits = CurrencyCatalog.fractionDigits(currencyCode)
        val divisor = BigDecimal.TEN.pow(fractionDigits)
        return BigDecimal(amountMinor)
            .divide(divisor, fractionDigits, RoundingMode.HALF_UP)
            .toPlainString()
    }

    fun centsToDecimalInput(amountCents: Long): String =
        minorUnitsToDecimalInput(amountCents, CurrencyCatalog.DEFAULT_CODE)

    fun parseInputToMinorUnits(
        input: String,
        currencyCode: String = CurrencyCatalog.DEFAULT_CODE,
        regionLocale: Locale = Locale.getDefault()
    ): Long? {
        var cleaned = input.trim()
        if (cleaned.isEmpty()) return null
        cleaned = cleaned
            .replace(Regex("""(?i)\b[A-Z]{3}\b"""), "")
            .replace(Regex("""(?i)\bRM\b"""), "")
            .replace(Regex("""[\p{Sc}\s]"""), "")
            .replace("'", "")
            .trim()
        if (cleaned.isEmpty()) return null

        val fractionDigits = CurrencyCatalog.fractionDigits(currencyCode)
        val symbols = DecimalFormatSymbols.getInstance(regionLocale)
        val lastDot = cleaned.lastIndexOf('.')
        val lastComma = cleaned.lastIndexOf(',')

        val canonical = when {
            lastDot >= 0 && lastComma >= 0 -> {
                if (lastComma > lastDot) {
                    cleaned.replace(".", "").replace(',', '.')
                } else {
                    cleaned.replace(",", "")
                }
            }
            lastComma >= 0 -> {
                val afterComma = cleaned.length - lastComma - 1
                val singleComma = cleaned.indexOf(',') == lastComma
                val commaIsDecimal = singleComma && (
                    symbols.decimalSeparator == ',' && !(afterComma == 3 && fractionDigits != 3 && cleaned.substring(0, lastComma).length <= 3 && cleaned.substring(0, lastComma) != "0") ||
                        (afterComma in 1..2 && symbols.decimalSeparator != ',')
                    )
                if (commaIsDecimal) cleaned.replace(',', '.') else cleaned.replace(",", "")
            }
            else -> cleaned
        }

        return try {
            val bd = BigDecimal(canonical)
            if (bd < BigDecimal.ZERO) return null
            val multiplier = BigDecimal.TEN.pow(fractionDigits)
            bd.multiply(multiplier).setScale(0, RoundingMode.HALF_UP).toLong()
        } catch (_: Exception) {
            null
        }
    }

    fun parseInputToCents(input: String): Long? =
        parseInputToMinorUnits(input, CurrencyCatalog.DEFAULT_CODE, Locale.US)

    fun samplePlaceholder(currencyCode: String, regionLocale: Locale = Locale.getDefault()): String {
        val digits = CurrencyCatalog.fractionDigits(currencyCode)
        val sampleMinor = when (digits) {
            0 -> 500L
            3 -> 1250L
            else -> 1250L
        }
        val divisor = BigDecimal.TEN.pow(digits)
        val bd = BigDecimal(sampleMinor).divide(divisor, digits, RoundingMode.HALF_UP)
        val pattern = if (digits == 0) "#,##0" else "#,##0." + "0".repeat(digits)
        return DecimalFormat(pattern, DecimalFormatSymbols.getInstance(regionLocale)).format(bd)
    }
}

data class ReceiptParseResult(
    val merchant: String = "",
    val amountCents: Long? = null,
    val currency: String = CurrencyCatalog.DEFAULT_CODE,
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
    val currency: String = CurrencyCatalog.DEFAULT_CODE,
    val merchant: String,
    val category: String,
    val type: TransactionType = TransactionType.EXPENSE,
    val paymentMethod: String = "现金",
    val timestampMillis: Long = LedgerTime.nowMillis(),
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
    val currency: String = CurrencyCatalog.DEFAULT_CODE,
    val timestampMillis: Long,
    val source: RecordSource,
    val paymentMethod: String,
    val transactionRef: String?,
    val status: TransactionStatus,
    val matchReason: String
)
