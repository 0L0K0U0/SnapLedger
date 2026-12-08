package com.example.notification

import android.Manifest
import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.data.AppDatabase
import com.example.data.SettingsRepository
import com.example.data.TransactionRepository
import com.example.domain.LocalNotificationParser
import com.example.domain.LedgerTime
import com.example.domain.NotificationParseOutcome
import com.example.domain.TransactionStatus
import com.example.ui.i18n.DisplayConfigResolver
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

private const val TAG = "PaymentNotifListener"
private const val RECOVERY_WINDOW_MILLIS = 24L * 60 * 60 * 1_000

object NotificationPermissionHelper {
    fun isNotificationListenerEnabled(context: Context): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    fun isPostNotificationsGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canPostNotifications(context: Context): Boolean {
        return isPostNotificationsGranted(context) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }
}

class PaymentNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val notifications = Channel<StatusBarNotification>(Channel.UNLIMITED)

    private val settingsRepository by lazy { SettingsRepository(applicationContext) }
    private val transactionRepository by lazy {
        TransactionRepository(AppDatabase.getInstance(applicationContext).transactionDao())
    }

    override fun onCreate() {
        super.onCreate()
        serviceScope.launch {
            for (notification in notifications) {
                processNotification(notification)
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        val now = LedgerTime.nowMillis()
        // Android only exposes notifications still active when the listener reconnects.
        activeNotifications.orEmpty()
            .filter { it.postTime in (now - RECOVERY_WINDOW_MILLIS)..now }
            .sortedBy { it.postTime }
            .forEach(::onNotificationPosted)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (NotificationPermissionHelper.isNotificationListenerEnabled(this)) {
            requestRebind(ComponentName(this, PaymentNotificationListenerService::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn != null) notifications.trySend(sbn)
    }

    private suspend fun processNotification(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        if (pkg == applicationContext.packageName) return

        val notification = sbn.notification ?: return
        // Ignore ongoing progress notifications and group summary wrappers to prevent duplicates
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val postTime = sbn.postTime.takeIf { it > 0L } ?: LedgerTime.nowMillis()
        val notificationKey = "$pkg|${sbn.key}|${sbn.id}"

        try {
            val settings = settingsRepository.getCurrentSettings()
            if (!settings.enabled || pkg !in settings.selectedPackages) return

            // Strictly local on-device parsing; raw notification text never leaves the device.
            val outcome = LocalNotificationParser.parse(
                packageName = pkg,
                title = title,
                text = text,
                bigText = bigText,
                postTimeMillis = postTime,
                appLabel = resolveAppLabel(pkg)
            )
            when (outcome) {
                is NotificationParseOutcome.Ignored -> {
                    Log.d(TAG, "Ignored notification from $pkg: ${outcome.reason}")
                }
                is NotificationParseOutcome.ParsedTransaction -> {
                    val recorded = transactionRepository.ingestNotificationWithOutcome(
                        parsed = outcome,
                        notificationKey = notificationKey,
                        mode = settings.mode
                    ) ?: return
                    if (recorded.status == TransactionStatus.PENDING) {
                        PendingTransactionNotifier.notifyPendingTransaction(
                            context = applicationContext,
                            entity = recorded.entity,
                            config = DisplayConfigResolver.resolve(applicationContext, settings)
                        )
                    } else {
                        PendingTransactionNotifier.cancelForTransaction(applicationContext, recorded.transactionId)
                    }
                    WidgetUpdater.refreshAllAsync(applicationContext)
                    Log.d(TAG, "Ingested local notification transaction id=${recorded.transactionId} status=${recorded.status} from $pkg")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to process notification from $pkg", e)
        }
    }

    private fun resolveAppLabel(packageName: String): String? {
        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    override fun onDestroy() {
        notifications.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
