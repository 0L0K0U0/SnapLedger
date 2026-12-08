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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AutoRecordSettings
import com.example.domain.AiProvider
import com.example.domain.AppLanguage
import com.example.domain.AutoRecordMode
import com.example.domain.MalaysianPaymentApps
import com.example.notification.NotificationPermissionHelper
import com.example.ui.ApiKeyTestUiState
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.rememberHeroGlassPalette
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AppCorners
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.MonoAmountFontFamily
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingContainer
import kotlin.math.roundToInt

enum class SettingsSubPage {
    MAIN,
    MONITORED_APPS,
    LANGUAGE,
    GEMINI_API_KEY
}

@Composable
fun SettingsScreen(
    settings: AutoRecordSettings,
    configuredProviders: Set<AiProvider>,
    activeAiReady: Boolean,
    apiKeyTestState: ApiKeyTestUiState,
    glassTransparencyPercent: Int,
    notificationPermissionGranted: Boolean,
    postNotificationGranted: Boolean = true,
    onRequestPostNotificationPermission: () -> Unit = {},
    subPage: SettingsSubPage,
    onSubPageChange: (SettingsSubPage) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onLoadStoredApiKey: suspend (AiProvider) -> String,
    onSaveProviderConfig: (AiProvider, String, String, String, String) -> Unit,
    onClearProviderKey: (AiProvider, String) -> Unit,
    onTestProviderConnection: (AiProvider, String, String, String, Boolean) -> Unit,
    onListModels: suspend (AiProvider, String, String) -> List<String>,
    onResetApiKeyTestState: () -> Unit,
    onShowMessage: (String) -> Unit,
    onGlassTransparencyChange: (Int) -> Unit,
    onSetHideWidgetAmount: (Boolean) -> Unit,
    onSetAutoRecordEnabled: (Boolean) -> Unit,
    onSetAutoRecordMode: (AutoRecordMode) -> Unit,
    onTogglePackage: (String) -> Unit,
    onResetDefaultPackages: () -> Unit,
    onAddCustomPackage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Back inside Settings sub-pages returns to Settings MAIN without changing FloatingNav collapse state
    BackHandler(enabled = subPage != SettingsSubPage.MAIN) {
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
                glassTransparencyPercent = glassTransparencyPercent,
                notificationPermissionGranted = notificationPermissionGranted,
                postNotificationGranted = postNotificationGranted,
                onRequestPostNotificationPermission = onRequestPostNotificationPermission,
                onOpenApiKey = { onSubPageChange(SettingsSubPage.GEMINI_API_KEY) },
                onOpenMonitoredApps = { onSubPageChange(SettingsSubPage.MONITORED_APPS) },
                onOpenLanguage = { onSubPageChange(SettingsSubPage.LANGUAGE) },
                onGlassTransparencyChange = onGlassTransparencyChange,
                onSetHideWidgetAmount = onSetHideWidgetAmount,
                onSetAutoRecordEnabled = onSetAutoRecordEnabled,
                onSetAutoRecordMode = onSetAutoRecordMode
            )

            SettingsSubPage.MONITORED_APPS -> MonitoredAppsSubPage(
                settings = settings,
                onBack = { onSubPageChange(SettingsSubPage.MAIN) },
                onTogglePackage = onTogglePackage,
                onResetDefaults = onResetDefaultPackages,
                onAddCustomPackage = onAddCustomPackage
            )

            SettingsSubPage.LANGUAGE -> LanguageSubPage(
                currentLanguage = settings.language,
                onBack = { onSubPageChange(SettingsSubPage.MAIN) },
                onSelectLanguage = onSelectLanguage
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
        modifier = modifier.padding(start = 4.dp, top = 4.dp)
    )
}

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
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = iconBg,
            shape = AppCorners.ControlShape,
            modifier = Modifier.size(44.dp)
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
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            color = badgeBg,
            shape = AppCorners.BadgeShape
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = badgeFg,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
            )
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
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = CircleShape,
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
    glassTransparencyPercent: Int,
    notificationPermissionGranted: Boolean,
    postNotificationGranted: Boolean,
    onRequestPostNotificationPermission: () -> Unit,
    onOpenApiKey: () -> Unit,
    onOpenMonitoredApps: () -> Unit,
    onOpenLanguage: () -> Unit,
    onGlassTransparencyChange: (Int) -> Unit,
    onSetHideWidgetAmount: (Boolean) -> Unit,
    onSetAutoRecordEnabled: (Boolean) -> Unit,
    onSetAutoRecordMode: (AutoRecordMode) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val darkTheme = isSystemInDarkTheme()
    val heroPalette = rememberHeroGlassPalette(
        transparencyPercent = glassTransparencyPercent,
        darkTheme = darkTheme
    )
    val cardBorder = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    val activeProvider = settings.activeAiProvider
    val aiStatusShort = when {
        !activeProvider.requiresApiKey -> "${activeProvider.shortName} · ${strings.apiKeyLocalReadyBadge}"
        activeAiReady -> "${activeProvider.shortName} · ${strings.apiKeyConfiguredBadge}"
        else -> "${activeProvider.shortName} · ${strings.apiKeyUnconfiguredBadge}"
    }
    val autoLogShort = when {
        !notificationPermissionGranted -> strings.notifDisabledPill
        !settings.enabled -> strings.autoRecordPausedPill
        else -> strings.autoModeLabel(settings.mode)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("settings_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // Emerald Liquid Glass Status Hero Card
            item {
                LiquidGlassSurface(
                    palette = heroPalette,
                    transparencyPercent = glassTransparencyPercent,
                    shape = AppCorners.HeroShape,
                    elevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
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
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.appBrandTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = heroPalette.contentPrimary
                                )
                                Text(
                                    text = strings.settingsSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = heroPalette.contentSecondary
                                )
                            }
                            Surface(
                                color = heroPalette.activePillColor,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = heroPalette.contentPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = heroPalette.activePillColor,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(AppCorners.ControlShape)
                                    .clickable(onClick = onOpenApiKey)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = strings.settingsHeroAiLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = heroPalette.contentSecondary
                                    )
                                    Text(
                                        text = aiStatusShort,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = heroPalette.contentPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                color = heroPalette.activePillColor,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .weight(1f)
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
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = strings.settingsHeroAutoLogLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = heroPalette.contentSecondary
                                    )
                                    Text(
                                        text = autoLogShort,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = heroPalette.contentPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 1: AI & Preferences (Grouped Card)
            item {
                SettingsSectionHeader(title = strings.settingsSectionPreferences)
            }

            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsNavRow(
                            icon = Icons.Filled.Key,
                            iconBg = if (activeAiReady) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                PendingContainer
                            },
                            iconTint = if (activeAiReady) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                PendingAmber
                            },
                            title = strings.apiKeySettingTitle,
                            subtitle = strings.apiKeySettingDesc,
                            badgeText = aiStatusShort,
                            badgeBg = if (activeAiReady) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            } else {
                                PendingContainer
                            },
                            badgeFg = if (activeAiReady) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                PendingAmber
                            },
                            onClick = onOpenApiKey,
                            testTag = "open_api_key_subpage_card"
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )

                        SettingsNavRow(
                            icon = Icons.Filled.Language,
                            iconBg = MaterialTheme.colorScheme.primaryContainer,
                            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                            title = strings.languageSettingTitle,
                            subtitle = strings.languageSettingDesc,
                            badgeText = settings.language.nativeLabel,
                            badgeBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            badgeFg = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = onOpenLanguage,
                            testTag = "open_language_subpage_card"
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )

                        SettingsNavRow(
                            icon = Icons.Filled.Apps,
                            iconBg = MaterialTheme.colorScheme.secondaryContainer,
                            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                            title = strings.monitoredAppsCardTitle,
                            subtitle = strings.monitoredAppsCardSubtitle,
                            badgeText = strings.monitoredAppsSummary(settings.selectedPackages.size),
                            badgeBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            badgeFg = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = onOpenMonitoredApps,
                            testTag = "open_monitored_apps_subpage_card"
                        )
                    }
                }
            }

            // Section 2: Appearance & Widgets
            item {
                SettingsSectionHeader(title = strings.settingsSectionAppearance)
            }

            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = AppCorners.ControlShape,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.Palette,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Text(strings.appearanceTitle, style = MaterialTheme.typography.titleMedium)
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                shape = AppCorners.BadgeShape
                            ) {
                                Text(
                                    text = "${glassTransparencyPercent}%",
                                    fontFamily = MonoAmountFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("glass_transparency_value")
                                )
                            }
                        }

                        LiquidGlassSurface(
                            palette = heroPalette,
                            transparencyPercent = glassTransparencyPercent,
                            shape = AppCorners.ControlShape,
                            elevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("glass_preview_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = heroPalette.contentPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = strings.glassPreviewTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = heroPalette.contentPrimary
                                        )
                                        Text(
                                            text = strings.glassPreviewSubtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = heroPalette.contentSecondary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "RM 15.50",
                                    fontFamily = MonoAmountFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = heroPalette.contentPrimary
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(strings.glassTransparencyLabel, style = MaterialTheme.typography.titleSmall)
                            Slider(
                                value = glassTransparencyPercent.toFloat(),
                                onValueChange = { raw ->
                                    onGlassTransparencyChange(raw.roundToInt().coerceIn(0, 80))
                                },
                                valueRange = 0f..80f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("glass_transparency_slider")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    strings.glassOpaqueLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    strings.glassDefaultLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    strings.glassTranslucentLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0, 35, 65).forEach { preset ->
                                    FilterChip(
                                        selected = glassTransparencyPercent == preset,
                                        onClick = { onGlassTransparencyChange(preset) },
                                        shape = AppCorners.ControlShape,
                                        label = {
                                            Text(
                                                text = "$preset%",
                                                fontFamily = MonoAmountFontFamily,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )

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
                                Text(strings.hideWidgetAmountTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = strings.hideWidgetAmountDesc,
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

            // Section 3: Auto-Log Engine (Unified Card)
            item {
                SettingsSectionHeader(title = strings.settingsSectionAutoLog)
            }

            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = if (notificationPermissionGranted) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                PendingContainer.copy(alpha = 0.85f)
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
                                    tint = if (notificationPermissionGranted) IncomeGreen else PendingAmber
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (notificationPermissionGranted) {
                                            strings.notifGrantedTitle
                                        } else {
                                            strings.notifMissingTitle
                                        },
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (notificationPermissionGranted) {
                                            strings.notifGrantedDesc
                                        } else {
                                            strings.notifMissingDesc
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { NotificationPermissionHelper.openNotificationListenerSettings(context) },
                            shape = AppCorners.ControlShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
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
                            Text(if (notificationPermissionGranted) strings.manageNotifAccess else strings.grantNotifAccess)
                        }

                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )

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
                                Text(strings.enableAutoRecordTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = strings.enableAutoRecordDesc,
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

                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )

                        Text(strings.autoModeTitle, style = MaterialTheme.typography.titleSmall)

                        AutoRecordMode.entries.forEach { mode ->
                            val selected = settings.mode == mode
                            Surface(
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                border = if (selected) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                                } else {
                                    null
                                },
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .fillMaxWidth()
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
                                            text = strings.autoModeLabel(mode),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        )
                                        Text(
                                            text = strings.autoModeDesc(mode),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )

                        // Reminder Notification Permission (Android 13+ POST_NOTIFICATIONS, distinct from Notification Listener)
                        Surface(
                            color = if (postNotificationGranted) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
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
                                        tint = if (postNotificationGranted) IncomeGreen else PendingAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = strings.pendingNotification.postNotifTitle,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                Text(
                                    text = if (postNotificationGranted) {
                                        strings.pendingNotification.postNotifGrantedDesc
                                    } else {
                                        strings.pendingNotification.postNotifMissingDesc
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = onRequestPostNotificationPermission,
                                    shape = AppCorners.ControlShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("post_notification_permission_button")
                                ) {
                                    Text(
                                        if (postNotificationGranted) {
                                            strings.pendingNotification.postNotifManageBtn
                                        } else {
                                            strings.pendingNotification.postNotifGrantBtn
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 4: Privacy & Widget Guide
            item {
                SettingsSectionHeader(title = strings.settingsSectionPrivacy)
            }

            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                    ),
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
                            Text(strings.privacyTitle, style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = strings.privacyBullets,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )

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
                            Text(strings.widgetGuideTitle, style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = strings.widgetGuideBullets,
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
private fun MonitoredAppsSubPage(
    settings: AutoRecordSettings,
    onBack: () -> Unit,
    onTogglePackage: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onAddCustomPackage: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val cardBorder = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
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
                            contentDescription = strings.back,
                            testTag = "apps_subpage_back"
                        )
                        Column {
                            Text(strings.monitoredAppsSubpageTitle, style = MaterialTheme.typography.headlineSmall)
                            Text(
                                strings.monitoredAppsSummary(settings.selectedPackages.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    TextButton(
                        onClick = onResetDefaults,
                        modifier = Modifier.testTag("reset_default_apps_btn")
                    ) {
                        Text(strings.resetDefaultsBtn)
                    }
                }
            }

            item {
                Text(
                    text = strings.monitoredAppsSubpageDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.monitoredAppsSearchPlaceholder) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = strings.searchDesc) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = strings.clearSearchDesc)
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                                                    strings.installedOnDeviceBadge,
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
                                HorizontalDivider(
                                    thickness = 0.75.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                            }
                        }

                        if (customPackages.isNotEmpty()) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(strings.customPackagesHeader, style = MaterialTheme.typography.labelMedium)
                            customPackages.forEach { pkg ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                            placeholder = { Text(strings.customPackagePlaceholder) },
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
                                .height(48.dp)
                                .testTag("add_custom_package_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = strings.addPackageDesc)
                        }
                    }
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
    val strings = LocalAppStrings.current

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("language_subpage"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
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
                        contentDescription = strings.back,
                        testTag = "language_subpage_back"
                    )
                    Column {
                        Text(strings.languageSubpageTitle, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = strings.languageSubpageSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(AppLanguage.entries) { lang ->
                val selected = currentLanguage == lang
                val secondaryDesc = when (lang) {
                    AppLanguage.ZH -> "随手记 · 马来西亚令吉 RM · 中文界面"
                    AppLanguage.EN -> "SnapLedger · Malaysian Ringgit (RM) · English UI"
                    AppLanguage.MS -> "SnapLedger · Ringgit Malaysia (RM) · Antaramuka Bahasa Melayu"
                }

                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = if (selected) {
                        BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                    } else {
                        BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppCorners.CardShape)
                        .clickable { onSelectLanguage(lang) }
                        .testTag("lang_option_${lang.code}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectLanguage(lang) }
                        )
                        Surface(
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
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
                                text = lang.nativeLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = secondaryDesc,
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
