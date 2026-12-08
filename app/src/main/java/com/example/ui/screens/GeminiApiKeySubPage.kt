package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.GeminiErrorCategory
import com.example.data.AutoRecordSettings
import com.example.domain.AiProvider
import com.example.ui.ApiKeyTestUiState
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AppCorners
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.MonoAmountFontFamily
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingContainer

private val ollamaPresetUrls = listOf(
    "http://10.0.2.2:11434",
    "http://127.0.0.1:11434",
    "http://192.168.1.100:11434"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeminiApiKeySubPage(
    settings: AutoRecordSettings,
    configuredProviders: Set<AiProvider>,
    testState: ApiKeyTestUiState,
    onLoadStoredApiKey: suspend (AiProvider) -> String,
    onSaveProviderConfig: (
        provider: AiProvider,
        rawKey: String,
        model: String,
        baseUrl: String,
        toastMessage: String
    ) -> Unit,
    onClearProviderKey: (provider: AiProvider, toastMessage: String) -> Unit,
    onTestConnection: (
        provider: AiProvider,
        candidateKey: String,
        model: String,
        baseUrl: String,
        testReceipt: Boolean
    ) -> Unit,
    onListModels: suspend (AiProvider, String, String) -> List<String>,
    onResetTestState: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val strings = LocalAppStrings.current
    val cardBorder = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

    var editingProvider by rememberSaveable { mutableStateOf(settings.activeAiProvider) }
    var keyInput by remember(editingProvider) { mutableStateOf("") }
    var modelInput by rememberSaveable(editingProvider) { mutableStateOf(settings.modelFor(editingProvider)) }
    var baseUrlInput by rememberSaveable(editingProvider) { mutableStateOf(settings.baseUrlFor(editingProvider)) }
    var showCustomEndpoint by rememberSaveable {
        mutableStateOf(
            editingProvider == AiProvider.OLLAMA ||
                settings.baseUrlFor(editingProvider) != editingProvider.defaultBaseUrl
        )
    }
    var keyVisible by rememberSaveable { mutableStateOf(false) }

    val providerIsReady = !editingProvider.requiresApiKey || editingProvider in configuredProviders
    var tutorialExpanded by rememberSaveable { mutableStateOf(!providerIsReady) }

    LaunchedEffect(editingProvider) {
        keyVisible = false
        modelInput = settings.modelFor(editingProvider)
        val savedUrl = settings.baseUrlFor(editingProvider)
        baseUrlInput = savedUrl
        showCustomEndpoint = editingProvider == AiProvider.OLLAMA || savedUrl != editingProvider.defaultBaseUrl
        onResetTestState()
        keyInput = onLoadStoredApiKey(editingProvider)
    }

    val trimmedKey = keyInput.trim()
    val trimmedModel = modelInput.trim().ifEmpty { editingProvider.defaultModel }
    val trimmedBaseUrl = baseUrlInput.trim().ifEmpty { editingProvider.defaultBaseUrl }
    val expectedPrefix = editingProvider.keyPrefixHint
    val showFormatHint = expectedPrefix != null &&
        trimmedKey.isNotEmpty() &&
        (!trimmedKey.startsWith(expectedPrefix) || trimmedKey.length < 16)
    val formatWarningText = strings.apiKeyFormatWarningFor(editingProvider)

    val badgeText = when {
        !editingProvider.requiresApiKey -> strings.apiKeyLocalReadyBadge
        editingProvider in configuredProviders -> strings.apiKeyConfiguredBadge
        else -> strings.apiKeyUnconfiguredBadge
    }

    val canTest = (!editingProvider.requiresApiKey || trimmedKey.isNotEmpty()) &&
        trimmedBaseUrl.isNotEmpty() &&
        testState !is ApiKeyTestUiState.Testing
    val canSave = (!editingProvider.requiresApiKey || trimmedKey.isNotEmpty()) &&
        trimmedModel.isNotEmpty() &&
        trimmedBaseUrl.isNotEmpty()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("api_key_subpage"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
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
                            testTag = "api_key_subpage_back"
                        )
                        Column {
                            Text(strings.apiKeySubpageTitle, style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = strings.apiKeySubpageSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        color = if (providerIsReady) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            PendingContainer
                        },
                        shape = AppCorners.BadgeShape
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (providerIsReady) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                PendingAmber
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // 5-Provider Selector Card
            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(strings.aiProviderSectionLabel, style = MaterialTheme.typography.titleMedium)
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AiProvider.entries.forEach { provider ->
                                val isEditing = provider == editingProvider
                                val isActiveGlobal = provider == settings.activeAiProvider
                                val isConfigured = !provider.requiresApiKey || provider in configuredProviders

                                FilterChip(
                                    selected = isEditing,
                                    onClick = { editingProvider = provider },
                                    shape = AppCorners.ControlShape,
                                    leadingIcon = {
                                        if (isActiveGlobal) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        } else if (isConfigured) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(IncomeGreen)
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = provider.shortName,
                                            fontWeight = if (isEditing || isActiveGlobal) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("ai_provider_chip_${provider.id}")
                                )
                            }
                        }
                    }
                }
            }

            // Provider Credentials, Model, Base URL, Test & Save Card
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = strings.apiKeyInputLabelFor(editingProvider),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        OutlinedTextField(
                            value = keyInput,
                            onValueChange = {
                                keyInput = it
                                if (testState != ApiKeyTestUiState.Idle) {
                                    onResetTestState()
                                }
                            },
                            placeholder = { Text(strings.apiKeyPlaceholderFor(editingProvider)) },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoAmountFontFamily),
                            visualTransformation = if (keyVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { keyVisible = !keyVisible },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("api_key_visibility_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (keyVisible) {
                                            Icons.Filled.VisibilityOff
                                        } else {
                                            Icons.Filled.Visibility
                                        },
                                        contentDescription = if (keyVisible) {
                                            strings.apiKeyHideDesc
                                        } else {
                                            strings.apiKeyShowDesc
                                        }
                                    )
                                }
                            },
                            singleLine = true,
                            shape = AppCorners.ControlShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("api_key_input")
                        )

                        if (!editingProvider.requiresApiKey) {
                            Text(
                                text = strings.aiOllamaKeyOptionalHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (showFormatHint && formatWarningText.isNotEmpty()) {
                            Text(
                                text = formatWarningText,
                                style = MaterialTheme.typography.labelSmall,
                                color = PendingAmber
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val clipText = clipboard.getText()?.text?.trim().orEmpty()
                                    if (clipText.isEmpty()) {
                                        onShowMessage(strings.apiKeyClipboardEmptyToast)
                                    } else {
                                        keyInput = clipText
                                        onResetTestState()
                                    }
                                },
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("api_key_paste_button")
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.apiKeyPasteBtn)
                            }

                            OutlinedButton(
                                onClick = {
                                    keyInput = ""
                                    onClearProviderKey(editingProvider, strings.apiKeyClearedToast)
                                },
                                enabled = trimmedKey.isNotEmpty() || editingProvider in configuredProviders,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("api_key_clear_button")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.apiKeyClearBtn)
                            }
                        }

                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )

                        // Model Name + Quick Presets
                        OutlinedTextField(
                            value = modelInput,
                            onValueChange = {
                                modelInput = it
                                if (testState != ApiKeyTestUiState.Idle) onResetTestState()
                            },
                            label = { Text(strings.aiModelInputLabel) },
                            placeholder = { Text(editingProvider.defaultModel) },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoAmountFontFamily),
                            singleLine = true,
                            shape = AppCorners.ControlShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_model_input")
                        )

                        Text(
                            text = strings.modelSetup.aiModelSuggestedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            editingProvider.suggestedModels.forEach { suggested ->
                                FilterChip(
                                    selected = modelInput.trim() == suggested,
                                    onClick = {
                                        modelInput = suggested
                                        if (testState != ApiKeyTestUiState.Idle) onResetTestState()
                                    },
                                    shape = AppCorners.ControlShape,
                                    label = {
                                        Text(
                                            text = suggested,
                                            fontFamily = MonoAmountFontFamily,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )
                            }
                        }

                        var showModels by remember(editingProvider, trimmedBaseUrl, trimmedKey) { mutableStateOf(false) }
                        TextButton(onClick = { showModels = true }, enabled = canTest) {
                            Text(strings.modelSetup.fetchModels)
                        }
                        if (showModels) {
                            ModelListDialog(
                                load = { onListModels(editingProvider, trimmedKey, trimmedBaseUrl) },
                                select = {
                                    modelInput = it
                                    onResetTestState()
                                    showModels = false
                                },
                                dismiss = { showModels = false }
                            )
                        }

                        // Endpoint Base URL (always open for Ollama; toggleable for cloud proxies/relays)
                        if (editingProvider != AiProvider.OLLAMA) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(AppCorners.ControlShape)
                                    .clickable { showCustomEndpoint = !showCustomEndpoint }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Link,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = strings.aiAdvancedEndpointToggle,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Icon(
                                    imageVector = if (showCustomEndpoint) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = editingProvider == AiProvider.OLLAMA || showCustomEndpoint,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = baseUrlInput,
                                    onValueChange = {
                                        baseUrlInput = it
                                        if (testState != ApiKeyTestUiState.Idle) onResetTestState()
                                    },
                                    label = { Text(strings.aiBaseUrlInputLabel) },
                                    placeholder = { Text(editingProvider.defaultBaseUrl) },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoAmountFontFamily),
                                    singleLine = true,
                                    shape = AppCorners.ControlShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_base_url_input")
                                )

                                if (editingProvider == AiProvider.OLLAMA) {
                                    Text(
                                        text = strings.aiOllamaPresetsLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        ollamaPresetUrls.forEach { preset ->
                                            FilterChip(
                                                selected = baseUrlInput.trim() == preset,
                                                onClick = {
                                                    baseUrlInput = preset
                                                    if (testState != ApiKeyTestUiState.Idle) onResetTestState()
                                                },
                                                shape = AppCorners.ControlShape,
                                                label = {
                                                    Text(
                                                        text = preset,
                                                        fontFamily = MonoAmountFontFamily,
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Test Connection & Save/Activate buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onTestConnection(
                                        editingProvider,
                                        trimmedKey,
                                        trimmedModel,
                                        trimmedBaseUrl,
                                        false
                                    )
                                },
                                enabled = canTest,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("api_key_test_button")
                            ) {
                                if (testState is ApiKeyTestUiState.Testing) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(strings.apiKeyTestingBtn)
                                } else {
                                    Icon(Icons.Filled.WifiTethering, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.apiKeyTestBtn)
                                }
                            }

                            Button(
                                onClick = {
                                    onSaveProviderConfig(
                                        editingProvider,
                                        trimmedKey,
                                        trimmedModel,
                                        trimmedBaseUrl,
                                        strings.apiKeySavedToastFor(editingProvider)
                                    )
                                },
                                enabled = canSave,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("api_key_save_button")
                            ) {
                                Text(strings.apiKeySaveBtn)
                            }
                        }

                        TextButton(
                            onClick = { onTestConnection(editingProvider, trimmedKey, trimmedModel, trimmedBaseUrl, true) },
                            enabled = canTest
                        ) { Text(strings.modelSetup.testReceipt) }

                        when (testState) {
                            ApiKeyTestUiState.Idle,
                            ApiKeyTestUiState.Testing -> Unit

                            is ApiKeyTestUiState.Success -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    shape = AppCorners.ControlShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("api_key_test_result_success")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = IncomeGreen,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = if (testState.receipt) strings.modelSetup.receiptTestSuccess else strings.apiKeyTestSuccess(
                                                "${testState.provider.shortName} · ${testState.modelName}",
                                                testState.latencyMs
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }

                            is ApiKeyTestUiState.Failure -> {
                                val errorMessage = when (testState.category) {
                                    GeminiErrorCategory.INVALID_KEY -> strings.apiKeyTestInvalid
                                    GeminiErrorCategory.QUOTA_EXCEEDED -> strings.apiKeyTestQuota
                                    GeminiErrorCategory.INVALID_ENDPOINT -> strings.apiKeyTestInvalidEndpoint
                                    GeminiErrorCategory.INVALID_RESPONSE -> strings.modelSetup.probeMismatch
                                    GeminiErrorCategory.MODEL_NOT_FOUND -> strings.apiKeyTestModelNotFound
                                    GeminiErrorCategory.NETWORK -> strings.apiKeyTestNetworkFor(testState.provider)
                                    GeminiErrorCategory.SERVER -> strings.apiKeyTestServer(testState.httpStatus)
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                    shape = AppCorners.ControlShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("api_key_test_result_failure")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = errorMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible Step-by-Step Setup Tutorial Card
            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_key_tutorial_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { tutorialExpanded = !tutorialExpanded }
                                .padding(16.dp)
                                .testTag("api_key_tutorial_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.HelpOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.apiKeyTutorialHeaderFor(editingProvider),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = strings.apiKeyTutorialSubheader,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (tutorialExpanded) {
                                    Icons.Filled.ExpandLess
                                } else {
                                    Icons.Filled.ExpandMore
                                },
                                contentDescription = if (tutorialExpanded) {
                                    strings.apiKeyTutorialCollapseDesc
                                } else {
                                    strings.apiKeyTutorialExpandDesc
                                },
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(
                            visible = tutorialExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HorizontalDivider(
                                    thickness = 0.75.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )

                                strings.apiKeyTutorialStepsFor(editingProvider).forEachIndexed { index, (stepTitle, stepDesc) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${index + 1}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(stepTitle, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = stepDesc,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val consoleUrl = editingProvider.consoleUrl
                                    Button(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(consoleUrl))
                                            try {
                                                context.startActivity(intent)
                                            } catch (_: ActivityNotFoundException) {
                                                clipboard.setText(AnnotatedString(consoleUrl))
                                                onShowMessage(strings.apiKeyNoBrowserToast)
                                            }
                                        },
                                        shape = AppCorners.ControlShape,
                                        modifier = Modifier
                                            .weight(1.4f)
                                            .height(48.dp)
                                            .testTag("open_ai_studio_button")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.apiKeyOpenConsoleBtnFor(editingProvider))
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(consoleUrl))
                                            onShowMessage(strings.apiKeyUrlCopiedToast)
                                        },
                                        shape = AppCorners.ControlShape,
                                        modifier = Modifier
                                            .weight(0.9f)
                                            .height(48.dp)
                                            .testTag("copy_ai_studio_url_button")
                                    ) {
                                        Icon(
                                            Icons.Filled.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.apiKeyCopyStudioUrlBtn)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
