package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TransactionEntity
import com.example.domain.CurrencyCatalog
import com.example.domain.LedgerTime
import com.example.domain.MoneyFormatter
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.ui.components.TransactionRowCard
import com.example.ui.i18n.AppResourceAccessor
import com.example.ui.i18n.LocalAppRes
import com.example.ui.i18n.LocalDisplayConfig
import com.example.ui.theme.AppCorners
import java.time.LocalDate

private enum class BillFilter {
    ALL, EXPENSE, INCOME, TRANSFER, PENDING, NOTIFICATION, RECEIPT, MANUAL;

    fun localizedLabel(appRes: AppResourceAccessor): String = when (this) {
        ALL -> appRes.str(R.string.filter_all)
        EXPENSE -> appRes.str(R.string.filter_expense)
        INCOME -> appRes.str(R.string.filter_income)
        TRANSFER -> appRes.str(R.string.filter_transfer)
        PENDING -> appRes.str(R.string.filter_pending)
        NOTIFICATION -> appRes.str(R.string.filter_notification)
        RECEIPT -> appRes.str(R.string.filter_receipt)
        MANUAL -> appRes.str(R.string.filter_manual)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BillsScreen(
    transactions: List<TransactionEntity>,
    selectedDateFilter: LocalDate? = null,
    onClearDateFilter: () -> Unit = {},
    onTransactionClick: (TransactionEntity) -> Unit,
    onExportCsv: (List<TransactionEntity>) -> Unit,
    modifier: Modifier = Modifier
) {
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(BillFilter.ALL) }

    val filtered = remember(transactions, searchQuery, selectedFilter, selectedDateFilter, config.zoneId) {
        val q = searchQuery.trim().lowercase()
        transactions.filter { tx ->
            if (selectedDateFilter != null &&
                LedgerTime.toLocalDate(tx.timestampMillis, config.zoneId) != selectedDateFilter
            ) {
                return@filter false
            }
            val filterMatch = when (selectedFilter) {
                BillFilter.ALL -> true
                BillFilter.EXPENSE -> tx.type == TransactionType.EXPENSE && tx.status == TransactionStatus.POSTED
                BillFilter.INCOME -> tx.type == TransactionType.INCOME && tx.status == TransactionStatus.POSTED
                BillFilter.TRANSFER -> tx.type == TransactionType.TRANSFER
                BillFilter.PENDING -> tx.status == TransactionStatus.PENDING
                BillFilter.NOTIFICATION -> tx.source == RecordSource.NOTIFICATION
                BillFilter.RECEIPT -> tx.source == RecordSource.RECEIPT || !tx.receiptImageUri.isNullOrBlank()
                BillFilter.MANUAL -> tx.source == RecordSource.MANUAL || tx.source == RecordSource.NATURAL_LANGUAGE
            }
            if (!filterMatch) return@filter false
            if (q.isEmpty()) return@filter true
            tx.merchant.lowercase().contains(q) ||
                tx.category.lowercase().contains(q) ||
                tx.paymentMethod.lowercase().contains(q) ||
                tx.currency.lowercase().contains(q) ||
                tx.note.lowercase().contains(q) ||
                (tx.transactionRef?.lowercase()?.contains(q) == true)
        }
    }

    val postedExpenseByCurrency = remember(filtered) {
        filtered.filter { it.status == TransactionStatus.POSTED && it.type == TransactionType.EXPENSE }
            .groupBy { CurrencyCatalog.normalizeCode(it.currency) }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }
    }
    val expenseSummaryText = remember(postedExpenseByCurrency, config.defaultCurrency, config.regionLocale) {
        if (postedExpenseByCurrency.isEmpty()) {
            MoneyFormatter.format(0L, config.defaultCurrency, config.regionLocale)
        } else {
            postedExpenseByCurrency.entries
                .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.key == config.defaultCurrency }.thenBy { it.key })
                .joinToString(" · ") { (cur, sum) ->
                    MoneyFormatter.format(sum, cur, config.regionLocale)
                }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.padding(end = 8.dp)) {
                    Text(text = appRes.str(R.string.bills_title), style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = appRes.plurals(
                            R.plurals.bills_summary_items,
                            filtered.size,
                            filtered.size,
                            expenseSummaryText
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedButton(
                    onClick = { onExportCsv(filtered) },
                    enabled = filtered.isNotEmpty(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = AppCorners.ControlShape,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("export_csv_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = appRes.str(R.string.export_csv), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(appRes.str(R.string.export_csv))
                }
            }

            if (selectedDateFilter != null) {
                Spacer(modifier = Modifier.height(8.dp))
                InputChip(
                    selected = true,
                    onClick = onClearDateFilter,
                    shape = AppCorners.ControlShape,
                    label = {
                        Text(
                            appRes.str(
                                R.string.date_filter_chip,
                                LedgerTime.formatLocalDate(selectedDateFilter, config.regionLocale)
                            )
                        )
                    },
                    trailingIcon = {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = appRes.str(R.string.clear_date_filter_desc),
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("date_filter_chip")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(appRes.str(R.string.bills_search_placeholder)) },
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
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bills_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(BillFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        shape = AppCorners.ControlShape,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedFilter == filter,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        ),
                        label = { Text(filter.localizedLabel(appRes)) },
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = AppCorners.CardShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = appRes.str(R.string.bills_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = appRes.str(R.string.bills_empty_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("bills_list"),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val groupedByDate = filtered.groupBy { tx ->
                        LedgerTime.toLocalDate(tx.timestampMillis, config.zoneId)
                    }
                    groupedByDate.forEach { (date, dayTransactions) ->
                        item(key = "date_header_$date") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = LedgerTime.formatLocalDate(date, config.regionLocale),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = AppCorners.BadgeShape
                                ) {
                                    Text(
                                        text = "${dayTransactions.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        items(dayTransactions, key = { it.id }) { tx ->
                            TransactionRowCard(
                                transaction = tx,
                                onClick = { onTransactionClick(tx) }
                            )
                        }
                    }
                }
            }
        }
    }
}
