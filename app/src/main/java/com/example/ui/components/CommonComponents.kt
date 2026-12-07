package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.AlertDialog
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
import coil.compose.AsyncImage
import com.example.data.TransactionEntity
import com.example.domain.MalaysiaTime
import com.example.domain.MoneyFormatter
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.ui.PendingReceiptSave
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AppCorners
import com.example.ui.theme.ExpenseContainer
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeContainer
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.MonoAmountFontFamily
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingContainer
import com.example.ui.theme.TransferBlue
import com.example.ui.theme.TransferContainer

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
    val (bg, fg) = when (type) {
        TransactionType.INCOME -> IncomeContainer to IncomeGreen
        TransactionType.TRANSFER -> TransferContainer to TransferBlue
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(AppCorners.ControlShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = categoryIcon(category),
            contentDescription = category,
            tint = fg,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun SourceTagChip(source: RecordSource, hasReceipt: Boolean = false) {
    val strings = LocalAppStrings.current
    val (icon, bg, fg) = when (source) {
        RecordSource.NOTIFICATION -> Triple(
            Icons.Filled.NotificationsActive,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        RecordSource.RECEIPT -> Triple(
            Icons.Filled.CameraAlt,
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        RecordSource.NATURAL_LANGUAGE -> Triple(
            Icons.Filled.SmartToy,
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        RecordSource.MANUAL -> Triple(
            Icons.Filled.Edit,
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = bg,
            shape = AppCorners.BadgeShape
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(11.dp))
                Text(
                    text = strings.sourceLabel(source),
                    style = MaterialTheme.typography.labelSmall,
                    color = fg
                )
            }
        }
        if (hasReceipt && source != RecordSource.RECEIPT) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                shape = AppCorners.BadgeShape
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        Icons.Filled.AttachFile,
                        contentDescription = strings.receiptAttached,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = strings.receiptAttached,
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
    val strings = LocalAppStrings.current
    val amountColor: Color = when {
        transaction.status == TransactionStatus.PENDING -> PendingAmber
        transaction.type == TransactionType.INCOME -> IncomeGreen
        transaction.type == TransactionType.TRANSFER -> TransferBlue
        else -> MaterialTheme.colorScheme.onSurface
    }

    val amountPrefix = when (transaction.type) {
        TransactionType.INCOME -> "+"
        TransactionType.TRANSFER -> ""
        TransactionType.EXPENSE -> "-"
    }

    val amountText = if (transaction.isAmountUnclear || transaction.amountCents <= 0L) {
        strings.amountUnclear
    } else {
        "$amountPrefix${MoneyFormatter.formatRm(transaction.amountCents)}"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppCorners.CardShape)
            .clickable(onClick = onClick)
            .testTag("transaction_card_${transaction.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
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

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = transaction.merchant,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (transaction.status == TransactionStatus.PENDING) {
                        Surface(
                            color = PendingContainer,
                            shape = AppCorners.BadgeShape
                        ) {
                            Text(
                                text = strings.pendingBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = PendingAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = "${strings.categoryLabel(transaction.category)} · ${strings.paymentMethodLabel(transaction.paymentMethod)} · ${
                        MalaysiaTime.formatShortDateTime(transaction.timestampMillis)
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(5.dp))

                SourceTagChip(
                    source = transaction.source,
                    hasReceipt = !transaction.receiptImageUri.isNullOrBlank()
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = amountText,
                    fontFamily = MonoAmountFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = amountColor
                )
                if (transaction.type == TransactionType.TRANSFER) {
                    Text(
                        text = strings.excludedFromExpense,
                        style = MaterialTheme.typography.labelSmall,
                        color = TransferBlue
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
    val strings = LocalAppStrings.current
    AsyncImage(
        model = Uri.parse(uriString),
        contentDescription = strings.receiptPreviewDesc,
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
    transparencyPercent: Int = 35,
    onAttachToExisting: () -> Unit,
    onSaveAsSeparate: () -> Unit,
    onDismiss: () -> Unit
) {
    val existing = pending.duplicate
    val strings = LocalAppStrings.current
    val palette = rememberChromeGlassPalette(transparencyPercent = transparencyPercent)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        LiquidGlassSurface(
            palette = palette,
            transparencyPercent = transparencyPercent,
            shape = AppCorners.HeroShape,
            elevation = 14.dp,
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
                            .background(PendingContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = PendingAmber
                        )
                    }
                    Text(
                        text = strings.duplicateTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.contentPrimary
                    )
                }

                Text(
                    text = strings.duplicateBody(existing.matchReason),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.contentSecondary
                )

                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    shape = AppCorners.ControlShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${strings.duplicateExistingPrefix} · ${strings.sourceLabel(existing.source)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${existing.merchant} · ${MoneyFormatter.formatRm(existing.amountCents)}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "${strings.paymentMethodLabel(existing.paymentMethod)} · ${MalaysiaTime.formatFullDateTime(existing.timestampMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!existing.transactionRef.isNullOrBlank()) {
                            Text(
                                text = "${strings.duplicateTxRefPrefix}${existing.transactionRef}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.contentSecondary.copy(alpha = 0.2f))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAttachToExisting,
                        shape = AppCorners.ControlShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("attach_to_existing_button")
                    ) {
                        Text(strings.duplicateAttachBtn)
                    }
                    OutlinedButton(
                        onClick = onSaveAsSeparate,
                        shape = AppCorners.ControlShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_separate_button")
                    ) {
                        Text(strings.duplicateSeparateBtn)
                    }
                }
            }
        }
    }
}
