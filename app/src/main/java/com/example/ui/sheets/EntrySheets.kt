package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TransactionEntity
import com.example.domain.CategoryCatalog
import com.example.domain.CurrencyCatalog
import com.example.domain.LedgerTime
import com.example.domain.MoneyFormatter
import com.example.domain.ParsedSentenceItem
import com.example.domain.PaymentMethodCatalog
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.domain.CanonicalReasons
import com.example.domain.WalletTransfers
import com.example.ui.ReceiptScanState
import com.example.ui.SentenceParseState
import com.example.ui.components.ReceiptImagePreview
import com.example.ui.components.SourceTagChip
import com.example.ui.i18n.LocalAppRes
import com.example.ui.i18n.LocalDisplayConfig
import com.example.ui.theme.AppCorners
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MonoAmountFontFamily

private val SheetTopShape = RoundedCornerShape(topStart = AppCorners.Hero, topEnd = AppCorners.Hero)

@Composable
private fun CurrencyPickerDialog(
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    var query by remember { mutableStateOf("") }
    val currencies = remember(config.languageLocale, config.regionLocale) {
        CurrencyCatalog.availableCurrencies(config.languageLocale, config.regionLocale)
    }
    val filtered = remember(currencies, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) currencies
        else currencies.filter {
            it.code.lowercase().contains(q) ||
                it.displayName.lowercase().contains(q) ||
                it.symbol.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppCorners.HeroShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(appRes.str(R.string.currency_subpage_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(appRes.str(R.string.currency_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = appRes.str(R.string.search_desc)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = appRes.str(R.string.clear_search_desc))
                            }
                        }
                    },
                    singleLine = true,
                    shape = AppCorners.ControlShape,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.code }) { item ->
                        val selected = item.code == CurrencyCatalog.normalizeCode(selectedCode)
                        Surface(
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = AppCorners.ControlShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(AppCorners.ControlShape)
                                .clickable {
                                    onSelect(item.code)
                                    onDismiss()
                                }
                                .testTag("sheet_currency_option_${item.code}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.code} · ${item.displayName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Text(
                                        text = "${item.symbol} · ${
                                            appRes.plurals(
                                                R.plurals.currency_decimal_digits,
                                                item.fractionDigits,
                                                item.fractionDigits
                                            )
                                        }",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(appRes.str(R.string.cancel))
            }
        }
    )
}

@Composable
fun ScanSourceChooserDialog(
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    val appRes = LocalAppRes.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppCorners.HeroShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(appRes.str(R.string.scan_receipt_btn)) },
        text = { Text(appRes.str(R.string.scan_chooser_desc)) },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onTakePhoto()
                },
                shape = AppCorners.ControlShape,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(appRes.str(R.string.scan_chooser_camera))
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onPickGallery()
                },
                shape = AppCorners.ControlShape,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(appRes.str(R.string.scan_chooser_gallery))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManualEntrySheet(
    onSave: (
        type: TransactionType,
        amountCents: Long,
        currency: String,
        merchant: String,
        category: String,
        paymentMethod: String,
        timestampMillis: Long,
        note: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var selectedCurrency by remember(config.defaultCurrency) { mutableStateOf(config.defaultCurrency) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("餐饮") }
    var merchant by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("现金") }
    var dateText by remember(config.zoneId) { mutableStateOf(LedgerTime.today(config.zoneId).toString()) }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val categoriesForType = when (type) {
        TransactionType.EXPENSE -> CategoryCatalog.expenseCategories
        TransactionType.INCOME -> CategoryCatalog.incomeCategories
        TransactionType.TRANSFER -> CategoryCatalog.transferCategories
    }
    val currencyInfo = remember(selectedCurrency, config.languageLocale, config.regionLocale) {
        CurrencyCatalog.infoFor(selectedCurrency, config.languageLocale, config.regionLocale)
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            selectedCode = selectedCurrency,
            onSelect = { selectedCurrency = it },
            onDismiss = { showCurrencyPicker = false }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetTopShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(appRes.str(R.string.manual_entry_btn), style = MaterialTheme.typography.headlineSmall)
            Text(
                appRes.str(R.string.manual_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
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
                        label = { Text(appRes.typeLabel(t)) },
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                    )
                }
            }

            // Currency selector chip
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = AppCorners.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(AppCorners.ControlShape)
                    .clickable { showCurrencyPicker = true }
                    .testTag("manual_currency_picker")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Filled.AttachMoney,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${appRes.str(R.string.currency_label)}: ${currencyInfo.code} · ${currencyInfo.displayName}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = AppCorners.BadgeShape
                    ) {
                        Text(
                            text = currencyInfo.symbol,
                            fontFamily = MonoAmountFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    errorMsg = null
                },
                label = { Text(appRes.str(R.string.amount_currency_label, selectedCurrency)) },
                placeholder = {
                    Text(
                        appRes.str(
                            R.string.amount_example_hint,
                            MoneyFormatter.samplePlaceholder(selectedCurrency, config.regionLocale)
                        )
                    )
                },
                prefix = { Text("${currencyInfo.symbol} ") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (currencyInfo.fractionDigits == 0) KeyboardType.Number else KeyboardType.Decimal
                ),
                singleLine = true,
                shape = AppCorners.ControlShape,
                isError = errorMsg != null,
                supportingText = errorMsg?.let { { Text(it) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_amount_input")
            )

            Text(appRes.str(R.string.category_label), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categoriesForType.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        shape = AppCorners.ControlShape,
                        label = { Text(appRes.categoryLabel(cat)) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("manual_category_$cat")
                    )
                }
            }

            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text(appRes.str(R.string.merchant_optional_label)) },
                placeholder = { Text(appRes.str(R.string.merchant_optional_placeholder)) },
                singleLine = true,
                shape = AppCorners.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_merchant_input")
            )

            Text(appRes.str(R.string.payment_method_label), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("现金", "Touch 'n Go eWallet", "Maybank MAE", "GrabPay", "银行卡").forEach { method ->
                    FilterChip(
                        selected = paymentMethod == method,
                        onClick = { paymentMethod = method },
                        shape = AppCorners.ControlShape,
                        label = { Text(appRes.paymentMethodLabel(method)) },
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                    )
                }
            }

            OutlinedTextField(
                value = dateText,
                onValueChange = { dateText = it },
                label = { Text(appRes.str(R.string.date_label, LedgerTime.today(config.zoneId).toString())) },
                singleLine = true,
                shape = AppCorners.ControlShape,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(appRes.str(R.string.note_optional_label)) },
                singleLine = true,
                shape = AppCorners.ControlShape,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val minor = MoneyFormatter.parseInputToMinorUnits(amountText, selectedCurrency, config.regionLocale)
                    if (minor == null || minor <= 0L) {
                        errorMsg = appRes.str(R.string.amount_error_invalid)
                        return@Button
                    }
                    val parsedDate = LedgerTime.parseDateOrNull(dateText, config.regionLocale)
                        ?: LedgerTime.today(config.zoneId)
                    val nowLocal = LedgerTime.toLocalDateTime(LedgerTime.nowMillis(), config.zoneId).toLocalTime()
                    val ts = parsedDate.atTime(nowLocal).atZone(config.zoneId).toInstant().toEpochMilli()
                    onSave(type, minor, selectedCurrency, merchant, category, paymentMethod, ts, note)
                    onDismiss()
                },
                shape = AppCorners.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("manual_save_button")
            ) {
                Text(appRes.str(R.string.save_bill_btn))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SentenceEntrySheet(
    sentenceState: SentenceParseState,
    onParseSentence: (String) -> Unit,
    onConfirmItems: (List<ParsedSentenceItem>) -> Unit,
    onOpenApiKeySettings: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    val financeColors = LocalFinanceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var inputText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetTopShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(appRes.str(R.string.sentence_entry_btn), style = MaterialTheme.typography.headlineSmall)
            Text(
                appRes.str(R.string.sentence_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                label = { Text(appRes.str(R.string.sentence_input_label)) },
                placeholder = { Text(appRes.str(R.string.sentence_placeholder)) },
                minLines = 2,
                shape = AppCorners.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sentence_input")
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val example = appRes.str(R.string.sentence_example_text)
                FilterChip(
                    selected = false,
                    onClick = { inputText = example },
                    shape = AppCorners.ControlShape,
                    label = { Text(appRes.str(R.string.sentence_fill_example, example)) },
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                )
            }

            Button(
                onClick = { onParseSentence(inputText) },
                enabled = inputText.isNotBlank() && sentenceState !is SentenceParseState.Parsing,
                shape = AppCorners.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("sentence_parse_button")
            ) {
                if (sentenceState is SentenceParseState.Parsing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(appRes.str(R.string.sentence_parsing_btn))
                } else {
                    Text(appRes.str(R.string.sentence_parse_btn))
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
                            color = financeColors.pendingContainer,
                            shape = AppCorners.ControlShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = appRes.str(R.string.missing_api_key_sentence_notice),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = financeColors.onPendingContainer
                                )
                                TextButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenApiKeySettings()
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text(appRes.str(R.string.configure_api_key_now_btn))
                                }
                            }
                        }
                    } else {
                        sentenceState.notice?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelSmall,
                                color = financeColors.pending
                            )
                        }
                    }
                    Text(
                        appRes.plurals(R.plurals.sentence_draft_title, editableItems.size, editableItems.size),
                        style = MaterialTheme.typography.titleSmall
                    )

                    editableItems.forEachIndexed { index, item ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                        text = "${appRes.str(R.string.sentence_item_index, index + 1)} · ${
                                            appRes.categoryLabel(item.category)
                                        } · ${appRes.paymentMethodLabel(item.paymentMethod)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { editableItems.removeAt(index) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = appRes.str(R.string.sentence_remove_item_desc),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(item.merchant, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    Text(
                                        MoneyFormatter.format(item.amountCents, item.currency, config.regionLocale),
                                        fontFamily = MonoAmountFontFamily,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                Text(
                                    "${appRes.str(R.string.sentence_date_prefix)}${
                                        LedgerTime.formatDate(item.timestampMillis, config.zoneId, config.regionLocale)
                                    }",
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
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("sentence_confirm_save_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(appRes.plurals(R.plurals.sentence_confirm_all_btn, editableItems.size, editableItems.size))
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
    onSaveReview: (
        amountCents: Long,
        currency: String,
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
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    val financeColors = LocalFinanceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetTopShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(appRes.str(R.string.receipt_sheet_title), style = MaterialTheme.typography.headlineSmall)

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
                        Text(appRes.str(R.string.receipt_recognizing))
                    }
                }
                is ReceiptScanState.Review -> {
                    val parsed = state.parsed
                    var currency by remember(state) {
                        mutableStateOf(CurrencyCatalog.normalizeCode(parsed.currency))
                    }
                    var showCurrencyPicker by remember { mutableStateOf(false) }
                    var amountText by remember(state) {
                        mutableStateOf(
                            parsed.amountCents?.let {
                                MoneyFormatter.minorUnitsToDecimalInput(it, parsed.currency)
                            }.orEmpty()
                        )
                    }
                    var merchant by remember(state) { mutableStateOf(parsed.merchant) }
                    var category by remember(state) { mutableStateOf(parsed.suggestedCategory) }
                    var type by remember(state) { mutableStateOf(parsed.type) }
                    var paymentMethod by remember(state) {
                        mutableStateOf(parsed.paymentMethod.ifBlank { "现金" })
                    }
                    var dateTimeText by remember(state) {
                        val ts = parsed.timestampMillis ?: LedgerTime.nowMillis()
                        mutableStateOf(
                            LedgerTime.formatFullDateTime(
                                ts,
                                config.zoneId,
                                config.regionLocale,
                                config.use24Hour
                            )
                        )
                    }
                    var transactionRef by remember(state) {
                        mutableStateOf(parsed.transactionRef.orEmpty())
                    }
                    var note by remember(state) { mutableStateOf(parsed.note) }
                    var validationError by remember { mutableStateOf<String?>(null) }

                    val currencyInfo = remember(currency, config.languageLocale, config.regionLocale) {
                        CurrencyCatalog.infoFor(currency, config.languageLocale, config.regionLocale)
                    }

                    if (showCurrencyPicker) {
                        CurrencyPickerDialog(
                            selectedCode = currency,
                            onSelect = { currency = it },
                            onDismiss = { showCurrencyPicker = false }
                        )
                    }

                    ReceiptImagePreview(
                        uriString = state.imageUri,
                        modifier = Modifier.heightIn(max = 200.dp)
                    )

                    if (state.missingApiKey) {
                        Surface(
                            color = financeColors.pendingContainer,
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
                                    text = appRes.str(R.string.missing_api_key_receipt_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = financeColors.onPendingContainer
                                )
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenApiKeySettings()
                                    },
                                    shape = AppCorners.ControlShape,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("receipt_go_configure_api_key")
                                ) {
                                    Text(appRes.str(R.string.configure_api_key_now_btn))
                                }
                            }
                        }
                    } else if (state.errorNotice != null) {
                        Surface(
                            color = financeColors.pendingContainer,
                            shape = AppCorners.ControlShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.errorNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = financeColors.onPendingContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else if (parsed.unclearFields.isNotEmpty()) {
                        val localizedFields = parsed.unclearFields.joinToString(", ") {
                            appRes.unclearFieldLabel(it)
                        }
                        Surface(
                            color = financeColors.pendingContainer,
                            shape = AppCorners.ControlShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Filled.WarningAmber,
                                    contentDescription = null,
                                    tint = financeColors.pending,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = appRes.str(R.string.receipt_unclear_banner, localizedFields),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = financeColors.onPendingContainer
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TransactionType.entries.forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                shape = AppCorners.ControlShape,
                                label = { Text(appRes.typeLabel(t)) },
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                            )
                        }
                        FilterChip(
                            selected = true,
                            onClick = { showCurrencyPicker = true },
                            shape = AppCorners.ControlShape,
                            label = { Text("${currencyInfo.code} (${currencyInfo.symbol})") },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("receipt_currency_picker")
                        )
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            validationError = null
                        },
                        label = { Text(appRes.str(R.string.receipt_paid_amount_label, currency)) },
                        placeholder = { Text(appRes.str(R.string.receipt_amount_placeholder)) },
                        prefix = { Text("${currencyInfo.symbol} ") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (currencyInfo.fractionDigits == 0) KeyboardType.Number else KeyboardType.Decimal
                        ),
                        singleLine = true,
                        shape = AppCorners.ControlShape,
                        isError = validationError != null || amountText.isBlank(),
                        supportingText = {
                            val msg = validationError
                                ?: if (amountText.isBlank()) appRes.str(R.string.receipt_amount_unclear_hint) else null
                            if (msg != null) Text(msg)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receipt_amount_input")
                    )

                    OutlinedTextField(
                        value = merchant,
                        onValueChange = { merchant = it },
                        label = { Text(appRes.str(R.string.receipt_merchant_label)) },
                        placeholder = { Text(appRes.str(R.string.receipt_merchant_placeholder)) },
                        singleLine = true,
                        shape = AppCorners.ControlShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receipt_merchant_input")
                    )

                    Text(appRes.str(R.string.category_label), style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CategoryCatalog.allCategories.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                shape = AppCorners.ControlShape,
                                label = { Text(appRes.categoryLabel(cat)) },
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = dateTimeText,
                        onValueChange = { dateTimeText = it },
                        label = { Text(appRes.str(R.string.receipt_date_time_label, config.zoneId.id)) },
                        placeholder = { Text("YYYY-MM-DD HH:mm") },
                        singleLine = true,
                        shape = AppCorners.ControlShape,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(appRes.str(R.string.payment_method_label), style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentMethodCatalog.methods.take(6).forEach { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                shape = AppCorners.ControlShape,
                                label = { Text(appRes.paymentMethodLabel(method)) },
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = transactionRef,
                        onValueChange = { transactionRef = it },
                        label = { Text(appRes.str(R.string.receipt_ref_label)) },
                        singleLine = true,
                        shape = AppCorners.ControlShape,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(appRes.str(R.string.note_optional_label)) },
                        singleLine = true,
                        shape = AppCorners.ControlShape,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val minor = MoneyFormatter.parseInputToMinorUnits(amountText, currency, config.regionLocale)
                            if (minor == null || minor <= 0L) {
                                validationError = appRes.str(R.string.receipt_amount_required_error)
                                return@Button
                            }
                            val ts = LedgerTime.parseDateTimeOrNull(dateTimeText, config.zoneId, config.regionLocale)
                                ?: LedgerTime.nowMillis()
                            onSaveReview(
                                minor,
                                currency,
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
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("receipt_save_button")
                    ) {
                        Text(appRes.str(R.string.receipt_save_btn))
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
    allTransactions: List<TransactionEntity>,
    onConfirmWalletTransfer: (Long, Long) -> Unit,
    focusedTransactionId: Long? = null,
    onShowAllPending: () -> Unit = {},
    onConfirmPending: (
        entity: TransactionEntity,
        amountCents: Long,
        merchant: String,
        category: String,
        type: TransactionType,
        paymentMethod: String
    ) -> Unit,
    onBlockPending: (TransactionEntity) -> Unit = {},
    onDeletePending: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    val financeColors = LocalFinanceColors.current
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
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    appRes.plurals(R.plurals.pending_sheet_title, pendingTransactions.size, pendingTransactions.size),
                    style = MaterialTheme.typography.headlineSmall
                )
                if (showingFocusedOnly) {
                    TextButton(
                        onClick = onShowAllPending,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            appRes.plurals(
                                R.plurals.show_all_pending_btn,
                                pendingTransactions.size,
                                pendingTransactions.size
                            )
                        )
                    }
                }
            }
            Text(
                appRes.str(R.string.pending_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (displayedTransactions.isEmpty()) {
                Text(appRes.str(R.string.pending_sheet_empty), style = MaterialTheme.typography.bodyMedium)
            } else {
                displayedTransactions.forEach { tx ->
                    val txCurrency = CurrencyCatalog.normalizeCode(tx.currency)
                    val txCurrencyInfo = CurrencyCatalog.infoFor(txCurrency, config.languageLocale, config.regionLocale)
                    var amountText by remember(tx.id) {
                        mutableStateOf(
                            if (tx.amountCents > 0L) {
                                MoneyFormatter.minorUnitsToDecimalInput(tx.amountCents, txCurrency)
                            } else {
                                ""
                            }
                        )
                    }
                    var merchant by remember(tx.id) { mutableStateOf(tx.merchant) }
                    var category by remember(tx.id) { mutableStateOf(tx.category) }
                    var type by remember(tx.id) { mutableStateOf(tx.type) }
                    var error by remember(tx.id) { mutableStateOf<String?>(null) }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = AppCorners.CardShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SourceTagChip(source = tx.source, hasReceipt = !tx.receiptImageUri.isNullOrBlank())
                                Text(
                                    LedgerTime.formatShortDateTime(
                                        tx.timestampMillis,
                                        config.zoneId,
                                        config.regionLocale,
                                        config.use24Hour
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            tx.needsReviewReason?.let { reason ->
                                Text(
                                    text = "${appRes.str(R.string.pending_reason_prefix)}${appRes.reviewReasonLabel(reason)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = financeColors.pending
                                )
                            }

                            if (tx.needsReviewReason == CanonicalReasons.WALLET_TRANSFER_REVIEW) {
                                WalletTransfers.candidatesFor(tx, allTransactions).forEach { peer ->
                                    OutlinedButton(onClick = { onConfirmWalletTransfer(tx.id, peer.id) }) {
                                        Text(
                                            appRes.str(
                                                R.string.wallet_transfer_merge,
                                                peer.merchant,
                                                LedgerTime.formatShortDateTime(peer.timestampMillis, config.zoneId, config.regionLocale, config.use24Hour),
                                                MoneyFormatter.format(peer.amountCents, peer.currency, config.regionLocale)
                                            )
                                        )
                                    }
                                }
                            }

                            if (tx.note.isNotBlank()) {
                                Text(
                                    text = "${appRes.str(R.string.pending_note_prefix)}${tx.note}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TransactionType.entries.forEach { t ->
                                    FilterChip(
                                        selected = type == t,
                                        onClick = { type = t },
                                        shape = AppCorners.ControlShape,
                                        label = { Text(appRes.typeLabel(t)) },
                                        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = amountText,
                                onValueChange = {
                                    amountText = it
                                    error = null
                                },
                                label = { Text(appRes.str(R.string.amount_currency_label, txCurrency)) },
                                prefix = { Text("${txCurrencyInfo.symbol} ") },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = if (txCurrencyInfo.fractionDigits == 0) KeyboardType.Number else KeyboardType.Decimal
                                ),
                                singleLine = true,
                                shape = AppCorners.ControlShape,
                                isError = error != null,
                                supportingText = error?.let { { Text(it) } },
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = merchant,
                                onValueChange = { merchant = it },
                                label = { Text(appRes.str(R.string.pending_merchant_label)) },
                                singleLine = true,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier.fillMaxWidth()
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CategoryCatalog.allCategories.take(8).forEach { cat ->
                                    FilterChip(
                                        selected = category == cat,
                                        onClick = { category = cat },
                                        shape = AppCorners.ControlShape,
                                        label = { Text(appRes.categoryLabel(cat)) },
                                        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                                    )
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (tx.source == RecordSource.NOTIFICATION) {
                                    OutlinedButton(
                                        onClick = { onBlockPending(tx) },
                                        shape = AppCorners.ControlShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        ),
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                        ),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("pending_block_btn_${tx.id}")
                                    ) {
                                        Text(appRes.str(R.string.pending_block_similar_btn))
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onDeletePending(tx.id) },
                                    shape = AppCorners.ControlShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("pending_delete_btn_${tx.id}")
                                ) {
                                    Text(appRes.str(R.string.pending_ignore_delete_btn))
                                }
                                Button(
                                    onClick = {
                                        val minor = MoneyFormatter.parseInputToMinorUnits(
                                            amountText,
                                            txCurrency,
                                            config.regionLocale
                                        )
                                        if (minor == null || minor <= 0L) {
                                            error = appRes.str(R.string.amount_error_invalid)
                                            return@Button
                                        }
                                        onConfirmPending(tx, minor, merchant, category, type, tx.paymentMethod)
                                    },
                                    shape = AppCorners.ControlShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("pending_confirm_btn_${tx.id}")
                                ) {
                                    Text(
                                        appRes.str(
                                            if (tx.needsReviewReason == CanonicalReasons.WALLET_TRANSFER_REVIEW) {
                                                R.string.wallet_transfer_post_separately
                                            } else {
                                                R.string.pending_confirm_btn
                                            }
                                        )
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditSheet(
    transaction: TransactionEntity,
    onUpdate: (TransactionEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember(transaction) { mutableStateOf(transaction.type) }
    var status by remember(transaction) { mutableStateOf(transaction.status) }
    var currency by remember(transaction) { mutableStateOf(CurrencyCatalog.normalizeCode(transaction.currency)) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var amountText by remember(transaction) {
        mutableStateOf(MoneyFormatter.minorUnitsToDecimalInput(transaction.amountCents, transaction.currency))
    }
    var merchant by remember(transaction) { mutableStateOf(transaction.merchant) }
    var category by remember(transaction) { mutableStateOf(transaction.category) }
    var paymentMethod by remember(transaction) { mutableStateOf(transaction.paymentMethod) }
    var dateTimeText by remember(transaction) {
        mutableStateOf(
            LedgerTime.formatFullDateTime(
                transaction.timestampMillis,
                config.zoneId,
                config.regionLocale,
                config.use24Hour
            )
        )
    }
    var note by remember(transaction) { mutableStateOf(transaction.note) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val currencyInfo = remember(currency, config.languageLocale, config.regionLocale) {
        CurrencyCatalog.infoFor(currency, config.languageLocale, config.regionLocale)
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            selectedCode = currency,
            onSelect = { currency = it },
            onDismiss = { showCurrencyPicker = false }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = AppCorners.HeroShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(appRes.str(R.string.delete_dialog_title)) },
            text = { Text(appRes.str(R.string.delete_dialog_body, transaction.merchant)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(transaction.id)
                        onDismiss()
                    }
                ) {
                    Text(appRes.str(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(appRes.str(R.string.cancel))
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetTopShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(appRes.str(R.string.edit_sheet_title), style = MaterialTheme.typography.headlineSmall)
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

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = type == t,
                        onClick = { type = t },
                        shape = AppCorners.ControlShape,
                        label = { Text(appRes.typeLabel(t)) },
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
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
                    label = { Text(appRes.statusLabel(status)) },
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                )
                FilterChip(
                    selected = true,
                    onClick = { showCurrencyPicker = true },
                    shape = AppCorners.ControlShape,
                    label = { Text("${currencyInfo.code} (${currencyInfo.symbol})") },
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                )
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    errorMsg = null
                },
                label = { Text(appRes.str(R.string.amount_currency_label, currency)) },
                prefix = { Text("${currencyInfo.symbol} ") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (currencyInfo.fractionDigits == 0) KeyboardType.Number else KeyboardType.Decimal
                ),
                singleLine = true,
                shape = AppCorners.ControlShape,
                isError = errorMsg != null,
                supportingText = errorMsg?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text(appRes.str(R.string.edit_merchant_label)) },
                singleLine = true,
                shape = AppCorners.ControlShape,
                modifier = Modifier.fillMaxWidth()
            )

            Text(appRes.str(R.string.category_label), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CategoryCatalog.allCategories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        shape = AppCorners.ControlShape,
                        label = { Text(appRes.categoryLabel(cat)) },
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                    )
                }
            }

            OutlinedTextField(
                value = paymentMethod,
                onValueChange = { paymentMethod = it },
                label = { Text(appRes.str(R.string.payment_method_label)) },
                singleLine = true,
                shape = AppCorners.ControlShape,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = dateTimeText,
                onValueChange = { dateTimeText = it },
                label = { Text(appRes.str(R.string.receipt_date_time_label, config.zoneId.id)) },
                singleLine = true,
                shape = AppCorners.ControlShape,
                modifier = Modifier.fillMaxWidth()
            )

            if (!transaction.transactionRef.isNullOrBlank()) {
                Text(
                    text = "${appRes.str(R.string.edit_ref_prefix)}${transaction.transactionRef}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(appRes.str(R.string.edit_note_label)) },
                shape = AppCorners.ControlShape,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = appRes.str(R.string.delete))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(appRes.str(R.string.delete))
                }

                Button(
                    onClick = {
                        val minor = MoneyFormatter.parseInputToMinorUnits(amountText, currency, config.regionLocale)
                        if (minor == null || minor <= 0L) {
                            errorMsg = appRes.str(R.string.amount_error_invalid)
                            return@Button
                        }
                        val ts = LedgerTime.parseDateTimeOrNull(dateTimeText, config.zoneId, config.regionLocale)
                            ?: transaction.timestampMillis
                        onUpdate(
                            transaction.copy(
                                type = type,
                                status = status,
                                amountCents = minor,
                                currency = currency,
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
                        .weight(1.4f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(appRes.str(R.string.edit_save_btn))
                }
            }
        }
    }
}
