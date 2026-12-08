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
import com.example.domain.LedgerDisplayConfig
import com.example.domain.MoneyFormatter
import com.example.ui.i18n.AppResourceAccessor
import com.example.ui.i18n.LocalizedContextHelper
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
        appRes: AppResourceAccessor
    ): PendingNotificationContent {
        val canQuickConfirm = entity.canQuickConfirm()
        return if (canQuickConfirm) {
            val typeLabel = appRes.typeLabel(entity.type)
            val amountLabel = MoneyFormatter.format(
                amountMinor = entity.amountCents,
                currencyCode = entity.currency,
                regionLocale = appRes.config.regionLocale
            )
            PendingNotificationContent(
                title = appRes.str(R.string.notif_quick_confirm_title, entity.paymentMethod, typeLabel, amountLabel),
                body = entity.merchant.ifBlank { appRes.str(R.string.notif_ready_to_confirm_hint) },
                canQuickConfirm = true
            )
        } else {
            val reasonText = entity.needsReviewReason?.let { appRes.reviewReasonLabel(it) }
            PendingNotificationContent(
                title = appRes.str(R.string.notif_review_title, entity.paymentMethod),
                body = reasonText ?: entity.merchant.ifBlank { appRes.str(R.string.notif_ready_to_confirm_hint) },
                canQuickConfirm = false
            )
        }
    }

    fun ensureChannel(context: Context, appRes: AppResourceAccessor) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                appRes.str(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = appRes.str(R.string.notif_channel_desc)
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun notifyPendingTransaction(
        context: Context,
        entity: TransactionEntity,
        config: LedgerDisplayConfig
    ) {
        if (!NotificationPermissionHelper.canPostNotifications(context)) return

        val transactionId = entity.id
        val localizedContext = LocalizedContextHelper.createLocalizedContext(context, config.resolvedLanguage)
        val appRes = AppResourceAccessor(localizedContext, config)
        ensureChannel(localizedContext, appRes)
        val content = buildContent(entity, appRes)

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
                .addAction(0, appRes.str(R.string.notif_confirm_action), confirmPendingIntent)
                .addAction(0, appRes.str(R.string.notif_view_details_action), detailPendingIntent)
        } else {
            builder.addAction(0, appRes.str(R.string.notif_review_action), detailPendingIntent)
        }

        try {
            NotificationManagerCompat.from(context).notify(notificationIdFor(transactionId), builder.build())
        } catch (_: SecurityException) {
            // User revoked POST_NOTIFICATIONS; pending transaction remains safely stored in-app.
        }
    }

    fun notifyPendingTransaction(
        context: Context,
        entity: TransactionEntity,
        language: AppLanguage
    ) {
        val resolved = AppLanguage.resolve(language)
        val config = LedgerDisplayConfig(
            selectedLanguage = language,
            resolvedLanguage = resolved,
            languageLocale = AppLanguage.toLocale(language)
        )
        notifyPendingTransaction(context, entity, config)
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
