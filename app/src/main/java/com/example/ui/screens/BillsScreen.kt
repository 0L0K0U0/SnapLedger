package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.TransactionEntity
import com.example.domain.MalaysiaTime
import com.example.domain.MoneyFormatter
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.ui.components.TransactionRowCard
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AppCorners
import java.time.LocalDate

private enum class BillFilter {
    ALL, EXPENSE, INCOME, TRANSFER, PENDING, NOTIFICATION, RECEIPT, MANUAL;

    fun localizedLabel(strings: AppStrings): String = when (this) {
        ALL -> strings.filterAll
        EXPENSE -> strings.filterExpense
        INCOME -> strings.filterIncome
        TRANSFER -> strings.filterTransfer
        PENDING -> strings.filterPending
        NOTIFICATION -> strings.filterNotification
        RECEIPT -> strings.filterReceipt
        MANUAL -> strings.filterManual
    }
}

@Composable
fun BillsScreen(
    transactions: List<TransactionEntity>,
    selectedDateFilter: LocalDate? = null,
    onClearDateFilter: () -> Unit = {},
    onTransactionClick: (TransactionEntity) -> Unit,
    onExportCsv: (List<TransactionEntity>) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(BillFilter.ALL) }

    val filtered = remember(transactions, searchQuery, selectedFilter, selectedDateFilter) {
        val q = searchQuery.trim().lowercase()
        transactions.filter { tx ->
            if (selectedDateFilter != null && MalaysiaTime.toLocalDate(tx.timestampMillis) != selectedDateFilter) {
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
                tx.note.lowercase().contains(q) ||
                (tx.transactionRef?.lowercase()?.contains(q) == true)
        }
    }

    val filteredPostedExpenseSum = remember(filtered) {
        filtered.filter { it.status == TransactionStatus.POSTED && it.type == TransactionType.EXPENSE }
            .sumOf { it.amountCents }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = strings.billsTitle, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = strings.billsSummary(filtered.size, MoneyFormatter.formatRm(filteredPostedExpenseSum)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedButton(
                    onClick = { onExportCsv(filtered) },
                    enabled = filtered.isNotEmpty(),
                    shape = AppCorners.ControlShape,
                    modifier = Modifier.testTag("export_csv_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = strings.exportCsv, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.exportCsv)
                }
            }

            if (selectedDateFilter != null) {
                Spacer(modifier = Modifier.height(6.dp))
                InputChip(
                    selected = true,
                    onClick = onClearDateFilter,
                    shape = AppCorners.ControlShape,
                    label = { Text("${strings.dateFilterPrefix}$selectedDateFilter") },
                    trailingIcon = {
                        Icon(Icons.Filled.Close, contentDescription = strings.clearDateFilterDesc, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("date_filter_chip")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.billsSearchPlaceholder) },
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
                        label = { Text(filter.localizedLabel(strings)) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        shape = AppCorners.CardShape
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(strings.billsEmptyTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                strings.billsEmptySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    contentPadding = PaddingValues(top = 4.dp, bottom = 108.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { tx ->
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
