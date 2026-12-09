package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TransactionEntity
import com.example.domain.LedgerTime
import com.example.domain.MoneyFormatter
import com.example.ui.CategoryBreakdownItem
import com.example.ui.MonthlySummary
import com.example.ui.QueryUiState
import com.example.ui.components.TransactionRowCard
import com.example.ui.i18n.LocalAppRes
import com.example.ui.i18n.LocalDisplayConfig
import com.example.ui.theme.AppCorners
import com.example.ui.theme.MonoAmountFontFamily
import com.example.ui.theme.TABULAR_NUMS_FEATURE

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
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    var queryInput by rememberSaveable { mutableStateOf("") }
    val samplePrompts = appRes.nlSamplePrompts()

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stats_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(modifier = Modifier.padding(horizontal = 2.dp)) {
                    Text(appRes.str(R.string.stats_title), style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        appRes.str(
                            R.string.stats_subtitle,
                            LedgerTime.formatMonth(summary.yearMonth, config.resolvedLanguage)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Natural Language Query Card
            item {
                Card(
                    shape = AppCorners.CardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = appRes.str(R.string.nl_query_header),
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
                                placeholder = { Text(appRes.str(R.string.nl_query_placeholder)) },
                                singleLine = true,
                                shape = AppCorners.ControlShape,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("nl_query_input")
                            )
                            FilledIconButton(
                                onClick = { if (queryInput.isNotBlank()) onRunQuery(queryInput) },
                                shape = AppCorners.ControlShape,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 54.dp, minHeight = 54.dp)
                                    .testTag("nl_query_submit")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = appRes.str(R.string.nl_query_send_desc)
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            samplePrompts.forEach { sample ->
                                AssistChip(
                                    onClick = {
                                        queryInput = sample
                                        onRunQuery(sample)
                                    },
                                    shape = AppCorners.ControlShape,
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                    ),
                                    border = AssistChipDefaults.assistChipBorder(
                                        enabled = true,
                                        borderColor = MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    label = {
                                        Text(
                                            text = sample,
                                            style = MaterialTheme.typography.labelSmall,
                                            softWrap = true
                                        )
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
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
                                    Text(appRes.str(R.string.nl_query_loading), style = MaterialTheme.typography.bodySmall)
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
                                val rangeLabel = appRes.str(
                                    R.string.nl_query_range_label,
                                    LedgerTime.formatLocalDate(ans.startDate, config.regionLocale),
                                    LedgerTime.formatLocalDate(ans.endDate, config.regionLocale)
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = AppCorners.ControlShape,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = appRes.str(R.string.nl_query_result_title, rangeLabel),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        if (ans.totalsByCurrency.size <= 1) {
                                            val cur = ans.totalsByCurrency.keys.firstOrNull() ?: config.defaultCurrency
                                            Text(
                                                text = MoneyFormatter.format(ans.totalCents, cur, config.regionLocale),
                                                fontFamily = MonoAmountFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    fontFeatureSettings = TABULAR_NUMS_FEATURE
                                                ),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.testTag("nl_query_result_amount")
                                            )
                                        } else {
                                            ans.totalsByCurrency.entries.forEachIndexed { idx, (cur, amount) ->
                                                Text(
                                                    text = MoneyFormatter.format(amount, cur, config.regionLocale),
                                                    fontFamily = MonoAmountFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.headlineSmall.copy(
                                                        fontFeatureSettings = TABULAR_NUMS_FEATURE
                                                    ),
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = if (idx == 0) {
                                                        Modifier.testTag("nl_query_result_amount")
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                            }
                                        }
                                        val countBase = appRes.plurals(
                                            R.plurals.nl_query_matched_count,
                                            ans.count,
                                            ans.count
                                        )
                                        val countText = if (queryState.usedOfflineFallback) {
                                            "$countBase ${appRes.str(R.string.nl_query_offline_suffix)}"
                                        } else {
                                            countBase
                                        }
                                        Text(
                                            text = countText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                        if (queryState.missingApiKey) {
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = appRes.str(R.string.missing_api_key_query_notice),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                                TextButton(
                                                    onClick = onOpenApiKeySettings,
                                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                                ) {
                                                    Text(appRes.str(R.string.configure_api_key_now_btn))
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
                        text = appRes.plurals(
                            R.plurals.nl_query_details_header,
                            queryState.answer.matchedTransactions.size,
                            queryState.answer.matchedTransactions.size
                        ),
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

            // Monthly Category Breakdown (per currency when multi-currency)
            val activeCurrencySummaries = summary.currencySummaries
            if (activeCurrencySummaries.isEmpty() || activeCurrencySummaries.all { it.categoryBreakdown.isEmpty() }) {
                item {
                    Card(
                        shape = AppCorners.CardShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = cardBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(appRes.str(R.string.category_breakdown_title), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = MoneyFormatter.format(0L, config.defaultCurrency, config.regionLocale),
                                    fontFamily = MonoAmountFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BarChart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Text(
                                text = appRes.str(R.string.category_breakdown_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                activeCurrencySummaries.filter { it.categoryBreakdown.isNotEmpty() }.forEach { cs ->
                    item(key = "cat_breakdown_${cs.currency}") {
                        Card(
                            shape = AppCorners.CardShape,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = cardBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stats_category_card_${cs.currency}")
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = appRes.str(R.string.category_breakdown_title),
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        if (activeCurrencySummaries.size > 1) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = AppCorners.BadgeShape
                                            ) {
                                                Text(
                                                    text = cs.currency,
                                                    fontFamily = MonoAmountFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = MoneyFormatter.format(cs.expenseCents, cs.currency, config.regionLocale),
                                        fontFamily = MonoAmountFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFeatureSettings = TABULAR_NUMS_FEATURE
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    CategoryDonutChart(
                                        items = cs.categoryBreakdown,
                                        centerTitle = cs.currency,
                                        centerSubtitle = "${(cs.categoryBreakdown.firstOrNull()?.ratio?.times(100)?.toInt() ?: 0)}%",
                                        modifier = Modifier.size(120.dp)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        cs.categoryBreakdown.take(5).forEachIndexed { idx, item ->
                                            val color = chartPalette[idx % chartPalette.size]
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(9.dp)
                                                            .clip(CircleShape)
                                                            .background(color)
                                                    )
                                                    Text(
                                                        text = appRes.categoryLabel(item.category),
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                                Text(
                                                    text = "${(item.ratio * 100).toInt()}% · ${
                                                        MoneyFormatter.format(item.amountCents, cs.currency, config.regionLocale)
                                                    }",
                                                    fontFamily = MonoAmountFontFamily,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFeatureSettings = TABULAR_NUMS_FEATURE
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    cs.categoryBreakdown.forEachIndexed { idx, item ->
                                        val color = chartPalette[idx % chartPalette.size]
                                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                val countText = appRes.plurals(R.plurals.stats_count_suffix, item.count, item.count)
                                                Text(
                                                    text = "${appRes.categoryLabel(item.category)} ($countText)",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 8.dp)
                                                )
                                                Text(
                                                    text = MoneyFormatter.format(item.amountCents, cs.currency, config.regionLocale),
                                                    fontFamily = MonoAmountFontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontFeatureSettings = TABULAR_NUMS_FEATURE
                                                    )
                                                )
                                            }
                                            val animatedRatio by animateFloatAsState(
                                                targetValue = item.ratio.coerceIn(0f, 1f),
                                                animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
                                                label = "cat_progress_${item.category}"
                                            )
                                            LinearProgressIndicator(
                                                progress = { animatedRatio },
                                                color = color,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(9.dp)
                                                    .clip(AppCorners.BadgeShape)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (cs.paymentBreakdown.isNotEmpty()) {
                        item(key = "pay_breakdown_${cs.currency}") {
                            Card(
                                shape = AppCorners.CardShape,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                border = cardBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = appRes.str(R.string.payment_breakdown_title),
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        if (activeCurrencySummaries.size > 1) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = AppCorners.BadgeShape
                                            ) {
                                                Text(
                                                    text = cs.currency,
                                                    fontFamily = MonoAmountFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                    cs.paymentBreakdown.forEachIndexed { pIdx, item ->
                                        val countText = appRes.plurals(R.plurals.stats_count_suffix, item.count, item.count)
                                        val barColor = chartPalette[(pIdx + 2) % chartPalette.size]
                                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${appRes.paymentMethodLabel(item.category)} ($countText)",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 8.dp)
                                                )
                                                Text(
                                                    text = MoneyFormatter.format(item.amountCents, cs.currency, config.regionLocale),
                                                    fontFamily = MonoAmountFontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontFeatureSettings = TABULAR_NUMS_FEATURE
                                                    )
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { item.ratio.coerceIn(0f, 1f) },
                                                color = barColor,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(7.dp)
                                                    .clip(AppCorners.BadgeShape)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun CategoryDonutChart(
    items: List<CategoryBreakdownItem>,
    centerTitle: String,
    centerSubtitle: String,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val hasGap = items.size > 1
    var played by remember(items) { mutableStateOf(false) }
    LaunchedEffect(items) { played = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (played) 1f else 0f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "donut_sweep"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 18.dp.toPx()
            val diameter = size.minDimension - strokeWidth
            val topLeftOffset = Offset(strokeWidth / 2f, strokeWidth / 2f)
            val arcSize = Size(diameter, diameter)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeftOffset,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
            var startAngle = -90f
            val gapDeg = if (hasGap) 3f else 0f
            items.forEachIndexed { idx, item ->
                val rawSweep = item.ratio.coerceIn(0f, 1f) * 360f
                val visibleSweep = (rawSweep - minOf(gapDeg, rawSweep / 2f)) * sweepProgress
                drawArc(
                    color = chartPalette[idx % chartPalette.size],
                    startAngle = startAngle,
                    sweepAngle = visibleSweep,
                    useCenter = false,
                    topLeft = topLeftOffset,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )
                startAngle += rawSweep * sweepProgress
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerSubtitle,
                fontFamily = MonoAmountFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFeatureSettings = TABULAR_NUMS_FEATURE
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
