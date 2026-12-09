package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalGroceryStore
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.data.TransactionEntity
import com.example.domain.LedgerTime
import com.example.domain.MoneyFormatter
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.domain.WalletTransfers
import com.example.ui.PendingReceiptSave
import com.example.ui.i18n.LocalAppRes
import com.example.ui.i18n.LocalDisplayConfig
import com.example.ui.theme.AppCorners
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MonoAmountFontFamily
import com.example.ui.theme.TABULAR_NUMS_FEATURE

fun categoryIcon(category: String): ImageVector {
    return when (category) {
        "餐饮" -> Icons.Filled.Restaurant
        "交通" -> Icons.Filled.DirectionsCar
        "购物" -> Icons.Filled.ShoppingBag
        "日用" -> Icons.Filled.LocalGroceryStore
        "居住" -> Icons.Filled.Home
        "娱乐" -> Icons.Filled.Movie
        "医疗" -> Icons.Filled.LocalHospital
        "充值转账" -> Icons.Filled.SwapHoriz
        "工资", "奖金", "退款", "收款", "其他收入" -> Icons.Filled.AttachMoney
        else -> Icons.AutoMirrored.Filled.ReceiptLong
    }
}

@Composable
fun CategoryIconBadge(category: String, type: TransactionType) {
    val financeColors = LocalFinanceColors.current
    val (bg, fg) = when (type) {
        TransactionType.INCOME -> financeColors.incomeContainer to financeColors.income
        TransactionType.TRANSFER -> financeColors.transferContainer to financeColors.transfer
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(
        color = bg,
        shape = AppCorners.ControlShape,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.16f)),
        modifier = Modifier.size(46.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = categoryIcon(category),
                contentDescription = category,
                tint = fg,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceTagChip(source: RecordSource, hasReceipt: Boolean = false) {
    val appRes = LocalAppRes.current
    val (icon, bg, fg) = when (source) {
        RecordSource.NOTIFICATION -> Triple(
            Icons.Filled.NotificationsActive,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        RecordSource.RECEIPT -> Triple(
            Icons.Filled.CameraAlt,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        RecordSource.NATURAL_LANGUAGE -> Triple(
            Icons.Filled.SmartToy,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        RecordSource.MANUAL -> Triple(
            Icons.Filled.Edit,
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            color = bg,
            shape = AppCorners.BadgeShape
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp))
                Text(
                    text = appRes.sourceLabel(source),
                    style = MaterialTheme.typography.labelSmall,
                    color = fg
                )
            }
        }
        if (hasReceipt && source != RecordSource.RECEIPT) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = AppCorners.BadgeShape
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        Icons.Filled.AttachFile,
                        contentDescription = appRes.str(R.string.receipt_attached),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = appRes.str(R.string.receipt_attached),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    transaction: TransactionEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    val financeColors = LocalFinanceColors.current
    val showWalletTransferLegs = config.countWalletTransfersInTotals &&
        transaction.isConfirmedWalletTransfer && transaction.status == TransactionStatus.POSTED

    val amountColor: Color = when {
        transaction.status == TransactionStatus.PENDING -> financeColors.pending
        transaction.type == TransactionType.INCOME -> financeColors.income
        transaction.type == TransactionType.TRANSFER -> financeColors.transfer
        else -> MaterialTheme.colorScheme.onSurface
    }

    val amountPrefix = when (transaction.type) {
        TransactionType.INCOME -> "+"
        TransactionType.TRANSFER -> ""
        TransactionType.EXPENSE -> "-"
    }

    val amountText = if (transaction.isAmountUnclear || transaction.amountCents <= 0L) {
        appRes.str(R.string.amount_unclear)
    } else {
        "$amountPrefix${MoneyFormatter.format(transaction.amountCents, transaction.currency, config.regionLocale)}"
    }

    val isPending = transaction.status == TransactionStatus.PENDING
    Card(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clip(AppCorners.CardShape)
            .clickable(onClick = onClick)
            .testTag("transaction_card_${transaction.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isPending) {
                financeColors.pending.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
        shape = AppCorners.CardShape
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryIconBadge(category = transaction.category, type = transaction.type)

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = transaction.merchant,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (transaction.status == TransactionStatus.PENDING) {
                        Surface(
                            color = financeColors.pendingContainer,
                            shape = AppCorners.BadgeShape
                        ) {
                            Text(
                                text = appRes.str(R.string.pending_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = financeColors.onPendingContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "${appRes.categoryLabel(transaction.category)} · ${appRes.paymentMethodLabel(transaction.paymentMethod)} · ${
                        LedgerTime.formatShortDateTime(
                            transaction.timestampMillis,
                            config.zoneId,
                            config.regionLocale,
                            config.use24Hour
                        )
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                SourceTagChip(
                    source = transaction.source,
                    hasReceipt = !transaction.receiptImageUri.isNullOrBlank()
                )
                if (showWalletTransferLegs) {
                    Text(
                        appRes.str(R.string.wallet_transfer_leg, WalletTransfers.TNG, appRes.typeLabel(TransactionType.EXPENSE), "−$amountText"),
                        style = MaterialTheme.typography.bodySmall,
                        color = financeColors.expense
                    )
                    Text(
                        appRes.str(R.string.wallet_transfer_leg, WalletTransfers.SHOPEE_PAY, appRes.typeLabel(TransactionType.INCOME), "+$amountText"),
                        style = MaterialTheme.typography.bodySmall,
                        color = financeColors.income
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = amountText,
                    fontFamily = MonoAmountFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = TABULAR_NUMS_FEATURE
                    ),
                    color = amountColor
                )
                if (transaction.type == TransactionType.TRANSFER && !showWalletTransferLegs) {
                    Text(
                        text = appRes.str(R.string.excluded_from_expense),
                        style = MaterialTheme.typography.labelSmall,
                        color = financeColors.transfer
                    )
                }
            }
        }
    }
}

@Composable
fun ReceiptImagePreview(
    uriString: String?,
    modifier: Modifier = Modifier
) {
    if (uriString.isNullOrBlank()) return
    val appRes = LocalAppRes.current
    AsyncImage(
        model = Uri.parse(uriString),
        contentDescription = appRes.str(R.string.receipt_preview_desc),
        contentScale = ContentScale.Fit,
        modifier = modifier
            .fillMaxWidth()
            .clip(AppCorners.ControlShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    )
}

@Composable
fun DuplicateMatchDialog(
    pending: PendingReceiptSave,
    onAttachToExisting: () -> Unit,
    onSaveAsSeparate: () -> Unit,
    onDismiss: () -> Unit
) {
    val existing = pending.duplicate
    val appRes = LocalAppRes.current
    val config = LocalDisplayConfig.current
    val financeColors = LocalFinanceColors.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = AppCorners.HeroShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(financeColors.pendingContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = financeColors.pending
                        )
                    }
                    Text(
                        text = appRes.str(R.string.duplicate_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = appRes.str(R.string.duplicate_body, appRes.duplicateReasonLabel(existing.matchReason)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = AppCorners.ControlShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${appRes.str(R.string.duplicate_existing_prefix)} · ${appRes.sourceLabel(existing.source)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${existing.merchant} · ${MoneyFormatter.format(existing.amountCents, existing.currency, config.regionLocale)}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "${appRes.paymentMethodLabel(existing.paymentMethod)} · ${
                                LedgerTime.formatFullDateTime(
                                    existing.timestampMillis,
                                    config.zoneId,
                                    config.regionLocale,
                                    config.use24Hour
                                )
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!existing.transactionRef.isNullOrBlank()) {
                            Text(
                                text = appRes.str(R.string.duplicate_tx_ref, existing.transactionRef),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAttachToExisting,
                        shape = AppCorners.ControlShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("attach_to_existing_button")
                    ) {
                        Text(appRes.str(R.string.duplicate_attach_btn))
                    }
                    OutlinedButton(
                        onClick = onSaveAsSeparate,
                        shape = AppCorners.ControlShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("save_separate_button")
                    ) {
                        Text(appRes.str(R.string.duplicate_separate_btn))
                    }
                }
            }
        }
    }
}
