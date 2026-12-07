package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AutoRecordSettings
import com.example.data.TransactionEntity
import com.example.domain.MalaysiaTime
import com.example.domain.MoneyFormatter
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.ui.MonthlySummary
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.TransactionRowCard
import com.example.ui.components.rememberHeroGlassPalette
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AppCorners
import com.example.ui.theme.MonoAmountFontFamily
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingContainer

@Composable
fun HomeScreen(
    summary: MonthlySummary,
    transactions: List<TransactionEntity>,
    settings: AutoRecordSettings,
    glassTransparencyPercent: Int,
    notificationPermissionGranted: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onTakePhotoClick: () -> Unit,
    onPickGalleryClick: () -> Unit,
    onManualEntryClick: () -> Unit,
    onSentenceEntryClick: () -> Unit,
    onOpenPendingQueue: () -> Unit,
    onTogglePauseAutoRecord: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAllBills: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val autoRecent = transactions
        .filter { it.source == RecordSource.NOTIFICATION && it.status == TransactionStatus.POSTED }
        .take(3)
    val recentAll = transactions
        .filter { it.status == TransactionStatus.POSTED }
        .take(12)

    val strings = LocalAppStrings.current
    val darkTheme = isSystemInDarkTheme()
    val heroPalette = rememberHeroGlassPalette(
        transparencyPercent = glassTransparencyPercent,
        darkTheme = darkTheme
    )
    val useDarkHeroInk = !darkTheme && glassTransparencyPercent > 52
    val expenseTextColor = if (useDarkHeroInk) Color(0xFF9E3A10) else Color(0xFFFFD8B0)
    val incomeTextColor = if (useDarkHeroInk) Color(0xFF0A6646) else Color(0xFFB5F5DA)

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("home_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header & Auto-Record Status Pill
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.appBrandTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = strings.appSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val statusText = when {
                        !notificationPermissionGranted -> strings.notifDisabledPill
                        !settings.enabled -> strings.autoRecordPausedPill
                        else -> "${strings.autoRecordActivePrefix} · ${strings.autoModeLabel(settings.mode)}"
                    }
                    val statusBg = when {
                        !notificationPermissionGranted -> PendingContainer
                        !settings.enabled -> MaterialTheme.colorScheme.surfaceVariant
                        else -> MaterialTheme.colorScheme.primaryContainer
                    }
                    val statusFg = when {
                        !notificationPermissionGranted -> PendingAmber
                        !settings.enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                    }

                    Surface(
                        color = statusBg,
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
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
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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
                                color = statusFg
                            )
                        }
                    }
                }
            }

            // Emerald Liquid Glass Monthly Balance Card
            item {
                LiquidGlassSurface(
                    palette = heroPalette,
                    transparencyPercent = glassTransparencyPercent,
                    shape = AppCorners.HeroShape,
                    elevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_hero_glass_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = onPreviousMonth,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = strings.prevMonthDesc,
                                        tint = heroPalette.contentPrimary
                                    )
                                }
                                Text(
                                    text = MalaysiaTime.formatMonth(summary.yearMonth, strings.language),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = heroPalette.contentPrimary
                                )
                                IconButton(
                                    onClick = onNextMonth,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = strings.nextMonthDesc,
                                        tint = heroPalette.contentPrimary
                                    )
                                }
                            }

                            Text(
                                text = strings.currencyTimezoneBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = heroPalette.contentSecondary
                            )
                        }

                        Column {
                            Text(
                                text = strings.monthlyBalance,
                                style = MaterialTheme.typography.labelMedium,
                                color = heroPalette.contentSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = MoneyFormatter.formatRm(summary.balanceCents),
                                fontFamily = MonoAmountFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.displaySmall,
                                color = heroPalette.contentPrimary,
                                modifier = Modifier.testTag("monthly_balance_text")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = heroPalette.activePillColor,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = strings.monthlyExpense,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = heroPalette.contentSecondary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = MoneyFormatter.formatRm(summary.expenseCents),
                                        fontFamily = MonoAmountFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = expenseTextColor,
                                        modifier = Modifier.testTag("monthly_expense_text")
                                    )
                                }
                            }

                            Surface(
                                color = heroPalette.activePillColor,
                                shape = AppCorners.ControlShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = strings.monthlyIncome,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = heroPalette.contentSecondary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = MoneyFormatter.formatRm(summary.incomeCents),
                                        fontFamily = MonoAmountFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = incomeTextColor,
                                        modifier = Modifier.testTag("monthly_income_text")
                                    )
                                }
                            }
                        }

                        if (summary.transferCents > 0L) {
                            Text(
                                text = "${strings.monthlyTransferPrefix}${MoneyFormatter.formatRm(summary.transferCents)}${strings.monthlyTransferSuffix}",
                                style = MaterialTheme.typography.labelSmall,
                                color = heroPalette.contentSecondary
                            )
                        }
                    }
                }
            }

            // Primary Action Row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onTakePhotoClick,
                            shape = AppCorners.ControlShape,
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 14.dp),
                            modifier = Modifier
                                .weight(1.35f)
                                .testTag("scan_receipt_button")
                        ) {
                            Icon(
                                Icons.Filled.CameraAlt,
                                contentDescription = strings.scanReceiptBtn,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.scanReceiptBtn, style = MaterialTheme.typography.labelLarge)
                        }

                        FilledTonalButton(
                            onClick = onPickGalleryClick,
                            shape = AppCorners.ControlShape,
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_screenshot_button")
                        ) {
                            Icon(
                                Icons.Filled.PhotoLibrary,
                                contentDescription = strings.importScreenshotDesc,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.importScreenshotBtn, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onManualEntryClick,
                            shape = AppCorners.ControlShape,
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_entry_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.manualEntryBtn, style = MaterialTheme.typography.labelLarge)
                        }

                        FilledTonalButton(
                            onClick = onSentenceEntryClick,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            shape = AppCorners.ControlShape,
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sentence_entry_button")
                        ) {
                            Icon(Icons.Filled.SmartToy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.sentenceEntryBtn, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Notification Access Guide Banner
            if (!notificationPermissionGranted) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PendingContainer),
                        border = BorderStroke(0.75.dp, PendingAmber.copy(alpha = 0.25f)),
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
                                    .background(Color.White.copy(alpha = 0.7f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = PendingAmber
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.notifBannerTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFF4F2B00)
                                )
                                Text(
                                    text = strings.notifBannerDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF6B3E00)
                                )
                            }
                            TextButton(onClick = onOpenSettings) {
                                Text(strings.goToSettings, color = PendingAmber, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Pending Confirmation Queue Card
            if (summary.pendingCount > 0) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PendingContainer),
                        border = BorderStroke(0.75.dp, PendingAmber.copy(alpha = 0.25f)),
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
                            Icon(
                                Icons.Filled.PendingActions,
                                contentDescription = strings.pendingBadge,
                                tint = PendingAmber,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.pendingBannerTitle(summary.pendingCount),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFF4F2B00)
                                )
                                Text(
                                    text = strings.pendingBannerDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF6B3E00)
                                )
                            }
                            Text(
                                text = strings.reviewNow,
                                style = MaterialTheme.typography.labelLarge,
                                color = PendingAmber
                            )
                        }
                    }
                }
            }

            if (autoRecent.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.recentAutoTitle,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = strings.recentAutoSourceHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.recentPostedTitle,
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (transactions.isNotEmpty()) {
                        TextButton(onClick = onOpenAllBills) {
                            Text(strings.allBillsBtn)
                        }
                    }
                }
            }

            if (recentAll.isEmpty()) {
                item {
                    Card(
                        shape = AppCorners.CardShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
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
                                contentDescription = strings.emptyIllustrationDesc,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(156.dp)
                                    .clip(AppCorners.ControlShape)
                            )
                            Text(
                                text = strings.emptyTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = strings.emptySubtitle,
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
    }
}
