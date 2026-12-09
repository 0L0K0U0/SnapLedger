package com.example.ui.i18n

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import android.text.format.DateFormat
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.R
import com.example.data.AutoRecordSettings
import com.example.domain.AiProvider
import com.example.domain.AppLanguage
import com.example.domain.AutoRecordMode
import com.example.domain.CanonicalReasons
import com.example.domain.CurrencyCatalog
import com.example.domain.LedgerDisplayConfig
import com.example.domain.RecordSource
import com.example.domain.RegionCatalog
import com.example.domain.TimeFormatMode
import com.example.domain.TimezoneCatalog
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import java.time.DayOfWeek
import java.time.ZoneId
import java.util.Locale

object LocalizedContextHelper {
    fun createLocalizedContext(
        baseContext: Context,
        language: AppLanguage,
        systemLocale: Locale = Locale.getDefault()
    ): Context {
        val targetLocale = AppLanguage.toLocale(language, systemLocale)
        val config = Configuration(baseContext.resources.configuration)
        config.setLocales(LocaleList(targetLocale))
        return baseContext.createConfigurationContext(config)
    }
}

object DisplayConfigResolver {
    fun resolve(
        context: Context,
        settings: AutoRecordSettings,
        systemLocale: Locale = Locale.getDefault(),
        systemZoneId: ZoneId = ZoneId.systemDefault()
    ): LedgerDisplayConfig {
        val resolvedLang = AppLanguage.resolve(settings.language, systemLocale)
        val langLocale = AppLanguage.toLocale(settings.language, systemLocale)
        val regionLocale = RegionCatalog.resolveRegionLocale(settings.regionCode, systemLocale)
        val zoneId = TimezoneCatalog.resolveZoneId(settings.timezoneId, systemZoneId)
        val use24Hour = when (settings.timeFormat) {
            TimeFormatMode.HOUR_12 -> false
            TimeFormatMode.HOUR_24 -> true
            TimeFormatMode.SYSTEM -> runCatching { DateFormat.is24HourFormat(context) }.getOrDefault(true)
        }
        return LedgerDisplayConfig(
            selectedLanguage = settings.language,
            resolvedLanguage = resolvedLang,
            languageLocale = langLocale,
            regionCode = settings.regionCode,
            regionLocale = regionLocale,
            timezoneSetting = settings.timezoneId,
            zoneId = zoneId,
            timeFormatMode = settings.timeFormat,
            use24Hour = use24Hour,
            defaultCurrency = CurrencyCatalog.normalizeCode(settings.defaultCurrency),
            countWalletTransfersInTotals = settings.countWalletTransfersInTotals
        )
    }
}

class AppResourceAccessor(
    val context: Context,
    val config: LedgerDisplayConfig
) {
    val resources: Resources = context.resources

    fun str(@StringRes id: Int, vararg args: Any): String {
        return if (args.isEmpty()) {
            resources.getString(id)
        } else {
            resources.getString(id, *args)
        }
    }

    fun plurals(@PluralsRes id: Int, quantity: Int, vararg args: Any): String {
        return resources.getQuantityString(id, quantity, *args)
    }

    fun typeLabel(type: TransactionType): String = when (type) {
        TransactionType.EXPENSE -> str(R.string.type_expense)
        TransactionType.INCOME -> str(R.string.type_income)
        TransactionType.TRANSFER -> str(R.string.type_transfer)
    }

    fun statusLabel(status: TransactionStatus): String = when (status) {
        TransactionStatus.POSTED -> str(R.string.status_posted)
        TransactionStatus.PENDING -> str(R.string.status_pending)
    }

    fun sourceLabel(source: RecordSource): String = when (source) {
        RecordSource.NOTIFICATION -> str(R.string.source_notification)
        RecordSource.RECEIPT -> str(R.string.source_receipt)
        RecordSource.MANUAL -> str(R.string.source_manual)
        RecordSource.NATURAL_LANGUAGE -> str(R.string.source_natural_language)
    }

    fun autoModeLabel(mode: AutoRecordMode): String = when (mode) {
        AutoRecordMode.DIRECT -> str(R.string.auto_mode_direct)
        AutoRecordMode.CONFIRM_FIRST -> str(R.string.auto_mode_confirm_first)
    }

    fun autoModeDesc(mode: AutoRecordMode): String = when (mode) {
        AutoRecordMode.DIRECT -> str(R.string.auto_mode_direct_desc)
        AutoRecordMode.CONFIRM_FIRST -> str(R.string.auto_mode_confirm_first_desc)
    }

    fun categoryLabel(canonical: String): String = when (canonical) {
        "餐饮" -> str(R.string.cat_food)
        "交通" -> str(R.string.cat_transport)
        "购物" -> str(R.string.cat_shopping)
        "日用" -> str(R.string.cat_groceries)
        "居住" -> str(R.string.cat_housing)
        "娱乐" -> str(R.string.cat_entertainment)
        "医疗" -> str(R.string.cat_medical)
        "其他" -> str(R.string.cat_other)
        "工资" -> str(R.string.cat_salary)
        "退款" -> str(R.string.cat_refund)
        "收款" -> str(R.string.cat_received)
        "奖金" -> str(R.string.cat_bonus)
        "其他收入" -> str(R.string.cat_other_income)
        "充值转账" -> str(R.string.cat_transfer)
        else -> canonical
    }

    fun paymentMethodLabel(canonical: String): String = when (canonical) {
        "现金" -> str(R.string.pm_cash)
        "银行卡" -> str(R.string.pm_bank_card)
        "其他" -> str(R.string.pm_other)
        else -> canonical
    }

    fun weekdayNarrowLabel(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> str(R.string.weekday_mon)
        DayOfWeek.TUESDAY -> str(R.string.weekday_tue)
        DayOfWeek.WEDNESDAY -> str(R.string.weekday_wed)
        DayOfWeek.THURSDAY -> str(R.string.weekday_thu)
        DayOfWeek.FRIDAY -> str(R.string.weekday_fri)
        DayOfWeek.SATURDAY -> str(R.string.weekday_sat)
        DayOfWeek.SUNDAY -> str(R.string.weekday_sun)
    }

    fun reviewReasonLabel(rawOrCanonical: String): String {
        val trimmed = rawOrCanonical.trim()
        return when {
            trimmed == CanonicalReasons.WALLET_TRANSFER_REVIEW -> str(R.string.wallet_transfer_review)
            trimmed == CanonicalReasons.CONFIRM_FIRST || trimmed.contains("先确认") ->
                str(R.string.reason_confirm_first)
            trimmed == CanonicalReasons.SUSPECTED_DUPLICATE || trimmed.contains("疑似重复付款") ->
                str(R.string.reason_suspected_duplicate)
            trimmed == CanonicalReasons.UNCLEAR_BOTH || trimmed.contains("金额和交易状态均不明确") ->
                str(R.string.reason_unclear_both)
            trimmed == CanonicalReasons.UNCLEAR_AMOUNT || trimmed.contains("未能识别准确金额") ->
                str(R.string.reason_unclear_amount)
            trimmed == CanonicalReasons.UNCLEAR_STATUS || trimmed.contains("交易状态为处理中") ->
                str(R.string.reason_unclear_status)
            trimmed == CanonicalReasons.RETAINED_NOTIFICATION ->
                str(R.string.reason_retained_notification)
            else -> trimmed
        }
    }

    fun duplicateReasonLabel(rawOrCanonical: String): String {
        val trimmed = rawOrCanonical.trim()
        return when {
            trimmed.startsWith("${CanonicalReasons.DUP_EXACT_REF}|") -> {
                val ref = trimmed.substringAfter('|')
                str(R.string.reason_dup_exact_ref, ref)
            }
            trimmed == CanonicalReasons.DUP_EXACT_REF ->
                str(R.string.reason_dup_exact_ref, "")
            trimmed == CanonicalReasons.DUP_MERCHANT_TIME || trimmed.contains("高度匹配") ->
                str(R.string.reason_dup_merchant_time)
            trimmed == CanonicalReasons.DUP_GENERIC_TIME || trimmed.contains("相近") ->
                str(R.string.reason_dup_generic_time)
            else -> trimmed
        }
    }

    fun unclearFieldLabel(canonical: String): String = when (canonical.trim()) {
        "金额", "amount" -> str(R.string.unclear_field_amount)
        "商家", "merchant" -> str(R.string.unclear_field_merchant)
        "日期", "date" -> str(R.string.unclear_field_date)
        "交易编号", "ref", "reference" -> str(R.string.unclear_field_ref)
        else -> canonical
    }

    fun nlSamplePrompts(): List<String> = listOf(
        str(R.string.nl_sample_1),
        str(R.string.nl_sample_2),
        str(R.string.nl_sample_3),
        str(R.string.nl_sample_4)
    )

    fun apiKeyInputLabel(provider: AiProvider): String = when (provider) {
        AiProvider.OLLAMA -> str(R.string.api_key_input_label_ollama)
        else -> str(R.string.api_key_input_label_provider, provider.shortName)
    }

    fun apiKeyPlaceholder(provider: AiProvider): String = when (provider) {
        AiProvider.GEMINI -> str(R.string.api_key_placeholder_gemini)
        AiProvider.OPENAI -> str(R.string.api_key_placeholder_openai)
        AiProvider.CLAUDE -> str(R.string.api_key_placeholder_claude)
        AiProvider.DEEPSEEK -> str(R.string.api_key_placeholder_deepseek)
        AiProvider.OLLAMA -> str(R.string.api_key_placeholder_ollama)
    }

    fun apiKeyFormatWarning(provider: AiProvider): String = when (provider) {
        AiProvider.GEMINI -> str(R.string.api_key_format_warning_gemini)
        AiProvider.OPENAI -> str(R.string.api_key_format_warning_openai)
        AiProvider.CLAUDE -> str(R.string.api_key_format_warning_claude)
        AiProvider.DEEPSEEK -> str(R.string.api_key_format_warning_deepseek)
        AiProvider.OLLAMA -> ""
    }

    fun apiKeyTestNetwork(provider: AiProvider): String = when (provider) {
        AiProvider.OLLAMA -> str(R.string.api_key_test_network_ollama)
        else -> str(R.string.api_key_test_network_cloud, provider.shortName)
    }

    fun apiKeyTestServer(statusCode: Int?): String = if (statusCode != null) {
        str(R.string.api_key_test_server_code, statusCode)
    } else {
        str(R.string.api_key_test_server)
    }

    fun apiKeyTutorialHeader(provider: AiProvider): String = when (provider) {
        AiProvider.OLLAMA -> str(R.string.api_key_tutorial_header_ollama)
        else -> str(R.string.api_key_tutorial_header_cloud, provider.shortName)
    }

    fun apiKeyOpenConsoleBtn(provider: AiProvider): String = when (provider) {
        AiProvider.GEMINI -> str(R.string.api_key_open_console_gemini)
        AiProvider.OPENAI -> str(R.string.api_key_open_console_openai)
        AiProvider.CLAUDE -> str(R.string.api_key_open_console_claude)
        AiProvider.DEEPSEEK -> str(R.string.api_key_open_console_deepseek)
        AiProvider.OLLAMA -> str(R.string.api_key_open_console_ollama)
    }

    fun apiKeyTutorialSteps(provider: AiProvider): List<Pair<String, String>> = when (provider) {
        AiProvider.GEMINI -> listOf(
            str(R.string.tutorial_gemini_s1_t) to str(R.string.tutorial_gemini_s1_d),
            str(R.string.tutorial_gemini_s2_t) to str(R.string.tutorial_gemini_s2_d),
            str(R.string.tutorial_gemini_s3_t) to str(R.string.tutorial_gemini_s3_d),
            str(R.string.tutorial_gemini_s4_t) to str(R.string.tutorial_gemini_s4_d)
        )
        AiProvider.OPENAI -> listOf(
            str(R.string.tutorial_openai_s1_t) to str(R.string.tutorial_openai_s1_d),
            str(R.string.tutorial_openai_s2_t) to str(R.string.tutorial_openai_s2_d, AiProvider.OPENAI.defaultModel),
            str(R.string.tutorial_openai_s3_t) to str(R.string.tutorial_openai_s3_d),
            str(R.string.tutorial_openai_s4_t) to str(R.string.tutorial_openai_s4_d)
        )
        AiProvider.CLAUDE -> listOf(
            str(R.string.tutorial_claude_s1_t) to str(R.string.tutorial_claude_s1_d),
            str(R.string.tutorial_claude_s2_t) to str(R.string.tutorial_claude_s2_d, AiProvider.CLAUDE.defaultModel),
            str(R.string.tutorial_claude_s3_t) to str(R.string.tutorial_claude_s3_d),
            str(R.string.tutorial_claude_s4_t) to str(R.string.tutorial_claude_s4_d)
        )
        AiProvider.DEEPSEEK -> listOf(
            str(R.string.tutorial_deepseek_s1_t) to str(R.string.tutorial_deepseek_s1_d),
            str(R.string.tutorial_deepseek_s2_t) to str(R.string.tutorial_deepseek_s2_d),
            str(R.string.tutorial_deepseek_s3_t) to str(R.string.tutorial_deepseek_s3_d),
            str(R.string.tutorial_deepseek_s4_t) to str(R.string.tutorial_deepseek_s4_d)
        )
        AiProvider.OLLAMA -> listOf(
            str(R.string.tutorial_ollama_s1_t) to str(R.string.tutorial_ollama_s1_d),
            str(R.string.tutorial_ollama_s2_t) to str(R.string.tutorial_ollama_s2_d),
            str(R.string.tutorial_ollama_s3_t) to str(R.string.tutorial_ollama_s3_d),
            str(R.string.tutorial_ollama_s4_t) to str(R.string.tutorial_ollama_s4_d)
        )
    }

    fun aiErrorInvalidKeyHint(provider: AiProvider): String =
        str(R.string.ai_error_invalid_key_hint, provider.shortName)

    fun aiErrorQuotaHint(provider: AiProvider): String =
        str(R.string.ai_error_quota_hint, provider.shortName)
}

val LocalDisplayConfig = staticCompositionLocalOf { LedgerDisplayConfig() }

val LocalAppRes = staticCompositionLocalOf<AppResourceAccessor> {
    error("LocalAppRes has not been provided")
}
