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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.GeminiErrorCategory
import com.example.data.AutoRecordSettings
import com.example.domain.AiProvider
import com.example.ui.ApiKeyTestUiState
import com.example.ui.i18n.LocalAppRes
import com.example.ui.theme.AppCorners
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MonoAmountFontFamily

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
    val appRes = LocalAppRes.current
    val financeColors = LocalFinanceColors.current
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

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
    val formatWarningText = appRes.apiKeyFormatWarning(editingProvider)

    val badgeText = when {
        !editingProvider.requiresApiKey -> appRes.str(R.string.api_key_local_ready_badge)
        editingProvider in configuredProviders -> appRes.str(R.string.api_key_configured_badge)
        else -> appRes.str(R.string.api_key_unconfigured_badge)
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        SubPageBackButton(
                            onClick = onBack,
                            contentDescription = appRes.str(R.string.back),
                            testTag = "api_key_subpage_back"
                        )
                        Column {
                            Text(appRes.str(R.string.api_key_subpage_title), style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = appRes.str(R.string.api_key_subpage_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = if (providerIsReady) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            financeColors.pendingContainer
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
                                financeColors.onPendingContainer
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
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
                            Text(appRes.str(R.string.ai_provider_section_label), style = MaterialTheme.typography.titleMedium)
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
                                                    .background(financeColors.income)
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
                                        .defaultMinSize(minHeight = 48.dp)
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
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
                                text = appRes.apiKeyInputLabel(editingProvider),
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
                            placeholder = { Text(appRes.apiKeyPlaceholder(editingProvider)) },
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
                                        contentDescription = appRes.str(
                                            if (keyVisible) R.string.api_key_hide_desc else R.string.api_key_show_desc
                                        )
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
                                text = appRes.str(R.string.ai_ollama_key_optional_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (showFormatHint && formatWarningText.isNotEmpty()) {
                            Text(
                                text = formatWarningText,
                                style = MaterialTheme.typography.labelSmall,
                                color = financeColors.pending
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
                                        onShowMessage(appRes.str(R.string.api_key_clipboard_empty_toast))
                                    } else {
                                        keyInput = clipText
                                        onResetTestState()
                                    }
                                },
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("api_key_paste_button")
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(appRes.str(R.string.api_key_paste_btn), softWrap = true, textAlign = TextAlign.Center)
                            }

                            OutlinedButton(
                                onClick = {
                                    keyInput = ""
                                    onClearProviderKey(editingProvider, appRes.str(R.string.api_key_cleared_toast))
                                },
                                enabled = trimmedKey.isNotEmpty() || editingProvider in configuredProviders,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("api_key_clear_button")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(appRes.str(R.string.api_key_clear_btn), softWrap = true, textAlign = TextAlign.Center)
                            }
                        }

                        HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outlineVariant)

                        OutlinedTextField(
                            value = modelInput,
                            onValueChange = {
                                modelInput = it
                                if (testState != ApiKeyTestUiState.Idle) onResetTestState()
                            },
                            label = { Text(appRes.str(R.string.ai_model_input_label)) },
                            placeholder = { Text(editingProvider.defaultModel) },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoAmountFontFamily),
                            singleLine = true,
                            shape = AppCorners.ControlShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_model_input")
                        )

                        Text(
                            text = appRes.str(R.string.ai_model_suggested_label),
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
                        TextButton(
                            onClick = { showModels = true },
                            enabled = canTest,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(appRes.str(R.string.ai_fetch_models))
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

                        if (editingProvider != AiProvider.OLLAMA) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(AppCorners.ControlShape)
                                    .clickable { showCustomEndpoint = !showCustomEndpoint }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Filled.Link,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = appRes.str(R.string.ai_advanced_endpoint_toggle),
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
                                    label = { Text(appRes.str(R.string.ai_base_url_input_label)) },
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
                                        text = appRes.str(R.string.ai_ollama_presets_label),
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
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("api_key_test_button")
                            ) {
                                if (testState is ApiKeyTestUiState.Testing) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(appRes.str(R.string.api_key_testing_btn), softWrap = true, textAlign = TextAlign.Center)
                                } else {
                                    Icon(Icons.Filled.WifiTethering, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(appRes.str(R.string.api_key_test_btn), softWrap = true, textAlign = TextAlign.Center)
                                }
                            }

                            Button(
                                onClick = {
                                    onSaveProviderConfig(
                                        editingProvider,
                                        trimmedKey,
                                        trimmedModel,
                                        trimmedBaseUrl,
                                        appRes.str(R.string.api_key_saved_toast, editingProvider.shortName)
                                    )
                                },
                                enabled = canSave,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("api_key_save_button")
                            ) {
                                Text(appRes.str(R.string.api_key_save_btn), softWrap = true, textAlign = TextAlign.Center)
                            }
                        }

                        TextButton(
                            onClick = { onTestConnection(editingProvider, trimmedKey, trimmedModel, trimmedBaseUrl, true) },
                            enabled = canTest,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(appRes.str(R.string.ai_test_receipt))
                        }

                        when (testState) {
                            ApiKeyTestUiState.Idle,
                            ApiKeyTestUiState.Testing -> Unit

                            is ApiKeyTestUiState.Success -> {
                                Surface(
                                    color = financeColors.incomeContainer,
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
                                            tint = financeColors.income,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = if (testState.receipt) {
                                                appRes.str(R.string.ai_receipt_test_success)
                                            } else {
                                                appRes.str(
                                                    R.string.api_key_test_success,
                                                    "${testState.provider.shortName} · ${testState.modelName}",
                                                    testState.latencyMs
                                                )
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = financeColors.onIncomeContainer
                                        )
                                    }
                                }
                            }

                            is ApiKeyTestUiState.Failure -> {
                                val errorMessage = when (testState.category) {
                                    GeminiErrorCategory.INVALID_KEY -> appRes.str(R.string.api_key_test_invalid)
                                    GeminiErrorCategory.QUOTA_EXCEEDED -> appRes.str(R.string.api_key_test_quota)
                                    GeminiErrorCategory.INVALID_ENDPOINT -> appRes.str(R.string.api_key_test_invalid_endpoint)
                                    GeminiErrorCategory.INVALID_RESPONSE -> appRes.str(R.string.ai_probe_mismatch)
                                    GeminiErrorCategory.MODEL_NOT_FOUND -> appRes.str(R.string.api_key_test_model_not_found)
                                    GeminiErrorCategory.NETWORK -> appRes.apiKeyTestNetwork(testState.provider)
                                    GeminiErrorCategory.SERVER -> appRes.apiKeyTestServer(testState.httpStatus)
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_key_tutorial_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 60.dp)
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
                                    text = appRes.apiKeyTutorialHeader(editingProvider),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = appRes.str(R.string.api_key_tutorial_subheader),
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
                                contentDescription = appRes.str(
                                    if (tutorialExpanded) {
                                        R.string.api_key_tutorial_collapse_desc
                                    } else {
                                        R.string.api_key_tutorial_expand_desc
                                    }
                                ),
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
                                HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outlineVariant)

                                appRes.apiKeyTutorialSteps(editingProvider).forEachIndexed { index, (stepTitle, stepDesc) ->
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
                                                onShowMessage(appRes.str(R.string.api_key_no_browser_toast))
                                            }
                                        },
                                        shape = AppCorners.ControlShape,
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("open_ai_studio_button")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = appRes.apiKeyOpenConsoleBtn(editingProvider),
                                            softWrap = true,
                                            textAlign = TextAlign.Center
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(consoleUrl))
                                            onShowMessage(appRes.str(R.string.api_key_url_copied_toast))
                                        },
                                        shape = AppCorners.ControlShape,
                                        modifier = Modifier
                                            .weight(0.9f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("copy_ai_studio_url_button")
                                    ) {
                                        Icon(
                                            Icons.Filled.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = appRes.str(R.string.api_key_copy_url_btn),
                                            softWrap = true,
                                            textAlign = TextAlign.Center
                                        )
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
