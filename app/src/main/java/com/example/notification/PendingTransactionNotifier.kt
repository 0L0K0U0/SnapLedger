package com.example.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.TransactionEntity
import com.example.domain.AppLanguage
import com.example.domain.MoneyFormatter
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.stringsForLanguage
import com.example.widget.WidgetIntents

internal data class PendingNotificationContent(
    val title: String,
    val body: String,
    val canQuickConfirm: Boolean
)

object PendingTransactionNotifier {

    const val CHANNEL_ID = "snapledger_pending_confirm"
    private const val NOTIFICATION_ID_OFFSET = 20_000

    fun notificationIdFor(transactionId: Long): Int =
        NOTIFICATION_ID_OFFSET + ((transactionId and 0x7FFFFFFFL) % 1_000_000L).toInt()

    internal fun buildContent(
        entity: TransactionEntity,
        strings: AppStrings
    ): PendingNotificationContent {
        val canQuickConfirm = entity.canQuickConfirm()
        return if (canQuickConfirm) {
            val typeLabel = strings.typeLabel(entity.type)
            val amountLabel = MoneyFormatter.formatRm(entity.amountCents)
            PendingNotificationContent(
                title = "${entity.paymentMethod} · $typeLabel $amountLabel",
                body = entity.merchant.ifBlank { strings.pendingNotification.readyToConfirmHint },
                canQuickConfirm = true
            )
        } else {
            PendingNotificationContent(
                title = strings.pendingNotification.reviewTitle(entity.paymentMethod),
                body = entity.needsReviewReason ?: entity.merchant.ifBlank { strings.pendingNotification.readyToConfirmHint },
                canQuickConfirm = false
            )
        }
    }

    fun ensureChannel(context: Context, strings: AppStrings) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    strings.pendingNotification.channelName,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = strings.pendingNotification.channelDesc
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun notifyPendingTransaction(
        context: Context,
        entity: TransactionEntity,
        language: AppLanguage
    ) {
        if (!NotificationPermissionHelper.canPostNotifications(context)) return

        val transactionId = entity.id
        val strings = stringsForLanguage(language)
        ensureChannel(context, strings)
        val content = buildContent(entity, strings)

        val detailPendingIntent = createDetailPendingIntent(context, transactionId)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setOngoing(false)
            .setContentIntent(detailPendingIntent)

        if (content.canQuickConfirm) {
            val confirmPendingIntent = createConfirmPendingIntent(context, transactionId)
            builder
                .addAction(0, strings.pendingNotification.confirmAction, confirmPendingIntent)
                .addAction(0, strings.pendingNotification.viewDetailsAction, detailPendingIntent)
        } else {
            builder.addAction(0, strings.pendingNotification.reviewAction, detailPendingIntent)
        }

        try {
            NotificationManagerCompat.from(context).notify(notificationIdFor(transactionId), builder.build())
        } catch (_: SecurityException) {
            // User revoked POST_NOTIFICATIONS; pending transaction remains safely stored in-app.
        }
    }

    fun cancelForTransaction(context: Context, transactionId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdFor(transactionId))
    }

    private fun createDetailPendingIntent(context: Context, transactionId: Long): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            data = Uri.parse("snapledger://pending/$transactionId/detail")
            putExtra(WidgetIntents.EXTRA_WIDGET_ACTION, WidgetIntents.ACTION_OPEN_PENDING_TX)
            putExtra(WidgetIntents.EXTRA_PENDING_TX_ID, transactionId)
        }
        return PendingIntent.getActivity(
            context,
            ((transactionId * 4L + 1L) and 0x7FFFFFFFL).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createConfirmPendingIntent(context: Context, transactionId: Long): PendingIntent {
        val intent = Intent(context, PendingTransactionActionReceiver::class.java).apply {
            action = PendingTransactionActionReceiver.ACTION_CONFIRM_PENDING
            data = Uri.parse("snapledger://pending/$transactionId/confirm")
            putExtra(PendingTransactionActionReceiver.EXTRA_TRANSACTION_ID, transactionId)
        }
        return PendingIntent.getBroadcast(
            context,
            ((transactionId * 4L + 2L) and 0x7FFFFFFFL).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
