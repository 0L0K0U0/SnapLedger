package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.TransactionEntity
import com.example.domain.MalaysiaTime
import com.example.domain.MoneyFormatter
import com.example.ui.CategoryBreakdownItem
import com.example.ui.MonthlySummary
import com.example.ui.QueryUiState
import com.example.ui.components.TransactionRowCard
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AppCorners
import com.example.ui.theme.MonoAmountFontFamily

private val chartPalette = listOf(
    Color(0xFF0F5C4D),
    Color(0xFFD99B26),
    Color(0xFF365E7D),
    Color(0xFFC95B45),
    Color(0xFF6B7F5E),
    Color(0xFF8C5A7C),
    Color(0xFF2B8A88),
    Color(0xFF7B7F85)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(
    summary: MonthlySummary,
    queryState: QueryUiState,
    onRunQuery: (String) -> Unit,
    onOpenApiKeySettings: () -> Unit = {},
    onTransactionClick: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val cardBorder = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    var queryInput by rememberSaveable { mutableStateOf("") }
    val samplePrompts = strings.nlSamplePrompts

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stats_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(strings.statsTitle, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        strings.statsSubtitle(MalaysiaTime.formatMonth(summary.yearMonth, strings.language)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Natural Language Query Card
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
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = strings.nlQueryHeader,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = queryInput,
                                onValueChange = { queryInput = it },
                                placeholder = { Text(strings.nlQueryPlaceholder) },
                                singleLine = true,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("nl_query_input")
                            )
                            FilledIconButton(
                                onClick = { if (queryInput.isNotBlank()) onRunQuery(queryInput) },
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .size(52.dp)
                                    .testTag("nl_query_submit")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.nlQuerySendDesc)
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            samplePrompts.forEach { sample ->
                                AssistChip(
                                    onClick = {
                                        queryInput = sample
                                        onRunQuery(sample)
                                    },
                                    shape = AppCorners.ControlShape,
                                    label = { Text(sample, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        when (queryState) {
                            QueryUiState.Idle -> Unit
                            QueryUiState.Searching -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Text(strings.nlQueryLoading, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            is QueryUiState.Error -> {
                                Text(
                                    text = queryState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            is QueryUiState.Answered -> {
                                val ans = queryState.answer
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    shape = AppCorners.ControlShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = strings.nlQueryResultTitle(ans.dateRangeLabel),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = MoneyFormatter.formatRm(ans.totalCents),
                                            fontFamily = MonoAmountFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.testTag("nl_query_result_amount")
                                        )
                                        Text(
                                            text = strings.nlQueryMatchedCount(ans.count, queryState.usedOfflineFallback),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (queryState.missingApiKey) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = strings.missingApiKeyQueryNotice,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(onClick = onOpenApiKeySettings) {
                                                    Text(strings.configureApiKeyNowBtn)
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

            if (queryState is QueryUiState.Answered && queryState.answer.matchedTransactions.isNotEmpty()) {
                item {
                    Text(
                        text = strings.nlQueryDetailsHeader(queryState.answer.matchedTransactions.size),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(queryState.answer.matchedTransactions, key = { "q_${it.id}" }) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        onClick = { onTransactionClick(tx) }
                    )
                }
            }

            // Monthly Category Breakdown Donut + Bars
            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.categoryBreakdownTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = MoneyFormatter.formatRm(summary.expenseCents),
                                fontFamily = MonoAmountFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (summary.categoryBreakdown.isEmpty()) {
                            Text(
                                text = strings.categoryBreakdownEmpty,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                CategoryDonutChart(
                                    items = summary.categoryBreakdown,
                                    modifier = Modifier.size(116.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    summary.categoryBreakdown.take(5).forEachIndexed { idx, item ->
                                        val color = chartPalette[idx % chartPalette.size]
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(color)
                                                )
                                                Text(strings.categoryLabel(item.category), style = MaterialTheme.typography.bodySmall)
                                            }
                                            Text(
                                                text = "${(item.ratio * 100).toInt()}% · ${MoneyFormatter.formatRm(item.amountCents)}",
                                                fontFamily = MonoAmountFontFamily,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider()

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                summary.categoryBreakdown.forEachIndexed { idx, item ->
                                    val color = chartPalette[idx % chartPalette.size]
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${strings.categoryLabel(item.category)} (${strings.countSuffix(item.count)})",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                text = MoneyFormatter.formatRm(item.amountCents),
                                                fontFamily = MonoAmountFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { item.ratio.coerceIn(0f, 1f) },
                                            color = color,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(AppCorners.BadgeShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Payment Method Breakdown
            if (summary.paymentBreakdown.isNotEmpty()) {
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
                            Text(strings.paymentBreakdownTitle, style = MaterialTheme.typography.titleMedium)
                            summary.paymentBreakdown.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${strings.paymentMethodLabel(item.category)} (${strings.countSuffix(item.count)})",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = MoneyFormatter.formatRm(item.amountCents),
                                        fontFamily = MonoAmountFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun CategoryDonutChart(
    items: List<CategoryBreakdownItem>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 22.dp.toPx()
        val diameter = size.minDimension - strokeWidth
        val topLeftOffset = androidx.compose.ui.geometry.Offset(strokeWidth / 2f, strokeWidth / 2f)
        val arcSize = Size(diameter, diameter)
        var startAngle = -90f
        items.forEachIndexed { idx, item ->
            val sweep = (item.ratio * 360f).coerceAtLeast(3f)
            drawArc(
                color = chartPalette[idx % chartPalette.size],
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeftOffset,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
            startAngle += sweep
        }
    }
}
