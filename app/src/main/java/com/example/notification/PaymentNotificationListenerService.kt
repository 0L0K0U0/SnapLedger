package com.example.notification

import android.Manifest
import android.app.Notification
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
import com.example.domain.MalaysiaTime
import com.example.domain.NotificationParseOutcome
import com.example.domain.TransactionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val TAG = "PaymentNotifListener"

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

    private val settingsRepository by lazy { SettingsRepository(applicationContext) }
    private val transactionRepository by lazy {
        TransactionRepository(AppDatabase.getInstance(applicationContext).transactionDao())
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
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
        val postTime = sbn.postTime.takeIf { it > 0L } ?: MalaysiaTime.nowMillis()
        val notificationKey = "$pkg|${sbn.key}|${sbn.id}"

        serviceScope.launch {
            try {
                val settings = settingsRepository.getCurrentSettings()
                if (!settings.enabled) {
                    return@launch
                }
                if (pkg !in settings.selectedPackages) {
                    return@launch
                }

                val appLabel = resolveAppLabel(pkg)
                // Strictly local on-device parsing; raw notification text never leaves the device
                when (
                    val outcome = LocalNotificationParser.parse(
                        packageName = pkg,
                        title = title,
                        text = text,
                        bigText = bigText,
                        postTimeMillis = postTime,
                        appLabel = appLabel
                    )
                ) {
                    is NotificationParseOutcome.Ignored -> {
                        Log.d(TAG, "Ignored notification from $pkg: ${outcome.reason}")
                    }
                    is NotificationParseOutcome.ParsedTransaction -> {
                        val ingestOutcome = transactionRepository.ingestNotificationWithOutcome(
                            parsed = outcome,
                            notificationKey = notificationKey,
                            mode = settings.mode
                        )
                        if (ingestOutcome != null) {
                            if (ingestOutcome.status == TransactionStatus.PENDING) {
                                val displayConfig = com.example.ui.i18n.DisplayConfigResolver.resolve(
                                    applicationContext,
                                    settings
                                )
                                PendingTransactionNotifier.notifyPendingTransaction(
                                    context = applicationContext,
                                    entity = ingestOutcome.entity,
                                    config = displayConfig
                                )
                            } else {
                                PendingTransactionNotifier.cancelForTransaction(
                                    context = applicationContext,
                                    transactionId = ingestOutcome.transactionId
                                )
                            }
                        }
                        com.example.widget.WidgetUpdater.refreshAllAsync(applicationContext)
                        Log.d(TAG, "Ingested local notification transaction id=${ingestOutcome?.transactionId} status=${ingestOutcome?.status} from $pkg")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process notification from $pkg", e)
            }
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
        super.onDestroy()
        serviceScope.cancel()
    }
}
