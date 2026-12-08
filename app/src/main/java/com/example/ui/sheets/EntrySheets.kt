package com.example.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.TransactionEntity
import com.example.domain.CategoryCatalog
import com.example.domain.MalaysiaTime
import com.example.domain.MoneyFormatter
import com.example.domain.ParsedSentenceItem
import com.example.domain.PaymentMethodCatalog
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.ui.ReceiptScanState
import com.example.ui.SentenceParseState
import com.example.ui.components.ReceiptImagePreview
import com.example.ui.components.SourceTagChip
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AppCorners
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingContainer
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import java.time.LocalDate

private val SheetTopShape = RoundedCornerShape(topStart = AppCorners.Hero, topEnd = AppCorners.Hero)

@Composable
private fun glassSheetContainerColor(transparencyPercent: Int): Color {
    val dark = isSystemInDarkTheme()
    val alpha = (1f - (transparencyPercent.coerceIn(0, 80) * 0.65f) / 100f).coerceIn(0.45f, 1.0f)
    return if (dark) {
        Color(0xFF122B24).copy(alpha = alpha)
    } else {
        Color(0xFFEDF7F3).copy(alpha = alpha)
    }
}

@Composable
fun ScanSourceChooserDialog(
    transparencyPercent: Int,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppCorners.HeroShape,
        containerColor = glassSheetContainerColor(transparencyPercent),
        title = { Text(strings.scanReceiptBtn) },
        text = { Text(strings.scanChooserDesc) },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onTakePhoto()
                },
                shape = AppCorners.ControlShape
            ) {
                Text(strings.scanChooserCamera)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onPickGallery()
                },
                shape = AppCorners.ControlShape
            ) {
                Text(strings.scanChooserGallery)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManualEntrySheet(
    transparencyPercent: Int = 35,
    onSave: (
        type: TransactionType,
        amountCents: Long,
        merchant: String,
        category: String,
        paymentMethod: String,
        timestampMillis: Long,
        note: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("餐饮") }
    var merchant by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("现金") }
    var dateText by remember { mutableStateOf(MalaysiaTime.today().toString()) }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val categoriesForType = when (type) {
        TransactionType.EXPENSE -> CategoryCatalog.expenseCategories
        TransactionType.INCOME -> CategoryCatalog.incomeCategories
        TransactionType.TRANSFER -> CategoryCatalog.transferCategories
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetTopShape,
        containerColor = glassSheetContainerColor(transparencyPercent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(strings.manualEntryBtn, style = MaterialTheme.typography.headlineSmall)
            Text(
                strings.manualSheetSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = type == t,
                        onClick = {
                            type = t
                            category = when (t) {
                                TransactionType.EXPENSE -> "餐饮"
                                TransactionType.INCOME -> "收款"
                                TransactionType.TRANSFER -> "充值转账"
                            }
                        },
                        shape = AppCorners.ControlShape,
                        label = { Text(strings.typeLabel(t)) }
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    errorMsg = null
                },
                label = { Text(strings.amountRmLabel) },
                placeholder = { Text(strings.amountExamplePlaceholder) },
                prefix = { Text("RM ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = AppCorners.ControlShape,
                isError = errorMsg != null,
                supportingText = errorMsg?.let { { Text(it) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_amount_input")
            )

            Text(strings.categoryLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categoriesForType.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        shape = AppCorners.ControlShape,
                        label = { Text(strings.categoryLabel(cat)) },
                        modifier = Modifier.testTag("manual_category_$cat")
                    )
                }
            }

            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text(strings.merchantOptionalLabel) },
                placeholder = { Text(strings.merchantOptionalPlaceholder) },
                singleLine = true,
                shape = AppCorners.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_merchant_input")
            )

            Text(strings.paymentMethodLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("现金", "Touch 'n Go eWallet", "Maybank MAE", "GrabPay", "银行卡").forEach { method ->
                    FilterChip(
                        selected = paymentMethod == method,
                        onClick = { paymentMethod = method },
                        shape = AppCorners.ControlShape,
                        label = { Text(strings.paymentMethodLabel(method)) }
                    )
                }
            }

            OutlinedTextField(
                value = dateText,
                onValueChange = { dateText = it },
                label = { Text(strings.dateLabel) },
                singleLine = true,
                shape = AppCorners.ControlShape,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.noteOptionalLabel) },
                singleLine = true,
                shape = AppCorners.ControlShape,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val cents = MoneyFormatter.parseInputToCents(amountText)
                    if (cents == null || cents <= 0L) {
                        errorMsg = strings.amountErrorInvalid
                        return@Button
                    }
                    val parsedDate = runCatching { LocalDate.parse(dateText.trim()) }.getOrElse { MalaysiaTime.today() }
                    val nowLocal = MalaysiaTime.toZonedDateTime(MalaysiaTime.nowMillis()).toLocalTime()
                    val ts = parsedDate.atTime(nowLocal).atZone(MalaysiaTime.ZONE_ID).toInstant().toEpochMilli()
                    onSave(type, cents, merchant, category, paymentMethod, ts, note)
                    onDismiss()
                },
                shape = AppCorners.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("manual_save_button")
            ) {
                Text(strings.saveBillBtn)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SentenceEntrySheet(
    sentenceState: SentenceParseState,
    transparencyPercent: Int = 35,
    onParseSentence: (String) -> Unit,
    onConfirmItems: (List<ParsedSentenceItem>) -> Unit,
    onOpenApiKeySettings: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var inputText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetTopShape,
        containerColor = glassSheetContainerColor(transparencyPercent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(strings.sentenceEntryBtn, style = MaterialTheme.typography.headlineSmall)
            Text(
                strings.sentenceSheetSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                label = { Text(strings.sentenceInputLabel) },
                placeholder = { Text(strings.sentencePlaceholder) },
                minLines = 2,
                shape = AppCorners.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sentence_input")
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val example = strings.sentenceExampleText
                FilterChip(
                    selected = false,
                    onClick = { inputText = example },
                    shape = AppCorners.ControlShape,
                    label = { Text("${strings.sentenceFillExamplePrefix}$example") }
                )
            }

            Button(
                onClick = { onParseSentence(inputText) },
                enabled = inputText.isNotBlank() && sentenceState !is SentenceParseState.Parsing,
                shape = AppCorners.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sentence_parse_button")
            ) {
                if (sentenceState is SentenceParseState.Parsing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.sentenceParsingBtn)
                } else {
                    Text(strings.sentenceParseBtn)
                }
            }

            when (sentenceState) {
                SentenceParseState.Idle,
                SentenceParseState.Parsing -> Unit
                is SentenceParseState.Error -> {
                    Text(
                        text = sentenceState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                is SentenceParseState.DraftReady -> {
                    val editableItems = remember(sentenceState.items) {
                        mutableStateListOf<ParsedSentenceItem>().apply { addAll(sentenceState.items) }
                    }
                    if (sentenceState.missingApiKey) {
                        Surface(
                            color = PendingContainer,
                            shape = AppCorners.ControlShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.missingApiKeySentenceNotice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PendingAmber,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenApiKeySettings()
                                    }
                                ) {
                                    Text(strings.configureApiKeyNowBtn)
                                }
                            }
                        }
                    } else {
                        sentenceState.notice?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelSmall,
                                color = PendingAmber
                            )
                        }
                    }
                    Text(strings.sentenceDraftTitle(editableItems.size), style = MaterialTheme.typography.titleSmall)

                    editableItems.forEachIndexed { index, item ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                            shape = AppCorners.ControlShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${strings.sentenceItemIndex(index + 1)} · ${strings.categoryLabel(item.category)} · ${strings.paymentMethodLabel(item.paymentMethod)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(
                                        onClick = { editableItems.removeAt(index) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = strings.sentenceRemoveItemDesc, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(item.merchant, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        MoneyFormatter.formatRm(item.amountCents),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                Text(
                                    "${strings.sentenceDatePrefix}${MalaysiaTime.formatDate(item.timestampMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { onConfirmItems(editableItems.toList()) },
                        enabled = editableItems.isNotEmpty(),
                        shape = AppCorners.ControlShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sentence_confirm_save_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.sentenceConfirmAllBtn(editableItems.size))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReceiptScanSheet(
    state: ReceiptScanState,
    transparencyPercent: Int = 35,
    onSaveReview: (
        amountCents: Long,
        merchant: String,
        category: String,
        type: TransactionType,
        paymentMethod: String,
        timestampMillis: Long,
        transactionRef: String?,
        receiptImageUri: String?,
        note: String
    ) -> Unit,
    onOpenApiKeySettings: () -> Unit = {},
    onDismiss: () -> Unit
) {
    if (state is ReceiptScanState.Idle) return
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetTopShape,
        containerColor = glassSheetContainerColor(transparencyPercent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(strings.receiptSheetTitle, style = MaterialTheme.typography.headlineSmall)

            when (state) {
                ReceiptScanState.Idle -> Unit
                is ReceiptScanState.Recognizing -> {
                    ReceiptImagePreview(
                        uriString = state.imageUri,
                        modifier = Modifier.heightIn(max = 220.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(strings.receiptRecognizing)
                    }
                }
                is ReceiptScanState.Review -> {
                    val parsed = state.parsed
                    var amountText by remember(state) {
                        mutableStateOf(parsed.amountCents?.let { MoneyFormatter.centsToDecimalInput(it) }.orEmpty())
                    }
                    var merchant by remember(state) { mutableStateOf(parsed.merchant) }
                    var category by remember(state) { mutableStateOf(parsed.suggestedCategory) }
                    var type by remember(state) { mutableStateOf(parsed.type) }
                    var paymentMethod by remember(state) {
                        mutableStateOf(parsed.paymentMethod.ifBlank { "现金" })
                    }
                    var dateTimeText by remember(state) {
                        mutableStateOf(
                            parsed.timestampMillis?.let { MalaysiaTime.formatFullDateTime(it) }
                                ?: MalaysiaTime.formatFullDateTime(MalaysiaTime.nowMillis())
                        )
                    }
                    var transactionRef by remember(state) {
                        mutableStateOf(parsed.transactionRef.orEmpty())
                    }
                    var note by remember(state) { mutableStateOf(parsed.note) }
                    var validationError by remember { mutableStateOf<String?>(null) }

                    ReceiptImagePreview(
                        uriString = state.imageUri,
                        modifier = Modifier.heightIn(max = 200.dp)
                    )

                    if (state.missingApiKey) {
                        Surface(
                            color = PendingContainer,
                            shape = AppCorners.ControlShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("receipt_missing_api_key_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = strings.missingApiKeyReceiptNotice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PendingAmber
                                )
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenApiKeySettings()
                                    },
                                    shape = AppCorners.ControlShape,
                                    modifier = Modifier.testTag("receipt_go_configure_api_key")
                                ) {
                                    Text(strings.configureApiKeyNowBtn)
                                }
                            }
                        }
                    } else if (state.errorNotice != null) {
                        Surface(
                            color = PendingContainer,
                            shape = AppCorners.ControlShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.errorNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = PendingAmber,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else if (parsed.unclearFields.isNotEmpty()) {
                        Surface(
                            color = PendingContainer,
                            shape = AppCorners.ControlShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = PendingAmber, modifier = Modifier.size(18.dp))
                                Text(
                                    text = strings.receiptUnclearBanner(parsed.unclearFields.joinToString(", ")),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PendingAmber
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TransactionType.entries.forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                shape = AppCorners.ControlShape,
                                label = { Text(strings.typeLabel(t)) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            validationError = null
                        },
                        label = { Text(strings.receiptPaidAmountLabel(parsed.currency)) },
                        placeholder = { Text(strings.receiptAmountPlaceholder) },
                        prefix = { Text("RM ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = AppCorners.ControlShape,
                        isError = validationError != null || amountText.isBlank(),
                        supportingText = {
                            val msg = validationError ?: if (amountText.isBlank()) strings.receiptAmountUnclearHint else null
                            if (msg != null) Text(msg)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receipt_amount_input")
                    )

                    OutlinedTextField(
                        value = merchant,
                        onValueChange = { merchant = it },
                        label = { Text(strings.receiptMerchantLabel) },
                        placeholder = { Text(strings.receiptMerchantPlaceholder) },
                        singleLine = true,
                        shape = AppCorners.ControlShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receipt_merchant_input")
                    )

                    Text(strings.categoryLabel, style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CategoryCatalog.allCategories.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                shape = AppCorners.ControlShape,
                                label = { Text(strings.categoryLabel(cat)) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = dateTimeText,
                        onValueChange = { dateTimeText = it },
                        label = { Text(strings.receiptDateTimeLabel) },
                        placeholder = { Text("YYYY-MM-DD HH:mm") },
                        singleLine = true,
                        shape = AppCorners.ControlShape,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(strings.paymentMethodLabel, style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentMethodCatalog.methods.take(6).forEach { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                shape = AppCorners.ControlShape,
                                label = { Text(strings.paymentMethodLabel(method)) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = transactionRef,
                        onValueChange = { transactionRef = it },
                        label = { Text(strings.receiptRefLabel) },
                        singleLine = true,
                        shape = AppCorners.ControlShape,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(strings.noteOptionalLabel) },
                        singleLine = true,
                        shape = AppCorners.ControlShape,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val cents = MoneyFormatter.parseInputToCents(amountText)
                            if (cents == null || cents <= 0L) {
                                validationError = strings.receiptAmountRequiredError
                                return@Button
                            }
                            val ts = MalaysiaTime.parseDateTimeOrNull(dateTimeText) ?: MalaysiaTime.nowMillis()
                            onSaveReview(
                                cents,
                                merchant.trim().ifBlank { category },
                                category,
                                type,
                                paymentMethod,
                                ts,
                                transactionRef.trim().takeIf { it.isNotBlank() },
                                state.imageUri,
                                note
                            )
                        },
                        shape = AppCorners.ControlShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("receipt_save_button")
                    ) {
                        Text(strings.receiptSaveBtn)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PendingReviewSheet(
    pendingTransactions: List<TransactionEntity>,
    focusedTransactionId: Long? = null,
    onShowAllPending: () -> Unit = {},
    transparencyPercent: Int = 35,
    onConfirmPending: (
        entity: TransactionEntity,
        amountCents: Long,
        merchant: String,
        category: String,
        type: TransactionType,
        paymentMethod: String
    ) -> Unit,
    onDeletePending: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val displayedTransactions = remember(pendingTransactions, focusedTransactionId) {
        if (focusedTransactionId != null) {
            val focused = pendingTransactions.firstOrNull { it.id == focusedTransactionId }
            if (focused != null) listOf(focused) else pendingTransactions
        } else {
            pendingTransactions
        }
    }
    val showingFocusedOnly = focusedTransactionId != null &&
        displayedTransactions.size == 1 &&
        pendingTransactions.size > 1

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetTopShape,
        containerColor = glassSheetContainerColor(transparencyPercent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    strings.pendingSheetTitle(pendingTransactions.size),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                if (showingFocusedOnly) {
                    TextButton(onClick = onShowAllPending) {
                        Text(strings.pendingNotification.showAllPendingBtn(pendingTransactions.size))
                    }
                }
            }
            Text(
                strings.pendingSheetSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (displayedTransactions.isEmpty()) {
                Text(strings.pendingSheetEmpty, style = MaterialTheme.typography.bodyMedium)
            } else {
                displayedTransactions.forEach { tx ->
                    var amountText by remember(tx.id) {
                        mutableStateOf(
                            if (tx.amountCents > 0L) MoneyFormatter.centsToDecimalInput(tx.amountCents) else ""
                        )
                    }
                    var merchant by remember(tx.id) { mutableStateOf(tx.merchant) }
                    var category by remember(tx.id) { mutableStateOf(tx.category) }
                    var type by remember(tx.id) { mutableStateOf(tx.type) }
                    var error by remember(tx.id) { mutableStateOf<String?>(null) }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        shape = AppCorners.CardShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SourceTagChip(source = tx.source, hasReceipt = !tx.receiptImageUri.isNullOrBlank())
                                Text(
                                    MalaysiaTime.formatShortDateTime(tx.timestampMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            tx.needsReviewReason?.let { reason ->
                                Text(
                                    text = "${strings.pendingReasonPrefix}$reason",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PendingAmber
                                )
                            }

                            if (tx.note.isNotBlank()) {
                                Text(
                                    text = "${strings.pendingNotePrefix}${tx.note}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TransactionType.entries.forEach { t ->
                                    FilterChip(
                                        selected = type == t,
                                        onClick = { type = t },
                                        shape = AppCorners.ControlShape,
                                        label = { Text(strings.typeLabel(t)) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = amountText,
                                onValueChange = {
                                    amountText = it
                                    error = null
                                },
                                label = { Text(strings.amountRmLabel) },
                                prefix = { Text("RM ") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = AppCorners.ControlShape,
                                isError = error != null,
                                supportingText = error?.let { { Text(it) } },
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = merchant,
                                onValueChange = { merchant = it },
                                label = { Text(strings.pendingMerchantLabel) },
                                singleLine = true,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier.fillMaxWidth()
                            )

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CategoryCatalog.allCategories.take(8).forEach { cat ->
                                    FilterChip(
                                        selected = category == cat,
                                        onClick = { category = cat },
                                        shape = AppCorners.ControlShape,
                                        label = { Text(strings.categoryLabel(cat)) }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onDeletePending(tx.id) },
                                    shape = AppCorners.ControlShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text(strings.pendingIgnoreDeleteBtn)
                                }
                                Button(
                                    onClick = {
                                        val cents = MoneyFormatter.parseInputToCents(amountText)
                                        if (cents == null || cents <= 0L) {
                                            error = strings.amountErrorInvalid
                                            return@Button
                                        }
                                        onConfirmPending(tx, cents, merchant, category, type, tx.paymentMethod)
                                    },
                                    shape = AppCorners.ControlShape,
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .height(48.dp)
                                ) {
                                    Text(strings.pendingConfirmBtn)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditSheet(
    transaction: TransactionEntity,
    transparencyPercent: Int = 35,
    onUpdate: (TransactionEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember(transaction) { mutableStateOf(transaction.type) }
    var status by remember(transaction) { mutableStateOf(transaction.status) }
    var amountText by remember(transaction) {
        mutableStateOf(MoneyFormatter.centsToDecimalInput(transaction.amountCents))
    }
    var merchant by remember(transaction) { mutableStateOf(transaction.merchant) }
    var category by remember(transaction) { mutableStateOf(transaction.category) }
    var paymentMethod by remember(transaction) { mutableStateOf(transaction.paymentMethod) }
    var dateTimeText by remember(transaction) {
        mutableStateOf(MalaysiaTime.formatFullDateTime(transaction.timestampMillis))
    }
    var note by remember(transaction) { mutableStateOf(transaction.note) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = AppCorners.HeroShape,
            containerColor = glassSheetContainerColor(transparencyPercent),
            title = { Text(strings.deleteDialogTitle) },
            text = { Text(strings.deleteDialogBody(transaction.merchant)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(transaction.id)
                        onDismiss()
                    }
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetTopShape,
        containerColor = glassSheetContainerColor(transparencyPercent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.editSheetTitle, style = MaterialTheme.typography.headlineSmall)
                SourceTagChip(
                    source = transaction.source,
                    hasReceipt = !transaction.receiptImageUri.isNullOrBlank()
                )
            }

            if (!transaction.receiptImageUri.isNullOrBlank()) {
                ReceiptImagePreview(
                    uriString = transaction.receiptImageUri,
                    modifier = Modifier.heightIn(max = 220.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = type == t,
                        onClick = { type = t },
                        shape = AppCorners.ControlShape,
                        label = { Text(strings.typeLabel(t)) }
                    )
                }
                FilterChip(
                    selected = status == TransactionStatus.POSTED,
                    onClick = {
                        status = if (status == TransactionStatus.POSTED) {
                            TransactionStatus.PENDING
                        } else {
                            TransactionStatus.POSTED
                        }
                    },
                    shape = AppCorners.ControlShape,
                    label = { Text(strings.statusLabel(status)) }
                )
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    errorMsg = null
                },
                label = { Text(strings.amountRmLabel) },
                prefix = { Text("RM ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = AppCorners.ControlShape,
                isError = errorMsg != null,
                supportingText = errorMsg?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text(strings.editMerchantLabel) },
                singleLine = true,
                shape = AppCorners.ControlShape,
                modifier = Modifier.fillMaxWidth()
            )

            Text(strings.categoryLabel, style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CategoryCatalog.allCategories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        shape = AppCorners.ControlShape,
                        label = { Text(strings.categoryLabel(cat)) }
                    )
                }
            }

            OutlinedTextField(
                value = paymentMethod,
                onValueChange = { paymentMethod = it },
                label = { Text(strings.paymentMethodLabel) },
                singleLine = true,
                shape = AppCorners.ControlShape,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = dateTimeText,
                onValueChange = { dateTimeText = it },
                label = { Text(strings.receiptDateTimeLabel) },
                singleLine = true,
                shape = AppCorners.ControlShape,
                modifier = Modifier.fillMaxWidth()
            )

            if (!transaction.transactionRef.isNullOrBlank()) {
                Text(
                    text = "${strings.editRefPrefix}${transaction.transactionRef}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.editNoteLabel) },
                shape = AppCorners.ControlShape,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    shape = AppCorners.ControlShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = strings.delete)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.delete)
                }

                Button(
                    onClick = {
                        val cents = MoneyFormatter.parseInputToCents(amountText)
                        if (cents == null || cents <= 0L) {
                            errorMsg = strings.amountErrorInvalid
                            return@Button
                        }
                        val ts = MalaysiaTime.parseDateTimeOrNull(dateTimeText) ?: transaction.timestampMillis
                        onUpdate(
                            transaction.copy(
                                type = type,
                                status = status,
                                amountCents = cents,
                                merchant = merchant.trim().ifBlank { category },
                                category = category,
                                paymentMethod = paymentMethod.trim().ifBlank { "其他" },
                                timestampMillis = ts,
                                note = note.trim(),
                                isAmountUnclear = false,
                                needsReviewReason = if (status == TransactionStatus.POSTED) null else transaction.needsReviewReason
                            )
                        )
                        onDismiss()
                    },
                    shape = AppCorners.ControlShape,
                    modifier = Modifier
                        .weight(1.5f)
                        .height(48.dp)
                ) {
                    Text(strings.editSaveBtn)
                }
            }
        }
    }
}
