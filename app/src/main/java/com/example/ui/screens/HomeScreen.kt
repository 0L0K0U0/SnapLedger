package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AutoRecordSettings
import com.example.data.TransactionEntity
import com.example.domain.LedgerTime
import com.example.domain.MoneyFormatter
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.ui.MonthlySummary
import com.example.ui.components.TransactionRowCard
import com.example.ui.i18n.LocalAppRes
import com.example.ui.i18n.LocalDisplayConfig
import com.example.ui.theme.AppCorners
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MonoAmountFontFamily
import com.example.ui.theme.TABULAR_NUMS_FEATURE

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    summary: MonthlySummary,
    transactions: List<TransactionEntity>,
    settings: AutoRecordSettings,
    notificationPermissionGranted: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onTakePhotoClick: () -> Unit,
    onPickGalleryClick: () -> Unit,
    onManualEntryClick: () -> Unit,
    onSentenceEntryClick: () -> Unit,
    onOpenPendingQueue: () -> Unit,
    onTogglePauseAutoRecord: (Boolean) -> Unit,
    onToggleMonthlyAmounts: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAllBills: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    isCheckingNotifications: Boolean = false,
    onCheckNotificationsNow: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val autoRecent = transactions
        .filter { it.source == RecordSource.NOTIFICATION && it.status == TransactionStatus.POSTED }
        .take(3)
    val recentAll = transactions
        .filter { it.status == TransactionStatus.POSTED }
        .take(12)

    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    val financeColors = LocalFinanceColors.current
    val amountsHidden = settings.hideMonthlyAmounts

    fun monthlyAmount(amount: Long, currency: String): String =
        if (amountsHidden) "****" else MoneyFormatter.format(amount, currency, config.regionLocale)

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val thresholdPx = remember(density) { with(density) { 56.dp.toPx() } }
    val maxPullPx = remember(density) { with(density) { 104.dp.toPx() } }
    var pullOffsetPx by remember { mutableFloatStateOf(0f) }
    var thresholdHapticFired by remember { mutableStateOf(false) }

    val latestIsChecking by rememberUpdatedState(isCheckingNotifications)
    val latestOnCheckNotifications by rememberUpdatedState(onCheckNotificationsNow)

    val animatedPullPx by animateFloatAsState(
        targetValue = pullOffsetPx,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "home_pull_down_offset"
    )
    val pullProgress = (animatedPullPx / thresholdPx).coerceIn(0f, 1f)
    val readyToTrigger = pullOffsetPx >= thresholdPx

    val nestedScrollConnection = remember(thresholdPx, maxPullPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // If user pulled down and drags back up before releasing, collapse indicator first.
                if (source == NestedScrollSource.UserInput && pullOffsetPx > 0f && available.y < 0f) {
                    val deltaBack = (-available.y) * 0.6f
                    val next = (pullOffsetPx - deltaBack).coerceAtLeast(0f)
                    val consumedY = if (next == 0f) -(pullOffsetPx / 0.6f) else available.y
                    pullOffsetPx = next
                    if (pullOffsetPx < thresholdPx) {
                        thresholdHapticFired = false
                    }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                // Downward drag at top of list leaves positive available.y.
                if (source == NestedScrollSource.UserInput && available.y > 0f && !latestIsChecking) {
                    val next = (pullOffsetPx + available.y * 0.6f).coerceIn(0f, maxPullPx)
                    if (next >= thresholdPx && !thresholdHapticFired) {
                        thresholdHapticFired = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    pullOffsetPx = next
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val shouldTrigger = pullOffsetPx >= thresholdPx && !latestIsChecking
                pullOffsetPx = 0f
                thresholdHapticFired = false
                if (shouldTrigger) {
                    latestOnCheckNotifications()
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                pullOffsetPx = 0f
                thresholdHapticFired = false
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .graphicsLayer { translationY = animatedPullPx * 0.45f }
                .testTag("home_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header & Auto-Record Status Pill (FlowRow adapts gracefully on narrow screens & large font scales)
            item {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.padding(end = 8.dp)) {
                        Text(
                            text = appRes.str(R.string.app_brand_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = appRes.str(R.string.app_subtitle, config.defaultCurrency),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val statusText = when {
                        !notificationPermissionGranted -> appRes.str(R.string.notif_disabled_pill)
                        !settings.enabled -> appRes.str(R.string.auto_record_paused_pill)
                        else -> appRes.str(R.string.auto_record_active_pill, appRes.autoModeLabel(settings.mode))
                    }
                    val statusBg = when {
                        !notificationPermissionGranted -> financeColors.pendingContainer
                        !settings.enabled -> MaterialTheme.colorScheme.surfaceVariant
                        else -> MaterialTheme.colorScheme.primaryContainer
                    }
                    val statusFg = when {
                        !notificationPermissionGranted -> financeColors.onPendingContainer
                        !settings.enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                    }
                    val statusBorder = when {
                        !notificationPermissionGranted -> financeColors.pending.copy(alpha = 0.35f)
                        !settings.enabled -> MaterialTheme.colorScheme.outlineVariant
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                    }

                    Surface(
                        color = statusBg,
                        shape = AppCorners.ControlShape,
                        border = BorderStroke(1.dp, statusBorder),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(AppCorners.ControlShape)
                            .clickable {
                                if (!notificationPermissionGranted) {
                                    onOpenSettings()
                                } else {
                                    onTogglePauseAutoRecord(!settings.enabled)
                                }
                            }
                            .testTag("auto_record_status_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (notificationPermissionGranted && settings.enabled) {
                                    Icons.Filled.NotificationsActive
                                } else {
                                    Icons.Filled.NotificationsOff
                                },
                                contentDescription = statusText,
                                tint = statusFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = statusFg
                            )
                        }
                    }
                }
            }

            // Solid Emerald Monthly Balance Hero Card (Multi-Currency Aware)
            item {
                val heroAccentTint = financeColors.heroHighlight
                Card(
                    colors = CardDefaults.cardColors(containerColor = financeColors.heroCardBg),
                    shape = AppCorners.HeroShape,
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    border = BorderStroke(1.dp, financeColors.heroHighlight.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_hero_card")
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
                                    radius = size.minDimension * 0.44f,
                                    center = Offset(size.width * 0.92f, size.height * 0.12f)
                                )
                                drawCircle(
                                    color = heroAccentTint.copy(alpha = 0.18f),
                                    radius = size.minDimension * 0.60f,
                                    center = Offset(size.width * 0.92f, size.height * 0.12f),
                                    style = Stroke(width = 1.5.dp.toPx())
                                )
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                    IconButton(
                                        onClick = onPreviousMonth,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                            contentDescription = appRes.str(R.string.prev_month_desc),
                                            tint = financeColors.heroContentPrimary
                                        )
                                    }
                                    Text(
                                        text = LedgerTime.formatMonth(summary.yearMonth, config.resolvedLanguage),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = financeColors.heroContentPrimary
                                    )
                                    IconButton(
                                        onClick = onNextMonth,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = appRes.str(R.string.next_month_desc),
                                            tint = financeColors.heroContentPrimary
                                        )
                                    }
                                }

                                Surface(
                                    color = financeColors.heroSubCardBg,
                                    shape = AppCorners.BadgeShape
                                ) {
                                    Text(
                                        text = appRes.str(
                                            R.string.currency_timezone_badge,
                                            config.defaultCurrency,
                                            config.zoneId.id
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = financeColors.heroContentSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            val currencyList = summary.currencySummaries
                            if (currencyList.size <= 1) {
                                val primaryCur = currencyList.firstOrNull()?.currency ?: config.defaultCurrency
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = appRes.str(R.string.monthly_balance),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = financeColors.heroContentSecondary
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = monthlyAmount(summary.balanceCents, primaryCur),
                                            fontFamily = MonoAmountFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.displaySmall.copy(
                                                fontFeatureSettings = TABULAR_NUMS_FEATURE
                                            ),
                                            color = financeColors.heroContentPrimary,
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .testTag("monthly_balance_text")
                                        )
                                        IconButton(
                                            onClick = onToggleMonthlyAmounts,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("monthly_amounts_visibility_toggle")
                                        ) {
                                            Icon(
                                                imageVector = if (amountsHidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = appRes.str(
                                                    if (amountsHidden) R.string.show_monthly_amounts else R.string.hide_monthly_amounts
                                                ),
                                                tint = financeColors.heroContentSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        color = financeColors.heroSubCardBg,
                                        shape = AppCorners.ControlShape,
                                        border = BorderStroke(1.dp, financeColors.heroHighlight.copy(alpha = 0.22f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(financeColors.heroExpense)
                                                )
                                                Text(
                                                    text = appRes.str(R.string.monthly_expense),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = financeColors.heroContentSecondary
                                                )
                                            }
                                            Text(
                                                text = monthlyAmount(summary.expenseCents, primaryCur),
                                                fontFamily = MonoAmountFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFeatureSettings = TABULAR_NUMS_FEATURE
                                                ),
                                                color = financeColors.heroExpense,
                                                modifier = Modifier.testTag("monthly_expense_text")
                                            )
                                        }
                                    }

                                    Surface(
                                        color = financeColors.heroSubCardBg,
                                        shape = AppCorners.ControlShape,
                                        border = BorderStroke(1.dp, financeColors.heroHighlight.copy(alpha = 0.22f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(financeColors.heroIncome)
                                                )
                                                Text(
                                                    text = appRes.str(R.string.monthly_income),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = financeColors.heroContentSecondary
                                                )
                                            }
                                            Text(
                                                text = monthlyAmount(summary.incomeCents, primaryCur),
                                                fontFamily = MonoAmountFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFeatureSettings = TABULAR_NUMS_FEATURE
                                                ),
                                                color = financeColors.heroIncome,
                                                modifier = Modifier.testTag("monthly_income_text")
                                            )
                                        }
                                    }
                                }

                                if (summary.transferCents > 0L) {
                                    Text(
                                        text = appRes.str(
                                            R.string.monthly_transfer_summary,
                                            monthlyAmount(summary.transferCents, primaryCur)
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = financeColors.heroContentSecondary
                                    )
                                }
                            } else {
                                Text(
                                    text = appRes.str(R.string.monthly_balance),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = financeColors.heroContentSecondary
                                )
                                // Multi-currency separate balances inside the Hero card
                                currencyList.forEachIndexed { idx, cs ->
                                    Surface(
                                        color = financeColors.heroSubCardBg,
                                        shape = AppCorners.ControlShape,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("currency_summary_card_${cs.currency}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = cs.currency,
                                                    fontFamily = MonoAmountFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = financeColors.heroContentSecondary
                                                )
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    horizontalArrangement = Arrangement.End,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = monthlyAmount(cs.balanceCents, cs.currency),
                                                        fontFamily = MonoAmountFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.titleLarge.copy(
                                                            fontFeatureSettings = TABULAR_NUMS_FEATURE
                                                        ),
                                                        color = financeColors.heroContentPrimary,
                                                        modifier = if (idx == 0) Modifier.testTag("monthly_balance_text") else Modifier
                                                    )
                                                    if (idx == 0) {
                                                        IconButton(
                                                            onClick = onToggleMonthlyAmounts,
                                                            modifier = Modifier
                                                                .size(48.dp)
                                                                .testTag("monthly_amounts_visibility_toggle")
                                                        ) {
                                                            Icon(
                                                                imageVector = if (amountsHidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                                contentDescription = appRes.str(
                                                                    if (amountsHidden) R.string.show_monthly_amounts else R.string.hide_monthly_amounts
                                                                ),
                                                                tint = financeColors.heroContentSecondary,
                                                                modifier = Modifier.size(20.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            HorizontalDivider(
                                                thickness = 0.75.dp,
                                                color = financeColors.heroContentSecondary.copy(alpha = 0.25f)
                                            )

                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "${appRes.str(R.string.monthly_expense)}: ${
                                                        monthlyAmount(cs.expenseCents, cs.currency)
                                                    }",
                                                    fontFamily = MonoAmountFontFamily,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFeatureSettings = TABULAR_NUMS_FEATURE
                                                    ),
                                                    color = financeColors.heroExpense,
                                                    modifier = if (idx == 0) Modifier.testTag("monthly_expense_text") else Modifier
                                                )
                                                Text(
                                                    text = "${appRes.str(R.string.monthly_income)}: ${
                                                        monthlyAmount(cs.incomeCents, cs.currency)
                                                    }",
                                                    fontFamily = MonoAmountFontFamily,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFeatureSettings = TABULAR_NUMS_FEATURE
                                                    ),
                                                    color = financeColors.heroIncome,
                                                    modifier = if (idx == 0) Modifier.testTag("monthly_income_text") else Modifier
                                                )
                                            }

                                            if (cs.transferCents > 0L) {
                                                Text(
                                                    text = appRes.str(
                                                        R.string.monthly_transfer_summary,
                                                        monthlyAmount(cs.transferCents, cs.currency)
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = financeColors.heroContentSecondary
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

            // Quick Action Buttons (Adaptive multi-line wrapping & minimum 48dp touch targets)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onTakePhotoClick,
                            shape = AppCorners.ControlShape,
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("scan_receipt_button")
                        ) {
                            Icon(
                                Icons.Filled.CameraAlt,
                                contentDescription = appRes.str(R.string.scan_receipt_btn),
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = appRes.str(R.string.scan_receipt_btn),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                softWrap = true,
                                maxLines = 2
                            )
                        }

                        FilledTonalButton(
                            onClick = onPickGalleryClick,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            shape = AppCorners.ControlShape,
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("import_screenshot_button")
                        ) {
                            Icon(
                                Icons.Filled.PhotoLibrary,
                                contentDescription = appRes.str(R.string.import_screenshot_desc),
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = appRes.str(R.string.import_screenshot_btn),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                softWrap = true,
                                maxLines = 2
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onManualEntryClick,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = AppCorners.ControlShape,
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("manual_entry_button")
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = appRes.str(R.string.manual_entry_btn),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                softWrap = true,
                                maxLines = 2
                            )
                        }

                        FilledTonalButton(
                            onClick = onSentenceEntryClick,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            shape = AppCorners.ControlShape,
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("sentence_entry_button")
                        ) {
                            Icon(Icons.Filled.SmartToy, contentDescription = null, modifier = Modifier.size(19.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = appRes.str(R.string.sentence_entry_btn),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                softWrap = true,
                                maxLines = 2
                            )
                        }
                    }
                }
            }

            // Notification Access Guide Banner
            if (!notificationPermissionGranted) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = financeColors.pendingContainer),
                        border = BorderStroke(1.dp, financeColors.pending.copy(alpha = 0.4f)),
                        shape = AppCorners.CardShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppCorners.CardShape)
                            .clickable(onClick = onOpenSettings)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = financeColors.pending
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appRes.str(R.string.notif_banner_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = financeColors.onPendingContainer
                                )
                                Text(
                                    text = appRes.str(R.string.notif_banner_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = financeColors.onPendingContainer.copy(alpha = 0.88f)
                                )
                            }
                            TextButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(
                                    text = appRes.str(R.string.go_to_settings),
                                    color = financeColors.pending,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Pending Confirmation Queue Card
            if (summary.pendingCount > 0) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = financeColors.pendingContainer),
                        border = BorderStroke(1.dp, financeColors.pending.copy(alpha = 0.4f)),
                        shape = AppCorners.CardShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppCorners.CardShape)
                            .clickable(onClick = onOpenPendingQueue)
                            .testTag("pending_queue_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.PendingActions,
                                    contentDescription = appRes.str(R.string.pending_badge),
                                    tint = financeColors.pending,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appRes.plurals(
                                        R.plurals.pending_banner_title,
                                        summary.pendingCount,
                                        summary.pendingCount
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = financeColors.onPendingContainer
                                )
                                Text(
                                    text = appRes.str(R.string.pending_banner_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = financeColors.onPendingContainer.copy(alpha = 0.88f)
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = AppCorners.BadgeShape,
                                border = BorderStroke(1.dp, financeColors.pending.copy(alpha = 0.32f))
                            ) {
                                Text(
                                    text = appRes.str(R.string.review_now),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = financeColors.pending,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (autoRecent.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = appRes.str(R.string.recent_auto_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = appRes.str(R.string.recent_auto_source_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(autoRecent, key = { "auto_${it.id}" }) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        onClick = { onTransactionClick(tx) }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = appRes.str(R.string.recent_posted_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (transactions.isNotEmpty()) {
                        TextButton(
                            onClick = onOpenAllBills,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                text = appRes.str(R.string.all_bills_btn),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (recentAll.isEmpty()) {
                item {
                    Card(
                        shape = AppCorners.CardShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_ledger_1796632770080),
                                contentDescription = appRes.str(R.string.empty_illustration_desc),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(156.dp)
                                    .clip(AppCorners.ControlShape)
                            )
                            Text(
                                text = appRes.str(R.string.empty_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = appRes.str(R.string.empty_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(recentAll, key = { "recent_${it.id}" }) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        onClick = { onTransactionClick(tx) }
                    )
                }
            }
        }

        if (animatedPullPx > 6f || isCheckingNotifications) {
            val active = readyToTrigger || isCheckingNotifications
            val capsuleBg = if (active) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
            val capsuleFg = if (active) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            val capsuleBorder = if (active) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
            val label = when {
                isCheckingNotifications -> appRes.str(R.string.check_notif_checking)
                readyToTrigger -> appRes.str(R.string.check_notif_pull_down_release)
                else -> appRes.str(R.string.check_notif_pull_down_pulling)
            }

            Surface(
                color = capsuleBg,
                shape = AppCorners.ControlShape,
                border = BorderStroke(1.dp, capsuleBorder),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .graphicsLayer {
                        alpha = if (isCheckingNotifications) 1f else (pullProgress * 1.15f).coerceIn(0f, 1f)
                        translationY = if (isCheckingNotifications) 0f else -((1f - pullProgress) * 24f)
                    }
                    .testTag("home_pull_down_indicator")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isCheckingNotifications) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = capsuleFg,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (readyToTrigger) Icons.Filled.Refresh else Icons.Filled.KeyboardArrowDown,
                            contentDescription = label,
                            tint = capsuleFg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = capsuleFg
                    )
                }
            }
        }
    }
}
