package com.example.data

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AiProvider
import com.example.domain.AppLanguage
import com.example.domain.AutoRecordMode
import com.example.domain.CurrencyCatalog
import com.example.domain.MalaysianPaymentApps
import com.example.domain.NotificationBlockMatcher
import com.example.domain.NotificationBlockRule
import com.example.domain.RegionCatalog
import com.example.domain.TimeFormatMode
import com.example.domain.TimezoneCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "suishouji_settings",
    produceMigrations = {
        listOf(
            ModelPresetMigration,
            MonitoredPackageMigration,
            ShopeePayPackageMigration,
            BankPackageMigration2026
        )
    }
)

internal object MonitoredPackageMigration : DataMigration<Preferences> {
    private val migrated = booleanPreferencesKey("monitored_packages_2026_12")
    private val selectedPackagesKey = stringSetPreferencesKey("selected_packages")
    private val packageReplacements = mapOf(
        "my.com.maybank2u.m2umobile" to "com.maybank2u.life",
        "com.ambank.amonline" to "com.ambank.ambankonline"
    )

    internal fun migratePackageSet(packages: Set<String>): Set<String> =
        packages.mapTo(LinkedHashSet()) { pkg -> packageReplacements[pkg] ?: pkg }

    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        currentData[migrated] != true

    override suspend fun migrate(currentData: Preferences): Preferences {
        val prefs = currentData.toMutablePreferences()
        val existing = prefs[selectedPackagesKey]
        if (existing != null) {
            prefs[selectedPackagesKey] = migratePackageSet(existing)
        }
        prefs[migrated] = true
        return prefs
    }

    override suspend fun cleanUp() = Unit
}

internal object BankPackageMigration2026 : DataMigration<Preferences> {
    private val migrated = booleanPreferencesKey("monitored_packages_banks_2026_12")
    private val selectedPackagesKey = stringSetPreferencesKey("selected_packages")
    private val replacements = mapOf(
        "com.cimbmalaysia.octo" to "com.cimb.cimbocto",
        "com.rhb.rhbmobilebanking" to "com.rhbgroup.rhbmobilebanking",
        "my.com.hongleongbank.hlbconnect" to "my.com.hongleongconnect.mobileconnect"
    )

    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        currentData[migrated] != true

    override suspend fun migrate(currentData: Preferences): Preferences {
        val prefs = currentData.toMutablePreferences()
        val existing = prefs[selectedPackagesKey]
        if (existing != null) {
            prefs[selectedPackagesKey] = existing.mapTo(LinkedHashSet()) { pkg ->
                replacements[pkg] ?: pkg
            }
        }
        prefs[migrated] = true
        return prefs
    }

    override suspend fun cleanUp() = Unit
}

internal object ShopeePayPackageMigration : DataMigration<Preferences> {
    private val migrated = booleanPreferencesKey("monitored_packages_shopeepay_2026_12")
    private val selectedPackagesKey = stringSetPreferencesKey("selected_packages")
    private val previousDefaultPackages = setOf(
        "my.com.tngdigital.ewallet",
        "com.maybank2u.life",
        "com.grabtaxi.passenger"
    )

    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        currentData[migrated] != true

    override suspend fun migrate(currentData: Preferences): Preferences {
        val prefs = currentData.toMutablePreferences()
        val existing = prefs[selectedPackagesKey]
        if (existing != null) {
            val updated = existing.toMutableSet()
            updated.add("com.shopeepay.my")
            if (existing == previousDefaultPackages) {
                updated.add("com.shopee.my")
            }
            prefs[selectedPackagesKey] = updated
        }
        prefs[migrated] = true
        return prefs
    }

    override suspend fun cleanUp() = Unit
}

internal object ModelPresetMigration : DataMigration<Preferences> {
    private val migrated = booleanPreferencesKey("model_presets_2026_12")
    private val replacements = mapOf(
        AiProvider.GEMINI to mapOf("gemini-2.5-flash" to "gemini-3.5-flash-lite", "gemini-2.5-pro" to "gemini-3.8-flash"),
        AiProvider.OPENAI to listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini").associateWith { AiProvider.OPENAI.defaultModel },
        AiProvider.CLAUDE to mapOf(
            "claude-sonnet-4-20250514" to AiProvider.CLAUDE.defaultModel,
            "claude-3-7-sonnet-latest" to AiProvider.CLAUDE.defaultModel,
            "claude-3-5-haiku-latest" to "claude-haiku-5-5"
        ),
        AiProvider.DEEPSEEK to mapOf("deepseek-chat" to AiProvider.DEEPSEEK.defaultModel, "deepseek-reasoner" to AiProvider.DEEPSEEK.defaultModel)
    )

    override suspend fun shouldMigrate(currentData: Preferences) = currentData[migrated] != true

    override suspend fun migrate(currentData: Preferences): Preferences {
        val prefs = currentData.toMutablePreferences()
        for ((provider, retired) in replacements) {
            val base = prefs[stringPreferencesKey("ai_base_url_${provider.id}")]?.trim()?.trimEnd('/').orEmpty()
            val officialUrls = setOf("", provider.defaultBaseUrl, "${provider.defaultBaseUrl}/v1")
            val officialBeta = provider == AiProvider.GEMINI && base == "${provider.defaultBaseUrl}/v1beta"
            if (base !in officialUrls && !officialBeta) continue
            val key = stringPreferencesKey("ai_model_${provider.id}")
            val old = prefs[key]?.trim() ?: continue
            retired[old]?.let { prefs[key] = it }
        }
        prefs[migrated] = true
        return prefs
    }

    override suspend fun cleanUp() = Unit
}

data class ActiveAiConfig(
    val provider: AiProvider = AiProvider.GEMINI,
    val model: String = provider.defaultModel,
    val baseUrl: String = provider.defaultBaseUrl
)

interface ActiveAiConfigProvider {
    suspend fun getActiveAiConfig(): ActiveAiConfig
}

class InMemoryAiConfigProvider(
    var config: ActiveAiConfig = ActiveAiConfig()
) : ActiveAiConfigProvider {
    override suspend fun getActiveAiConfig(): ActiveAiConfig = config
}

data class AutoRecordSettings(
    val enabled: Boolean = true,
    val mode: AutoRecordMode = AutoRecordMode.DIRECT,
    val selectedPackages: Set<String> = MalaysianPaymentApps.defaultPackageSet,
    val onboardingDismissed: Boolean = false,
    val hideWidgetAmount: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val regionCode: String = RegionCatalog.SYSTEM_CODE,
    val timezoneId: String = TimezoneCatalog.SYSTEM_ID,
    val timeFormat: TimeFormatMode = TimeFormatMode.SYSTEM,
    val defaultCurrency: String = CurrencyCatalog.DEFAULT_CODE,
    val activeAiProvider: AiProvider = AiProvider.GEMINI,
    val providerModels: Map<AiProvider, String> = emptyMap(),
    val providerBaseUrls: Map<AiProvider, String> = emptyMap(),
    val hideMonthlyAmounts: Boolean = false,
    val countWalletTransfersInTotals: Boolean = false,
    val blockedNotificationRules: List<NotificationBlockRule> = emptyList()
) {
    fun modelFor(provider: AiProvider): String =
        providerModels[provider]?.trim()?.takeIf { it.isNotEmpty() } ?: provider.defaultModel

    fun baseUrlFor(provider: AiProvider): String =
        providerBaseUrls[provider]?.trim()?.takeIf { it.isNotEmpty() } ?: provider.defaultBaseUrl

    fun activeAiConfig(): ActiveAiConfig = ActiveAiConfig(
        provider = activeAiProvider,
        model = modelFor(activeAiProvider),
        baseUrl = baseUrlFor(activeAiProvider)
    )
}

class SettingsRepository(private val context: Context) : ActiveAiConfigProvider {

    private object Keys {
        val AUTO_ENABLED = booleanPreferencesKey("auto_record_enabled")
        val AUTO_MODE = stringPreferencesKey("auto_record_mode")
        val SELECTED_PACKAGES = stringSetPreferencesKey("selected_packages")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")
        val HIDE_WIDGET_AMOUNT = booleanPreferencesKey("hide_widget_amount")
        val HIDE_MONTHLY_AMOUNTS = booleanPreferencesKey("hide_monthly_amounts")
        val COUNT_WALLET_TRANSFERS = booleanPreferencesKey("count_wallet_transfers_in_totals")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val REGION_CODE = stringPreferencesKey("region_code")
        val TIMEZONE_ID = stringPreferencesKey("timezone_id")
        val TIME_FORMAT = stringPreferencesKey("time_format")
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val ACTIVE_AI_PROVIDER = stringPreferencesKey("active_ai_provider")
        val BLOCKED_NOTIFICATION_RULES = stringPreferencesKey("blocked_notification_rules")
        fun modelKey(provider: AiProvider) = stringPreferencesKey("ai_model_${provider.id}")
        fun baseUrlKey(provider: AiProvider) = stringPreferencesKey("ai_base_url_${provider.id}")
    }

    val settingsFlow: Flow<AutoRecordSettings> = context.settingsDataStore.data.map { prefs ->
        val modeName = prefs[Keys.AUTO_MODE] ?: AutoRecordMode.DIRECT.name
        val mode = AutoRecordMode.entries.firstOrNull { it.name == modeName } ?: AutoRecordMode.DIRECT
        val rawLang = prefs[Keys.APP_LANGUAGE]
        val language = if (rawLang.isNullOrBlank()) AppLanguage.SYSTEM else AppLanguage.fromCode(rawLang)
        val regionCode = RegionCatalog.normalizeCode(prefs[Keys.REGION_CODE])
        val timezoneId = TimezoneCatalog.normalizeId(prefs[Keys.TIMEZONE_ID])
        val timeFormat = TimeFormatMode.fromCode(prefs[Keys.TIME_FORMAT])
        val defaultCurrency = CurrencyCatalog.normalizeCode(prefs[Keys.DEFAULT_CURRENCY])
        val activeProvider = AiProvider.fromId(prefs[Keys.ACTIVE_AI_PROVIDER])
        val models = AiProvider.entries.mapNotNull { p ->
            prefs[Keys.modelKey(p)]?.trim()?.takeIf { it.isNotEmpty() }?.let { p to it }
        }.toMap()
        val baseUrls = AiProvider.entries.mapNotNull { p ->
            prefs[Keys.baseUrlKey(p)]?.trim()?.takeIf { it.isNotEmpty() }?.let { p to it }
        }.toMap()

        AutoRecordSettings(
            enabled = prefs[Keys.AUTO_ENABLED] ?: true,
            mode = mode,
            selectedPackages = prefs[Keys.SELECTED_PACKAGES] ?: MalaysianPaymentApps.defaultPackageSet,
            onboardingDismissed = prefs[Keys.ONBOARDING_DISMISSED] ?: false,
            hideWidgetAmount = prefs[Keys.HIDE_WIDGET_AMOUNT] ?: false,
            language = language,
            regionCode = regionCode,
            timezoneId = timezoneId,
            timeFormat = timeFormat,
            defaultCurrency = defaultCurrency,
            activeAiProvider = activeProvider,
            providerModels = models,
            providerBaseUrls = baseUrls,
            hideMonthlyAmounts = prefs[Keys.HIDE_MONTHLY_AMOUNTS] ?: false,
            countWalletTransfersInTotals = prefs[Keys.COUNT_WALLET_TRANSFERS] ?: false,
            blockedNotificationRules = decodeBlockRules(prefs[Keys.BLOCKED_NOTIFICATION_RULES])
        )
    }

    suspend fun getCurrentSettings(): AutoRecordSettings = settingsFlow.first()

    override suspend fun getActiveAiConfig(): ActiveAiConfig = getCurrentSettings().activeAiConfig()

    suspend fun setAutoRecordEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_ENABLED] = enabled }
    }

    suspend fun setAutoRecordMode(mode: AutoRecordMode) {
        context.settingsDataStore.edit { it[Keys.AUTO_MODE] = mode.name }
    }

    suspend fun setHideWidgetAmount(hide: Boolean) {
        context.settingsDataStore.edit { it[Keys.HIDE_WIDGET_AMOUNT] = hide }
    }

    suspend fun setCountWalletTransfersInTotals(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.COUNT_WALLET_TRANSFERS] = enabled }
    }

    suspend fun toggleMonthlyAmounts() {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.HIDE_MONTHLY_AMOUNTS] = !(prefs[Keys.HIDE_MONTHLY_AMOUNTS] ?: false)
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[Keys.APP_LANGUAGE] = language.code }
    }

    suspend fun setRegionCode(regionCode: String) {
        context.settingsDataStore.edit { it[Keys.REGION_CODE] = RegionCatalog.normalizeCode(regionCode) }
    }

    suspend fun setTimezoneId(timezoneId: String) {
        context.settingsDataStore.edit { it[Keys.TIMEZONE_ID] = TimezoneCatalog.normalizeId(timezoneId) }
    }

    suspend fun setTimeFormat(timeFormat: TimeFormatMode) {
        context.settingsDataStore.edit { it[Keys.TIME_FORMAT] = timeFormat.code }
    }

    suspend fun setDefaultCurrency(currencyCode: String) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_CURRENCY] = CurrencyCatalog.normalizeCode(currencyCode) }
    }

    suspend fun setActiveAiProvider(provider: AiProvider) {
        context.settingsDataStore.edit { it[Keys.ACTIVE_AI_PROVIDER] = provider.id }
    }

    suspend fun setProviderModel(provider: AiProvider, model: String) {
        val trimmed = model.trim()
        context.settingsDataStore.edit { prefs ->
            if (trimmed.isEmpty()) {
                prefs.remove(Keys.modelKey(provider))
            } else {
                prefs[Keys.modelKey(provider)] = trimmed
            }
        }
    }

    suspend fun setProviderBaseUrl(provider: AiProvider, baseUrl: String) {
        val trimmed = baseUrl.trim()
        context.settingsDataStore.edit { prefs ->
            if (trimmed.isEmpty()) {
                prefs.remove(Keys.baseUrlKey(provider))
            } else {
                prefs[Keys.baseUrlKey(provider)] = trimmed
            }
        }
    }

    suspend fun resetDefaultPackages() {
        context.settingsDataStore.edit { it[Keys.SELECTED_PACKAGES] = MalaysianPaymentApps.defaultPackageSet }
    }

    suspend fun togglePackage(packageName: String) {
        context.settingsDataStore.edit { prefs ->
            val current = (prefs[Keys.SELECTED_PACKAGES] ?: MalaysianPaymentApps.defaultPackageSet).toMutableSet()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
            prefs[Keys.SELECTED_PACKAGES] = current
        }
    }

    suspend fun addCustomPackage(packageName: String) {
        val trimmed = packageName.trim()
        if (trimmed.isEmpty()) return
        context.settingsDataStore.edit { prefs ->
            val current = (prefs[Keys.SELECTED_PACKAGES] ?: MalaysianPaymentApps.defaultPackageSet).toMutableSet()
            current.add(trimmed)
            prefs[Keys.SELECTED_PACKAGES] = current
        }
    }

    suspend fun dismissOnboarding() {
        context.settingsDataStore.edit { it[Keys.ONBOARDING_DISMISSED] = true }
    }

    suspend fun addBlockedNotificationRule(rule: NotificationBlockRule) {
        val normalizedMsg = NotificationBlockMatcher.normalizeMessage(rule.messagePattern)
        val pkg = rule.packageName?.trim()?.takeIf { it.isNotEmpty() }
        if (normalizedMsg.isEmpty() && rule.exactHash.isNullOrBlank()) return
        val normalizedRule = rule.copy(
            messagePattern = normalizedMsg,
            packageName = pkg,
            appLabel = rule.appLabel.trim()
        )
        context.settingsDataStore.edit { prefs ->
            val current = decodeBlockRules(prefs[Keys.BLOCKED_NOTIFICATION_RULES]).toMutableList()
            val duplicateExists = current.any { existing ->
                val samePkg = (existing.packageName ?: "").equals(pkg ?: "", ignoreCase = true)
                val sameText = normalizedMsg.isNotEmpty() &&
                    NotificationBlockMatcher.normalizeMessage(existing.messagePattern) == normalizedMsg
                val sameHash = !normalizedRule.exactHash.isNullOrBlank() &&
                    existing.exactHash == normalizedRule.exactHash
                samePkg && (sameText || sameHash)
            }
            if (!duplicateExists) {
                current.add(0, normalizedRule)
                prefs[Keys.BLOCKED_NOTIFICATION_RULES] = encodeBlockRules(current)
            }
        }
    }

    suspend fun updateBlockedNotificationRule(
        id: String,
        messagePattern: String,
        packageName: String?,
        appLabel: String
    ) {
        val normalizedMsg = NotificationBlockMatcher.normalizeMessage(messagePattern)
        val pkg = packageName?.trim()?.takeIf { it.isNotEmpty() }
        if (normalizedMsg.isEmpty()) return
        context.settingsDataStore.edit { prefs ->
            val current = decodeBlockRules(prefs[Keys.BLOCKED_NOTIFICATION_RULES])
            val updated = current.map { existing ->
                if (existing.id != id) {
                    existing
                } else {
                    val textChanged = NotificationBlockMatcher.normalizeMessage(existing.messagePattern) != normalizedMsg
                    val pkgChanged = !(existing.packageName ?: "").equals(pkg ?: "", ignoreCase = true)
                    existing.copy(
                        messagePattern = normalizedMsg,
                        packageName = pkg,
                        appLabel = appLabel.trim(),
                        exactHash = if (textChanged || pkgChanged) null else existing.exactHash
                    )
                }
            }
            prefs[Keys.BLOCKED_NOTIFICATION_RULES] = encodeBlockRules(updated)
        }
    }

    suspend fun removeBlockedNotificationRule(id: String) {
        context.settingsDataStore.edit { prefs ->
            val current = decodeBlockRules(prefs[Keys.BLOCKED_NOTIFICATION_RULES])
            prefs[Keys.BLOCKED_NOTIFICATION_RULES] = encodeBlockRules(current.filterNot { it.id == id })
        }
    }

    private fun decodeBlockRules(raw: String?): List<NotificationBlockRule> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val pattern = obj.optString("messagePattern")
                    if (id.isEmpty() || (pattern.isBlank() && obj.optString("exactHash").isBlank())) continue
                    val pkg = obj.optString("packageName").trim().takeIf { it.isNotEmpty() }
                    val appLabel = obj.optString("appLabel")
                    val exactHash = obj.optString("exactHash").trim().takeIf { it.isNotEmpty() }
                    val created = obj.optLong("createdAtMillis", 0L)
                    add(
                        NotificationBlockRule(
                            id = id,
                            messagePattern = pattern,
                            packageName = pkg,
                            appLabel = appLabel,
                            exactHash = exactHash,
                            createdAtMillis = created
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeBlockRules(rules: List<NotificationBlockRule>): String {
        val array = JSONArray()
        for (rule in rules) {
            array.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("messagePattern", rule.messagePattern)
                    put("packageName", rule.packageName.orEmpty())
                    put("appLabel", rule.appLabel)
                    put("exactHash", rule.exactHash.orEmpty())
                    put("createdAtMillis", rule.createdAtMillis)
                }
            )
        }
        return array.toString()
    }
}
