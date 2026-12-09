package com.example.ui.screens

import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AutoRecordSettings
import com.example.domain.AiProvider
import com.example.domain.AppLanguage
import com.example.domain.AutoRecordMode
import com.example.domain.CurrencyCatalog
import com.example.domain.LedgerTime
import com.example.domain.MalaysianPaymentApps
import com.example.domain.MoneyFormatter
import com.example.domain.NotificationBlockRule
import com.example.domain.RegionCatalog
import com.example.domain.TimeFormatMode
import com.example.domain.TimezoneCatalog
import com.example.notification.NotificationPermissionHelper
import com.example.ui.ApiKeyTestUiState
import com.example.ui.i18n.LocalAppRes
import com.example.ui.i18n.LocalDisplayConfig
import com.example.ui.theme.AppCorners
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MonoAmountFontFamily
import java.time.Instant
import java.time.ZoneId

enum class SettingsSubPage {
    MAIN,
    LANGUAGE,
    REGION,
    TIMEZONE,
    DEFAULT_CURRENCY,
    THEME,
    MONITORED_APPS,
    NOTIFICATION_BLOCKLIST,
    GEMINI_API_KEY
}

@Composable
fun SettingsScreen(
    settings: AutoRecordSettings,
    configuredProviders: Set<AiProvider>,
    activeAiReady: Boolean,
    apiKeyTestState: ApiKeyTestUiState,
    notificationPermissionGranted: Boolean,
    postNotificationGranted: Boolean = true,
    onRequestPostNotificationPermission: () -> Unit = {},
    subPage: SettingsSubPage,
    onSubPageChange: (SettingsSubPage) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectRegion: (String) -> Unit,
    onSelectTimezone: (String) -> Unit,
    onSelectTimeFormat: (TimeFormatMode) -> Unit,
    onSelectDefaultCurrency: (String) -> Unit,
    onLoadStoredApiKey: suspend (AiProvider) -> String,
    onSaveProviderConfig: (AiProvider, String, String, String, String) -> Unit,
    onClearProviderKey: (AiProvider, String) -> Unit,
    onTestProviderConnection: (AiProvider, String, String, String, Boolean) -> Unit,
    onListModels: suspend (AiProvider, String, String) -> List<String>,
    onResetApiKeyTestState: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSetHideWidgetAmount: (Boolean) -> Unit,
    onSetAutoRecordEnabled: (Boolean) -> Unit,
    onSetAutoRecordMode: (AutoRecordMode) -> Unit,
    onSetCountWalletTransfers: (Boolean) -> Unit,
    onTogglePackage: (String) -> Unit,
    onResetDefaultPackages: () -> Unit,
    onAddCustomPackage: (String) -> Unit,
    onAddBlockedNotificationRule: (String, String?) -> Unit = { _, _ -> },
    onUpdateBlockedNotificationRule: (String, String, String?) -> Unit = { _, _, _ -> },
    onDeleteBlockedNotificationRule: (String) -> Unit = {},
    isCheckingNotifications: Boolean = false,
    onCheckNotificationsNow: () -> Unit = {},
    isActivePage: Boolean = true,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = isActivePage && subPage != SettingsSubPage.MAIN) {
        onSubPageChange(SettingsSubPage.MAIN)
    }

    AnimatedContent(
        targetState = subPage,
        transitionSpec = {
            fadeIn(spring(stiffness = Spring.StiffnessMedium)) togetherWith
                fadeOut(spring(stiffness = Spring.StiffnessMedium))
        },
        label = "settings_subpage",
        modifier = modifier.fillMaxSize()
    ) { activePage ->
        when (activePage) {
            SettingsSubPage.MAIN -> SettingsMainContent(
                settings = settings,
                activeAiReady = activeAiReady,
                notificationPermissionGranted = notificationPermissionGranted,
                postNotificationGranted = postNotificationGranted,
                onRequestPostNotificationPermission = onRequestPostNotificationPermission,
                onOpenApiKey = { onSubPageChange(SettingsSubPage.GEMINI_API_KEY) },
                onOpenMonitoredApps = { onSubPageChange(SettingsSubPage.MONITORED_APPS) },
                onOpenBlocklist = { onSubPageChange(SettingsSubPage.NOTIFICATION_BLOCKLIST) },
                onOpenLanguage = { onSubPageChange(SettingsSubPage.LANGUAGE) },
                onOpenRegion = { onSubPageChange(SettingsSubPage.REGION) },
                onOpenTimezone = { onSubPageChange(SettingsSubPage.TIMEZONE) },
                onOpenCurrency = { onSubPageChange(SettingsSubPage.DEFAULT_CURRENCY) },
                onOpenTheme = { onSubPageChange(SettingsSubPage.THEME) },
                onSetHideWidgetAmount = onSetHideWidgetAmount,
                onSetAutoRecordEnabled = onSetAutoRecordEnabled,
                onSetAutoRecordMode = onSetAutoRecordMode,
                onSetCountWalletTransfers = onSetCountWalletTransfers,
                isCheckingNotifications = isCheckingNotifications,
                onCheckNotificationsNow = onCheckNotificationsNow
            )

            SettingsSubPage.LANGUAGE -> LanguageSubPage(
                currentLanguage = settings.language,
                onBack = { onSubPageChange(SettingsSubPage.MAIN) },
                onSelectLanguage = onSelectLanguage
            )

            SettingsSubPage.REGION -> RegionSubPage(
                currentRegionCode = settings.regionCode,
                onBack = { onSubPageChange(SettingsSubPage.MAIN) },
                onSelectRegion = onSelectRegion
            )

            SettingsSubPage.TIMEZONE -> TimezoneSubPage(
                currentTimezoneSetting = settings.timezoneId,
                currentTimeFormat = settings.timeFormat,
                onBack = { onSubPageChange(SettingsSubPage.MAIN) },
                onSelectTimezone = onSelectTimezone,
                onSelectTimeFormat = onSelectTimeFormat
            )

            SettingsSubPage.DEFAULT_CURRENCY -> DefaultCurrencySubPage(
                currentCurrencyCode = settings.defaultCurrency,
                onBack = { onSubPageChange(SettingsSubPage.MAIN) },
                onSelectCurrency = onSelectDefaultCurrency
            )

            SettingsSubPage.THEME -> ThemeSubPage(
                onBack = { onSubPageChange(SettingsSubPage.MAIN) }
            )

            SettingsSubPage.MONITORED_APPS -> MonitoredAppsSubPage(
                settings = settings,
                onBack = { onSubPageChange(SettingsSubPage.MAIN) },
                onTogglePackage = onTogglePackage,
                onResetDefaults = onResetDefaultPackages,
                onAddCustomPackage = onAddCustomPackage
            )

            SettingsSubPage.NOTIFICATION_BLOCKLIST -> NotificationBlocklistSubPage(
                settings = settings,
                onBack = { onSubPageChange(SettingsSubPage.MAIN) },
                onAddRule = onAddBlockedNotificationRule,
                onUpdateRule = onUpdateBlockedNotificationRule,
                onDeleteRule = onDeleteBlockedNotificationRule
            )

            SettingsSubPage.GEMINI_API_KEY -> GeminiApiKeySubPage(
                settings = settings,
                configuredProviders = configuredProviders,
                testState = apiKeyTestState,
                onLoadStoredApiKey = onLoadStoredApiKey,
                onSaveProviderConfig = onSaveProviderConfig,
                onClearProviderKey = onClearProviderKey,
                onTestConnection = onTestProviderConnection,
                onListModels = onListModels,
                onResetTestState = onResetApiKeyTestState,
                onShowMessage = onShowMessage,
                onBack = { onSubPageChange(SettingsSubPage.MAIN) }
            )
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 6.dp, top = 6.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeText: String,
    badgeBg: Color,
    badgeFg: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            color = iconBg,
            shape = AppCorners.ControlShape,
            border = BorderStroke(1.dp, iconTint.copy(alpha = 0.16f)),
            modifier = Modifier.size(46.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                softWrap = true,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                softWrap = true,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Surface(
                color = badgeBg,
                shape = AppCorners.BadgeShape
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeFg,
                    softWrap = true,
                    maxLines = 2,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun SubPageBackButton(
    onClick: () -> Unit,
    contentDescription: String,
    testTag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.size(48.dp)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxSize()
                .testTag(testTag)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SettingsMainContent(
    settings: AutoRecordSettings,
    activeAiReady: Boolean,
    notificationPermissionGranted: Boolean,
    postNotificationGranted: Boolean,
    onRequestPostNotificationPermission: () -> Unit,
    onOpenApiKey: () -> Unit,
    onOpenMonitoredApps: () -> Unit,
    onOpenBlocklist: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenRegion: () -> Unit,
    onOpenTimezone: () -> Unit,
    onOpenCurrency: () -> Unit,
    onOpenTheme: () -> Unit,
    onSetHideWidgetAmount: (Boolean) -> Unit,
    onSetAutoRecordEnabled: (Boolean) -> Unit,
    onSetAutoRecordMode: (AutoRecordMode) -> Unit,
    onSetCountWalletTransfers: (Boolean) -> Unit,
    isCheckingNotifications: Boolean,
    onCheckNotificationsNow: () -> Unit
) {
    val context = LocalContext.current
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    val financeColors = LocalFinanceColors.current
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

    val activeProvider = settings.activeAiProvider
    val aiStatusShort = when {
        !activeProvider.requiresApiKey -> "${activeProvider.shortName} · ${appRes.str(R.string.api_key_local_ready_badge)}"
        activeAiReady -> "${activeProvider.shortName} · ${appRes.str(R.string.api_key_configured_badge)}"
        else -> "${activeProvider.shortName} · ${appRes.str(R.string.api_key_unconfigured_badge)}"
    }
    val autoLogShort = when {
        !notificationPermissionGranted -> appRes.str(R.string.notif_disabled_pill)
        !settings.enabled -> appRes.str(R.string.auto_record_paused_pill)
        else -> appRes.autoModeLabel(settings.mode)
    }

    val languageBadge = if (settings.language == AppLanguage.SYSTEM) {
        "${appRes.str(R.string.follow_system)} (${config.resolvedLanguage.nativeLabel})"
    } else {
        settings.language.nativeLabel
    }

    val regionBadge = if (settings.regionCode == RegionCatalog.SYSTEM_CODE) {
        "${appRes.str(R.string.follow_system)} (${config.regionLocale.country.ifBlank { "MY" }})"
    } else {
        "${RegionCatalog.displayNameFor(settings.regionCode, config.languageLocale)} (${settings.regionCode})"
    }

    val timezoneShort = if (settings.timezoneId == TimezoneCatalog.SYSTEM_ID) {
        "${appRes.str(R.string.follow_system)} · ${TimezoneCatalog.formatOffset(config.zoneId)}"
    } else {
        "${config.zoneId.id.substringAfterLast('/').replace('_', ' ')} · ${TimezoneCatalog.formatOffset(config.zoneId)}"
    }

    val currencyInfo = remember(config.defaultCurrency, config.languageLocale, config.regionLocale) {
        CurrencyCatalog.infoFor(config.defaultCurrency, config.languageLocale, config.regionLocale)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("settings_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = appRes.str(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // Solid Emerald Status Hero Card
            item {
                val heroAccentTint = financeColors.heroHighlight
                Card(
                    colors = CardDefaults.cardColors(containerColor = financeColors.heroCardBg),
                    shape = AppCorners.HeroShape,
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    border = BorderStroke(1.dp, financeColors.heroHighlight.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        financeColors.heroGradientStart,
                                        financeColors.heroGradientEnd
                                    )
                                )
                            )
                            .drawBehind {
                                drawCircle(
                                    color = heroAccentTint.copy(alpha = 0.14f),
                                    radius = size.minDimension * 0.42f,
                                    center = Offset(size.width * 0.92f, size.height * 0.12f)
                                )
                                drawCircle(
                                    color = heroAccentTint.copy(alpha = 0.18f),
                                    radius = size.minDimension * 0.58f,
                                    center = Offset(size.width * 0.92f, size.height * 0.12f),
                                    style = Stroke(width = 1.5.dp.toPx())
                                )
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = appRes.str(R.string.app_brand_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = financeColors.heroContentPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = appRes.str(
                                            R.string.settings_subtitle,
                                            config.defaultCurrency,
                                            config.zoneId.id
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = financeColors.heroContentSecondary
                                    )
                                }
                                Surface(
                                    color = financeColors.heroSubCardBg,
                                    shape = AppCorners.ControlShape,
                                    border = BorderStroke(1.dp, financeColors.heroHighlight.copy(alpha = 0.32f)),
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = financeColors.heroContentPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = financeColors.heroSubCardBg,
                                    shape = AppCorners.ControlShape,
                                    border = BorderStroke(1.dp, financeColors.heroHighlight.copy(alpha = 0.30f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 60.dp)
                                        .clip(AppCorners.ControlShape)
                                        .clickable(onClick = onOpenApiKey)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = appRes.str(R.string.settings_hero_ai_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = financeColors.heroContentSecondary
                                        )
                                        Text(
                                            text = aiStatusShort,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = financeColors.heroContentPrimary,
                                            softWrap = true,
                                            maxLines = 2
                                        )
                                    }
                                }

                                Surface(
                                    color = financeColors.heroSubCardBg,
                                    shape = AppCorners.ControlShape,
                                    border = BorderStroke(1.dp, financeColors.heroHighlight.copy(alpha = 0.30f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 60.dp)
                                        .clip(AppCorners.ControlShape)
                                        .clickable {
                                            if (!notificationPermissionGranted) {
                                                NotificationPermissionHelper.openNotificationListenerSettings(context)
                                            } else {
                                                onSetAutoRecordEnabled(!settings.enabled)
                                            }
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = appRes.str(R.string.settings_hero_auto_log_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = financeColors.heroContentSecondary
                                        )
                                        Text(
                                            text = autoLogShort,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = financeColors.heroContentPrimary,
                                            softWrap = true,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 1: AI & Monitored Apps
            item {
                SettingsSectionHeader(title = appRes.str(R.string.settings_section_preferences))
            }

            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsNavRow(
                            icon = Icons.Filled.Key,
                            iconBg = if (activeAiReady) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                financeColors.pendingContainer
                            },
                            iconTint = if (activeAiReady) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                financeColors.onPendingContainer
                            },
                            title = appRes.str(R.string.api_key_setting_title),
                            subtitle = appRes.str(R.string.api_key_setting_desc),
                            badgeText = aiStatusShort,
                            badgeBg = if (activeAiReady) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                financeColors.pendingContainer
                            },
                            badgeFg = if (activeAiReady) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                financeColors.onPendingContainer
                            },
                            onClick = onOpenApiKey,
                            testTag = "open_api_key_subpage_card"
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        SettingsNavRow(
                            icon = Icons.Filled.Apps,
                            iconBg = MaterialTheme.colorScheme.secondaryContainer,
                            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                            title = appRes.str(R.string.monitored_apps_card_title),
                            subtitle = appRes.str(R.string.monitored_apps_card_subtitle),
                            badgeText = appRes.plurals(
                                R.plurals.monitored_apps_summary,
                                settings.selectedPackages.size,
                                settings.selectedPackages.size
                            ),
                            badgeBg = MaterialTheme.colorScheme.secondaryContainer,
                            badgeFg = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = onOpenMonitoredApps,
                            testTag = "open_monitored_apps_subpage_card"
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        SettingsNavRow(
                            icon = Icons.Filled.NotificationsOff,
                            iconBg = financeColors.pendingContainer,
                            iconTint = financeColors.onPendingContainer,
                            title = appRes.str(R.string.blocklist_setting_title),
                            subtitle = appRes.str(R.string.blocklist_setting_desc),
                            badgeText = appRes.plurals(
                                R.plurals.blocklist_count_summary,
                                settings.blockedNotificationRules.size,
                                settings.blockedNotificationRules.size
                            ),
                            badgeBg = financeColors.pendingContainer,
                            badgeFg = financeColors.onPendingContainer,
                            onClick = onOpenBlocklist,
                            testTag = "open_blocklist_subpage_card"
                        )
                    }
                }
            }

            // Section 2: Language, Region, Timezone & Currency (Independent settings)
            item {
                SettingsSectionHeader(title = appRes.str(R.string.settings_section_locale_currency))
            }

            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsNavRow(
                            icon = Icons.Filled.Language,
                            iconBg = MaterialTheme.colorScheme.primaryContainer,
                            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                            title = appRes.str(R.string.language_setting_title),
                            subtitle = appRes.str(R.string.language_setting_desc),
                            badgeText = languageBadge,
                            badgeBg = MaterialTheme.colorScheme.primaryContainer,
                            badgeFg = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = onOpenLanguage,
                            testTag = "open_language_subpage_card"
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        SettingsNavRow(
                            icon = Icons.Filled.Public,
                            iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                            title = appRes.str(R.string.region_setting_title),
                            subtitle = appRes.str(R.string.region_setting_desc),
                            badgeText = regionBadge,
                            badgeBg = MaterialTheme.colorScheme.tertiaryContainer,
                            badgeFg = MaterialTheme.colorScheme.onTertiaryContainer,
                            onClick = onOpenRegion,
                            testTag = "open_region_subpage_card"
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        SettingsNavRow(
                            icon = Icons.Filled.Schedule,
                            iconBg = MaterialTheme.colorScheme.secondaryContainer,
                            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                            title = appRes.str(R.string.timezone_setting_title),
                            subtitle = appRes.str(R.string.timezone_setting_desc),
                            badgeText = timezoneShort,
                            badgeBg = MaterialTheme.colorScheme.secondaryContainer,
                            badgeFg = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = onOpenTimezone,
                            testTag = "open_timezone_subpage_card"
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        SettingsNavRow(
                            icon = Icons.Filled.AttachMoney,
                            iconBg = financeColors.incomeContainer,
                            iconTint = financeColors.onIncomeContainer,
                            title = appRes.str(R.string.currency_setting_title),
                            subtitle = appRes.str(R.string.currency_setting_desc),
                            badgeText = "${currencyInfo.code} · ${currencyInfo.symbol}",
                            badgeBg = financeColors.incomeContainer,
                            badgeFg = financeColors.onIncomeContainer,
                            onClick = onOpenCurrency,
                            testTag = "open_currency_subpage_card"
                        )
                    }
                }
            }

            // Section 3: Theme & Widgets
            item {
                SettingsSectionHeader(title = appRes.str(R.string.settings_section_appearance))
            }

            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsNavRow(
                            icon = Icons.Filled.Palette,
                            iconBg = MaterialTheme.colorScheme.primaryContainer,
                            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                            title = appRes.str(R.string.theme_setting_title),
                            subtitle = appRes.str(R.string.theme_setting_desc),
                            badgeText = appRes.str(R.string.theme_default_name),
                            badgeBg = MaterialTheme.colorScheme.primaryContainer,
                            badgeFg = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = onOpenTheme,
                            testTag = "open_theme_subpage_card"
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 15.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = AppCorners.ControlShape,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.VisibilityOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = appRes.str(R.string.hide_widget_amount_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = appRes.str(
                                        R.string.hide_widget_amount_desc,
                                        CurrencyCatalog.displayPrefix(config.defaultCurrency, config.regionLocale)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.hideWidgetAmount,
                                onCheckedChange = onSetHideWidgetAmount,
                                modifier = Modifier.testTag("hide_widget_amount_switch")
                            )
                        }
                    }
                }
            }

            // Section 4: Auto-Log Engine
            item {
                SettingsSectionHeader(title = appRes.str(R.string.settings_section_auto_log))
            }

            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = if (notificationPermissionGranted) {
                                financeColors.incomeContainer
                            } else {
                                financeColors.pendingContainer
                            },
                            shape = AppCorners.ControlShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (notificationPermissionGranted) {
                                        Icons.Filled.CheckCircle
                                    } else {
                                        Icons.Filled.Warning
                                    },
                                    contentDescription = null,
                                    tint = if (notificationPermissionGranted) {
                                        financeColors.income
                                    } else {
                                        financeColors.pending
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = appRes.str(
                                            if (notificationPermissionGranted) {
                                                R.string.notif_granted_title
                                            } else {
                                                R.string.notif_missing_title
                                            }
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (notificationPermissionGranted) {
                                            financeColors.onIncomeContainer
                                        } else {
                                            financeColors.onPendingContainer
                                        }
                                    )
                                    Text(
                                        text = appRes.str(
                                            if (notificationPermissionGranted) {
                                                R.string.notif_granted_desc
                                            } else {
                                                R.string.notif_missing_desc
                                            }
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (notificationPermissionGranted) {
                                            financeColors.onIncomeContainer.copy(alpha = 0.85f)
                                        } else {
                                            financeColors.onPendingContainer.copy(alpha = 0.85f)
                                        }
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { NotificationPermissionHelper.openNotificationListenerSettings(context) },
                            shape = AppCorners.ControlShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("open_notification_access_button")
                        ) {
                            Icon(
                                imageVector = if (notificationPermissionGranted) {
                                    Icons.Filled.NotificationsActive
                                } else {
                                    Icons.Filled.NotificationsOff
                                },
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                appRes.str(
                                    if (notificationPermissionGranted) {
                                        R.string.manage_notif_access
                                    } else {
                                        R.string.grant_notif_access
                                    }
                                )
                            )
                        }

                        FilledTonalButton(
                            onClick = onCheckNotificationsNow,
                            enabled = !isCheckingNotifications,
                            shape = AppCorners.ControlShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_check_notifications_button")
                        ) {
                            if (isCheckingNotifications) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = appRes.str(R.string.check_notif_now_btn),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                appRes.str(
                                    if (isCheckingNotifications) {
                                        R.string.check_notif_checking
                                    } else {
                                        R.string.check_notif_now_btn
                                    }
                                )
                            )
                        }

                        HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Text(appRes.str(R.string.enable_auto_record_title), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = appRes.str(R.string.enable_auto_record_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.enabled,
                                onCheckedChange = onSetAutoRecordEnabled,
                                modifier = Modifier.testTag("auto_record_switch")
                            )
                        }

                        HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outlineVariant)

                        Text(appRes.str(R.string.auto_mode_title), style = MaterialTheme.typography.titleSmall)

                        AutoRecordMode.entries.forEach { mode ->
                            val selected = settings.mode == mode
                            Surface(
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = if (selected) {
                                    BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                },
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                                    .clip(AppCorners.ControlShape)
                                    .clickable { onSetAutoRecordMode(mode) }
                                    .testTag("mode_${mode.name}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { onSetAutoRecordMode(mode) }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text(
                                            text = appRes.autoModeLabel(mode),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        Text(
                                            text = appRes.autoModeDesc(mode),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outlineVariant)

                        Surface(
                            color = if (settings.countWalletTransfersInTotals) {
                                financeColors.transferContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = if (settings.countWalletTransfersInTotals) 1.25.dp else 1.dp,
                                color = if (settings.countWalletTransfersInTotals) {
                                    financeColors.transfer
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            shape = AppCorners.ControlShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(AppCorners.ControlShape)
                                    .toggleable(
                                        value = settings.countWalletTransfersInTotals,
                                        role = Role.Switch,
                                        onValueChange = onSetCountWalletTransfers
                                    )
                                    .testTag("count_wallet_transfers_switch")
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = if (settings.countWalletTransfersInTotals) {
                                        MaterialTheme.colorScheme.surface
                                    } else {
                                        financeColors.transferContainer
                                    },
                                    shape = AppCorners.ControlShape,
                                    border = BorderStroke(
                                        1.dp,
                                        financeColors.transfer.copy(alpha = 0.24f)
                                    ),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.SwapHoriz,
                                            contentDescription = null,
                                            tint = if (settings.countWalletTransfersInTotals) {
                                                financeColors.transfer
                                            } else {
                                                financeColors.onTransferContainer
                                            },
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = appRes.str(R.string.wallet_transfer_count_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (settings.countWalletTransfersInTotals) {
                                            financeColors.onTransferContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        text = appRes.str(R.string.wallet_transfer_count_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (settings.countWalletTransfersInTotals) {
                                            financeColors.onTransferContainer.copy(alpha = 0.85f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                Switch(
                                    checked = settings.countWalletTransfersInTotals,
                                    onCheckedChange = null
                                )
                            }
                        }

                        HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outlineVariant)

                        Surface(
                            color = if (postNotificationGranted) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = AppCorners.ControlShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (postNotificationGranted) {
                                            Icons.Filled.NotificationsActive
                                        } else {
                                            Icons.Filled.NotificationsOff
                                        },
                                        contentDescription = null,
                                        tint = if (postNotificationGranted) financeColors.income else financeColors.pending,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = appRes.str(R.string.post_notif_title),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                Text(
                                    text = appRes.str(
                                        if (postNotificationGranted) {
                                            R.string.post_notif_granted_desc
                                        } else {
                                            R.string.post_notif_missing_desc
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = onRequestPostNotificationPermission,
                                    shape = AppCorners.ControlShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("post_notification_permission_button")
                                ) {
                                    Text(
                                        appRes.str(
                                            if (postNotificationGranted) {
                                                R.string.post_notif_manage_btn
                                            } else {
                                                R.string.post_notif_grant_btn
                                            }
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 5: Privacy & Widget Guide
            item {
                SettingsSectionHeader(title = appRes.str(R.string.settings_section_privacy))
            }

            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(appRes.str(R.string.privacy_title), style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = appRes.str(R.string.privacy_bullets),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.PhoneAndroid,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(appRes.str(R.string.widget_guide_title), style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = appRes.str(R.string.widget_guide_bullets),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSubPage(
    onBack: () -> Unit
) {
    val appRes = LocalAppRes.current
    val financeColors = LocalFinanceColors.current
    val swatches = listOf(
        financeColors.heroCardBg,
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        financeColors.income,
        financeColors.expense,
        MaterialTheme.colorScheme.surfaceContainerLowest
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("theme_subpage"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubPageBackButton(
                        onClick = onBack,
                        contentDescription = appRes.str(R.string.back),
                        testTag = "theme_subpage_back"
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = appRes.str(R.string.theme_setting_title),
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = appRes.str(R.string.theme_subpage_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("theme_option_default")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                shape = AppCorners.ControlShape,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                ),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Palette,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = appRes.str(R.string.theme_default_name),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                        shape = AppCorners.BadgeShape
                                    ) {
                                        Text(
                                            text = appRes.str(R.string.theme_active_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = appRes.str(R.string.theme_default_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = appRes.str(R.string.theme_active_badge),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            swatches.forEach { swatchColor ->
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = appRes.str(R.string.theme_more_coming_soon),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageSubPage(
    currentLanguage: AppLanguage,
    onBack: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("language_subpage"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubPageBackButton(
                        onClick = onBack,
                        contentDescription = appRes.str(R.string.back),
                        testTag = "language_subpage_back"
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(appRes.str(R.string.language_subpage_title), style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = appRes.str(R.string.language_subpage_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(AppLanguage.entries) { lang ->
                val selected = currentLanguage == lang
                val title = if (lang == AppLanguage.SYSTEM) {
                    appRes.str(R.string.follow_system)
                } else {
                    lang.nativeLabel
                }
                val subtitle = when (lang) {
                    AppLanguage.SYSTEM -> "${appRes.str(R.string.follow_system_desc_lang)} (${config.resolvedLanguage.nativeLabel})"
                    AppLanguage.ZH_CN -> "随手记 · 简体中文界面"
                    AppLanguage.ZH_TW -> "隨手記 · 繁體中文介面"
                    AppLanguage.EN -> "SnapLedger · English UI"
                    AppLanguage.MS -> "SnapLedger · Antaramuka Bahasa Melayu"
                    AppLanguage.ID -> "SnapLedger · Antarmuka Bahasa Indonesia"
                    AppLanguage.TH -> "SnapLedger · อินเทอร์เฟซภาษาไทย"
                }

                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        }
                    ),
                    border = if (selected) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .clip(AppCorners.CardShape)
                        .clickable { onSelectLanguage(lang) }
                        .testTag("lang_option_${lang.code}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectLanguage(lang) }
                        )
                        Surface(
                            color = if (selected) {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = AppCorners.BadgeShape
                        ) {
                            Text(
                                text = lang.code.uppercase(),
                                fontFamily = MonoAmountFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (selected) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegionSubPage(
    currentRegionCode: String,
    onBack: () -> Unit,
    onSelectRegion: (String) -> Unit
) {
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val allRegions = remember(config.languageLocale) {
        RegionCatalog.availableRegions(config.languageLocale)
    }
    val filteredRegions = remember(allRegions, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            allRegions
        } else {
            allRegions.filter {
                it.code.lowercase().contains(q) || it.displayName.lowercase().contains(q)
            }
        }
    }
    val today = remember(config.zoneId) { LedgerTime.today(config.zoneId) }
    val normalizedCurrent = RegionCatalog.normalizeCode(currentRegionCode)
    val systemLocalePreview = remember { RegionCatalog.resolveRegionLocale(RegionCatalog.SYSTEM_CODE) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("region_subpage"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubPageBackButton(
                        onClick = onBack,
                        contentDescription = appRes.str(R.string.back),
                        testTag = "region_subpage_back"
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(appRes.str(R.string.region_subpage_title), style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = appRes.str(R.string.region_subpage_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(appRes.str(R.string.region_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = appRes.str(R.string.search_desc)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = appRes.str(R.string.clear_search_desc))
                            }
                        }
                    },
                    singleLine = true,
                    shape = AppCorners.ControlShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("region_search_input")
                )
            }

            if (searchQuery.isBlank()) {
                val systemSelected = normalizedCurrent == RegionCatalog.SYSTEM_CODE
                val sysDateSample = LedgerTime.formatLocalDate(today, systemLocalePreview)
                val sysNumSample = MoneyFormatter.samplePlaceholder(config.defaultCurrency, systemLocalePreview)
                item(key = "region_system") {
                    Card(
                        shape = AppCorners.CardShape,
                        colors = CardDefaults.cardColors(
                            containerColor = if (systemSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            }
                        ),
                        border = if (systemSelected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 64.dp)
                            .clip(AppCorners.CardShape)
                            .clickable { onSelectRegion(RegionCatalog.SYSTEM_CODE) }
                            .testTag("region_option_system")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(
                                selected = systemSelected,
                                onClick = { onSelectRegion(RegionCatalog.SYSTEM_CODE) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appRes.str(R.string.follow_system),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (systemSelected) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = appRes.str(
                                        R.string.follow_system_desc_region,
                                        systemLocalePreview.country.ifBlank { "MY" }
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = appRes.str(R.string.region_preview_sample, sysDateSample, sysNumSample),
                                    fontFamily = MonoAmountFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            items(filteredRegions, key = { it.code }) { region ->
                val selected = normalizedCurrent == region.code
                val itemLocale = remember(region.code) { RegionCatalog.resolveRegionLocale(region.code) }
                val datePreview = remember(region.code, today) { LedgerTime.formatLocalDate(today, itemLocale) }
                val numPreview = remember(region.code, config.defaultCurrency) {
                    MoneyFormatter.samplePlaceholder(config.defaultCurrency, itemLocale)
                }

                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        }
                    ),
                    border = if (selected) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 60.dp)
                        .clip(AppCorners.CardShape)
                        .clickable { onSelectRegion(region.code) }
                        .testTag("region_option_${region.code}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectRegion(region.code) }
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = AppCorners.BadgeShape
                        ) {
                            Text(
                                text = region.code,
                                fontFamily = MonoAmountFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = region.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                            Text(
                                text = appRes.str(R.string.region_preview_sample, datePreview, numPreview),
                                fontFamily = MonoAmountFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimezoneSubPage(
    currentTimezoneSetting: String,
    currentTimeFormat: TimeFormatMode,
    onBack: () -> Unit,
    onSelectTimezone: (String) -> Unit,
    onSelectTimeFormat: (TimeFormatMode) -> Unit
) {
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val nowMs = remember { Instant.now().toEpochMilli() }
    val allZones = remember(config.languageLocale) {
        TimezoneCatalog.availableTimezones(config.languageLocale)
    }
    val filteredZones = remember(allZones, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            allZones
        } else {
            allZones.filter {
                it.id.lowercase().contains(q) ||
                    it.displayName.lowercase().contains(q) ||
                    it.offsetLabel.lowercase().contains(q)
            }
        }
    }
    val normalizedCurrent = TimezoneCatalog.normalizeId(currentTimezoneSetting)
    val systemZone = remember { ZoneId.systemDefault() }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("timezone_subpage"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubPageBackButton(
                        onClick = onBack,
                        contentDescription = appRes.str(R.string.back),
                        testTag = "timezone_subpage_back"
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(appRes.str(R.string.timezone_subpage_title), style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = appRes.str(R.string.timezone_subpage_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 12h / 24h / Follow System Time Format Selector Card
            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(appRes.str(R.string.time_format_title), style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TimeFormatMode.entries.forEach { mode ->
                                val label = when (mode) {
                                    TimeFormatMode.SYSTEM -> appRes.str(R.string.time_format_system)
                                    TimeFormatMode.HOUR_12 -> appRes.str(R.string.time_format_12h)
                                    TimeFormatMode.HOUR_24 -> appRes.str(R.string.time_format_24h)
                                }
                                FilterChip(
                                    selected = currentTimeFormat == mode,
                                    onClick = { onSelectTimeFormat(mode) },
                                    shape = AppCorners.ControlShape,
                                    label = { Text(label) },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 44.dp)
                                        .testTag("time_format_${mode.code}")
                                )
                            }
                        }
                        Text(
                            text = appRes.str(
                                R.string.timezone_current_time_preview,
                                LedgerTime.formatFullDateTime(
                                    nowMs,
                                    config.zoneId,
                                    config.regionLocale,
                                    config.use24Hour
                                )
                            ),
                            fontFamily = MonoAmountFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(appRes.str(R.string.timezone_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = appRes.str(R.string.search_desc)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = appRes.str(R.string.clear_search_desc))
                            }
                        }
                    },
                    singleLine = true,
                    shape = AppCorners.ControlShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timezone_search_input")
                )
            }

            if (searchQuery.isBlank()) {
                val systemSelected = normalizedCurrent == TimezoneCatalog.SYSTEM_ID
                item(key = "timezone_system") {
                    Card(
                        shape = AppCorners.CardShape,
                        colors = CardDefaults.cardColors(
                            containerColor = if (systemSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            }
                        ),
                        border = if (systemSelected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 64.dp)
                            .clip(AppCorners.CardShape)
                            .clickable { onSelectTimezone(TimezoneCatalog.SYSTEM_ID) }
                            .testTag("timezone_option_system")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(
                                selected = systemSelected,
                                onClick = { onSelectTimezone(TimezoneCatalog.SYSTEM_ID) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appRes.str(R.string.follow_system),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (systemSelected) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = appRes.str(
                                        R.string.follow_system_desc_timezone,
                                        systemZone.id,
                                        TimezoneCatalog.formatOffset(systemZone)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            items(filteredZones, key = { it.id }) { tz ->
                val selected = normalizedCurrent == tz.id
                val preview = remember(tz.id, config.regionLocale, config.use24Hour) {
                    LedgerTime.formatFullDateTime(
                        nowMs,
                        ZoneId.of(tz.id),
                        config.regionLocale,
                        config.use24Hour
                    )
                }

                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        }
                    ),
                    border = if (selected) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .clip(AppCorners.CardShape)
                        .clickable { onSelectTimezone(tz.id) }
                        .testTag("timezone_option_${tz.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectTimezone(tz.id) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tz.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                            Text(
                                text = "${tz.id} · ${tz.offsetLabel}",
                                fontFamily = MonoAmountFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = appRes.str(R.string.timezone_current_time_preview, preview),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DefaultCurrencySubPage(
    currentCurrencyCode: String,
    onBack: () -> Unit,
    onSelectCurrency: (String) -> Unit
) {
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val allCurrencies = remember(config.languageLocale, config.regionLocale) {
        CurrencyCatalog.availableCurrencies(config.languageLocale, config.regionLocale)
    }
    val filteredCurrencies = remember(allCurrencies, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            allCurrencies
        } else {
            allCurrencies.filter {
                it.code.lowercase().contains(q) ||
                    it.displayName.lowercase().contains(q) ||
                    it.symbol.lowercase().contains(q)
            }
        }
    }
    val normalizedCurrent = CurrencyCatalog.normalizeCode(currentCurrencyCode)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("currency_subpage"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubPageBackButton(
                        onClick = onBack,
                        contentDescription = appRes.str(R.string.back),
                        testTag = "currency_subpage_back"
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(appRes.str(R.string.currency_subpage_title), style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = appRes.str(R.string.currency_subpage_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(appRes.str(R.string.currency_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = appRes.str(R.string.search_desc)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = appRes.str(R.string.clear_search_desc))
                            }
                        }
                    },
                    singleLine = true,
                    shape = AppCorners.ControlShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("currency_search_input")
                )
            }

            items(filteredCurrencies, key = { it.code }) { currency ->
                val selected = normalizedCurrent == currency.code
                val decimalsLabel = appRes.plurals(
                    R.plurals.currency_decimal_digits,
                    currency.fractionDigits,
                    currency.fractionDigits
                )
                val sampleFormatted = remember(currency.code, config.regionLocale) {
                    MoneyFormatter.format(
                        amountMinor = when (currency.fractionDigits) {
                            0 -> 500L
                            else -> 1250L
                        },
                        currencyCode = currency.code,
                        regionLocale = config.regionLocale
                    )
                }

                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        }
                    ),
                    border = if (selected) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .clip(AppCorners.CardShape)
                        .clickable { onSelectCurrency(currency.code) }
                        .testTag("currency_option_${currency.code}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectCurrency(currency.code) }
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = AppCorners.BadgeShape
                        ) {
                            Text(
                                text = currency.code,
                                fontFamily = MonoAmountFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currency.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                            Text(
                                text = "${currency.symbol} · $decimalsLabel · $sampleFormatted",
                                fontFamily = MonoAmountFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonitoredAppsSubPage(
    settings: AutoRecordSettings,
    onBack: () -> Unit,
    onTogglePackage: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onAddCustomPackage: (String) -> Unit
) {
    val context = LocalContext.current
    val appRes = LocalAppRes.current
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var customPkgInput by rememberSaveable { mutableStateOf("") }

    val installedPackages = remember(context) {
        val pm = context.packageManager
        MalaysianPaymentApps.presets.associate { app ->
            val installed = try {
                pm.getPackageInfo(app.packageName, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
            app.packageName to installed
        }
    }

    val filteredPresets = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            MalaysianPaymentApps.presets
        } else {
            MalaysianPaymentApps.presets.filter {
                it.displayName.lowercase().contains(q) ||
                    it.packageName.lowercase().contains(q) ||
                    it.paymentMethodLabel.lowercase().contains(q)
            }
        }
    }

    val customPackages = remember(settings.selectedPackages, searchQuery) {
        val presetSet = MalaysianPaymentApps.presets.map { it.packageName }.toSet()
        val q = searchQuery.trim().lowercase()
        settings.selectedPackages
            .filter { it !in presetSet }
            .filter { q.isEmpty() || it.lowercase().contains(q) }
            .sorted()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("monitored_apps_subpage"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        SubPageBackButton(
                            onClick = onBack,
                            contentDescription = appRes.str(R.string.back),
                            testTag = "apps_subpage_back"
                        )
                        Column {
                            Text(appRes.str(R.string.monitored_apps_subpage_title), style = MaterialTheme.typography.headlineSmall)
                            Text(
                                appRes.plurals(
                                    R.plurals.monitored_apps_summary,
                                    settings.selectedPackages.size,
                                    settings.selectedPackages.size
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    TextButton(
                        onClick = onResetDefaults,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("reset_default_apps_btn")
                    ) {
                        Text(appRes.str(R.string.reset_defaults_btn))
                    }
                }
            }

            item {
                Text(
                    text = appRes.str(R.string.monitored_apps_subpage_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(appRes.str(R.string.monitored_apps_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = appRes.str(R.string.search_desc)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = appRes.str(R.string.clear_search_desc))
                            }
                        }
                    },
                    singleLine = true,
                    shape = AppCorners.ControlShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("monitored_apps_search")
                )
            }

            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        filteredPresets.forEachIndexed { idx, app ->
                            val checked = app.packageName in settings.selectedPackages
                            val installed = installedPackages[app.packageName] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .clip(AppCorners.ControlShape)
                                    .clickable { onTogglePackage(app.packageName) }
                                    .padding(vertical = 6.dp, horizontal = 4.dp)
                                    .testTag("app_option_${app.packageName}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { onTogglePackage(app.packageName) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(app.displayName, style = MaterialTheme.typography.bodyMedium)
                                        if (installed) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = AppCorners.BadgeShape
                                            ) {
                                                Text(
                                                    appRes.str(R.string.installed_on_device_badge),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        app.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (idx < filteredPresets.lastIndex) {
                                HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }

                        if (customPackages.isNotEmpty()) {
                            HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(appRes.str(R.string.custom_packages_header), style = MaterialTheme.typography.labelMedium)
                            customPackages.forEach { pkg ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(AppCorners.ControlShape)
                                        .clickable { onTogglePackage(pkg) }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = true,
                                        onCheckedChange = { onTogglePackage(pkg) }
                                    )
                                    Text(pkg, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customPkgInput,
                            onValueChange = { customPkgInput = it },
                            placeholder = { Text(appRes.str(R.string.custom_package_placeholder)) },
                            singleLine = true,
                            shape = AppCorners.ControlShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_package_input")
                        )
                        OutlinedButton(
                            onClick = {
                                if (customPkgInput.isNotBlank()) {
                                    onAddCustomPackage(customPkgInput)
                                    customPkgInput = ""
                                }
                            },
                            shape = AppCorners.ControlShape,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("add_custom_package_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = appRes.str(R.string.add_package_desc))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationBlocklistSubPage(
    settings: AutoRecordSettings,
    onBack: () -> Unit,
    onAddRule: (String, String?) -> Unit,
    onUpdateRule: (String, String, String?) -> Unit,
    onDeleteRule: (String) -> Unit
) {
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    val financeColors = LocalFinanceColors.current
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

    var showEditorDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<NotificationBlockRule?>(null) }

    val availablePackages = remember(settings.selectedPackages) {
        val presetList = MalaysianPaymentApps.presets
        val presetPkgs = presetList.map { it.packageName }.toSet()
        val extra = settings.selectedPackages.filter { it !in presetPkgs }.sorted()
            .map { pkg -> pkg to pkg }
        presetList.map { it.packageName to it.paymentMethodLabel } + extra
    }

    if (showEditorDialog) {
        var messageInput by remember(editingRule?.id, showEditorDialog) {
            mutableStateOf(editingRule?.messagePattern.orEmpty())
        }
        var selectedPkg by remember(editingRule?.id, showEditorDialog) {
            mutableStateOf(editingRule?.packageName)
        }
        var inputError by remember(editingRule?.id, showEditorDialog) {
            mutableStateOf(false)
        }

        AlertDialog(
            onDismissRequest = {
                showEditorDialog = false
                editingRule = null
            },
            shape = AppCorners.HeroShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    appRes.str(
                        if (editingRule == null) {
                            R.string.blocklist_add_dialog_title
                        } else {
                            R.string.blocklist_edit_dialog_title
                        }
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = {
                            messageInput = it
                            inputError = false
                        },
                        label = { Text(appRes.str(R.string.blocklist_message_label)) },
                        placeholder = { Text(appRes.str(R.string.blocklist_message_placeholder)) },
                        isError = inputError,
                        supportingText = if (inputError) {
                            { Text(appRes.str(R.string.blocklist_message_required)) }
                        } else {
                            null
                        },
                        minLines = 2,
                        maxLines = 5,
                        shape = AppCorners.ControlShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("block_rule_message_input")
                    )

                    Text(
                        text = appRes.str(R.string.blocklist_scope_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedPkg == null,
                            onClick = { selectedPkg = null },
                            shape = AppCorners.ControlShape,
                            label = { Text(appRes.str(R.string.blocklist_all_apps)) },
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                        )
                        availablePackages.forEach { (pkg, label) ->
                            FilterChip(
                                selected = selectedPkg == pkg,
                                onClick = { selectedPkg = pkg },
                                shape = AppCorners.ControlShape,
                                label = { Text(label) },
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = messageInput.trim()
                        if (trimmed.isEmpty()) {
                            inputError = true
                            return@Button
                        }
                        val target = editingRule
                        if (target == null) {
                            onAddRule(trimmed, selectedPkg)
                        } else {
                            onUpdateRule(target.id, trimmed, selectedPkg)
                        }
                        showEditorDialog = false
                        editingRule = null
                    },
                    shape = AppCorners.ControlShape,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("block_rule_save_button")
                ) {
                    Text(appRes.str(R.string.save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEditorDialog = false
                        editingRule = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(appRes.str(R.string.cancel))
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("blocklist_subpage"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubPageBackButton(
                        onClick = onBack,
                        contentDescription = appRes.str(R.string.back),
                        testTag = "blocklist_subpage_back"
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = appRes.str(R.string.blocklist_subpage_title),
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = appRes.str(R.string.blocklist_subpage_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            editingRule = null
                            showEditorDialog = true
                        },
                        shape = AppCorners.ControlShape,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("add_block_rule_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(appRes.str(R.string.blocklist_add_btn))
                    }
                }
            }

            if (settings.blockedNotificationRules.isEmpty()) {
                item {
                    Card(
                        shape = AppCorners.CardShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("blocklist_empty_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsOff,
                                contentDescription = null,
                                tint = financeColors.pending,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = appRes.str(R.string.blocklist_empty_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = appRes.str(R.string.blocklist_empty_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(settings.blockedNotificationRules, key = { it.id }) { rule ->
                    val scopeLabel = rule.appLabel.takeIf { it.isNotBlank() }
                        ?: rule.packageName?.let { MalaysianPaymentApps.resolvePaymentMethod(it) }
                        ?: appRes.str(R.string.blocklist_all_apps)
                    Card(
                        shape = AppCorners.CardShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("block_rule_card_${rule.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = financeColors.pendingContainer,
                                    shape = AppCorners.BadgeShape
                                ) {
                                    Text(
                                        text = scopeLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = financeColors.onPendingContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                if (rule.createdAtMillis > 0L) {
                                    Text(
                                        text = LedgerTime.formatShortDateTime(
                                            rule.createdAtMillis,
                                            config.zoneId,
                                            config.regionLocale,
                                            config.use24Hour
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = rule.messagePattern.ifBlank { appRes.str(R.string.blocklist_hash_only_label) },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        editingRule = rule
                                        showEditorDialog = true
                                    },
                                    shape = AppCorners.ControlShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("edit_block_rule_${rule.id}")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(appRes.str(R.string.blocklist_edit_btn))
                                }
                                OutlinedButton(
                                    onClick = { onDeleteRule(rule.id) },
                                    shape = AppCorners.ControlShape,
                                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("delete_block_rule_${rule.id}")
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(appRes.str(R.string.delete))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
