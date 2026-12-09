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
import com.example.domain.CanonicalReasons
import com.example.domain.LocalNotificationParser
import com.example.domain.LedgerTime
import com.example.domain.NotificationBlockMatcher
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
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

sealed interface NotificationScanOutcome {
    data object PermissionMissing : NotificationScanOutcome
    data object AutoRecordPaused : NotificationScanOutcome
    data object ReadUnavailable : NotificationScanOutcome
    data class Scanned(
        val inspectedCount: Int,
        val recordedCount: Int,
        val existingCount: Int,
        val failedCount: Int
    ) : NotificationScanOutcome
}

class PaymentNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val notifications = Channel<StatusBarNotification>(Channel.UNLIMITED)

    private val settingsRepository by lazy { SettingsRepository(applicationContext) }
    private val transactionRepository by lazy {
        TransactionRepository(AppDatabase.getInstance(applicationContext).transactionDao())
    }

    companion object {
        private val activeService = MutableStateFlow<PaymentNotificationListenerService?>(null)

        suspend fun scanActiveNotificationsNow(context: Context): NotificationScanOutcome {
            val appContext = context.applicationContext
            if (!NotificationPermissionHelper.isNotificationListenerEnabled(appContext)) {
                return NotificationScanOutcome.PermissionMissing
            }
            val settings = SettingsRepository(appContext).getCurrentSettings()
            if (!settings.enabled) {
                return NotificationScanOutcome.AutoRecordPaused
            }
            val service = activeService.value ?: run {
                try {
                    requestRebind(ComponentName(appContext, PaymentNotificationListenerService::class.java))
                } catch (e: RuntimeException) {
                    return NotificationScanOutcome.ReadUnavailable
                }
                withTimeoutOrNull(5_000L) { activeService.filterNotNull().first() }
                    ?: return NotificationScanOutcome.ReadUnavailable
            }
            return service.scanCurrentActiveNotifications()
        }
    }

    override fun onCreate() {
        super.onCreate()
        serviceScope.launch {
            for (notification in notifications) {
                try {
                    processNotification(notification)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to process notification from ${notification.packageName}", e)
                }
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeService.value = this
        val now = LedgerTime.nowMillis()
        // Android only exposes notifications still active when the listener reconnects.
        readActiveNotifications().orEmpty()
            .filter { it.postTime in (now - RECOVERY_WINDOW_MILLIS)..(now + 60_000L) }
            .sortedBy { it.postTime }
            .forEach(::onNotificationPosted)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        activeService.compareAndSet(this, null)
        if (NotificationPermissionHelper.isNotificationListenerEnabled(this)) {
            requestRebind(ComponentName(this, PaymentNotificationListenerService::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn != null) notifications.trySend(sbn)
    }

    suspend fun scanCurrentActiveNotifications(): NotificationScanOutcome {
        val settings = settingsRepository.getCurrentSettings()
        if (!settings.enabled) return NotificationScanOutcome.AutoRecordPaused
        val now = LedgerTime.nowMillis()
        val snapshot = readActiveNotifications() ?: return NotificationScanOutcome.ReadUnavailable
        val relevant = snapshot
            .filter { sbn ->
                val pkg = sbn.packageName
                pkg != null &&
                    pkg != applicationContext.packageName &&
                    pkg in settings.selectedPackages &&
                    sbn.postTime in (now - RECOVERY_WINDOW_MILLIS)..(now + 60_000L)
            }
            .sortedBy { it.postTime }
        var recordedCount = 0
        var existingCount = 0
        var failedCount = 0
        for (sbn in relevant) {
            try {
                when (processNotification(sbn)) {
                    Delivery.NEW -> recordedCount++
                    Delivery.EXISTING -> existingCount++
                    Delivery.IGNORED -> Unit
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failedCount++
                Log.e(TAG, "Failed to scan active notification from ${sbn.packageName}", e)
            }
        }
        return NotificationScanOutcome.Scanned(
            inspectedCount = relevant.size,
            recordedCount = recordedCount,
            existingCount = existingCount,
            failedCount = failedCount
        )
    }

    private fun readActiveNotifications() = try {
        activeNotifications
    } catch (e: RuntimeException) {
        Log.w(TAG, "Cannot read active notifications", e)
        null
    }

    private enum class Delivery { NEW, EXISTING, IGNORED }

    private suspend fun processNotification(sbn: StatusBarNotification): Delivery {
        val pkg = sbn.packageName ?: return Delivery.IGNORED
        if (pkg == applicationContext.packageName) return Delivery.IGNORED

        val notification = sbn.notification ?: return Delivery.IGNORED
        // Ignore ongoing progress notifications and group summary wrappers to prevent duplicates
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return Delivery.IGNORED
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return Delivery.IGNORED

        val extras = notification.extras ?: return Delivery.IGNORED
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()
                ?.takeIf { it.isNotBlank() }
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
                ?.takeIf { it.isNotBlank() }
            ?: notification.tickerText?.toString()?.takeIf { it.isNotBlank() }
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { line -> line.isNotEmpty() } }
            ?.takeIf { it.isNotEmpty() }
            ?.joinToString(" ")
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: textLines?.let { lines ->
                listOfNotNull(text?.trim()?.takeIf { it.isNotEmpty() }, lines)
                    .distinct()
                    .joinToString(" ")
                    .trim()
            }
        val postTime = sbn.postTime.takeIf { it > 0L } ?: LedgerTime.nowMillis()
        val notificationKey = "$pkg|${sbn.key}|${sbn.id}"

        val settings = settingsRepository.getCurrentSettings()
        if (!settings.enabled || pkg !in settings.selectedPackages) return Delivery.IGNORED

        val combinedMessage = LocalNotificationParser.buildCombinedMessage(title, text, bigText)
            ?: return Delivery.IGNORED
        val textHash = LocalNotificationParser.computeTextHash(pkg, combinedMessage)
        if (NotificationBlockMatcher.isBlocked(settings.blockedNotificationRules, pkg, combinedMessage, textHash)) {
            Log.d(TAG, "Skipped blocked notification from $pkg")
            return Delivery.IGNORED
        }

        val appLabel = resolveAppLabel(pkg)
        // Strictly local on-device parsing; raw notification text never leaves the device.
        val parsedOutcome = when (
            val outcome = LocalNotificationParser.parse(
                packageName = pkg,
                title = title,
                text = text,
                bigText = bigText,
                postTimeMillis = postTime,
                appLabel = appLabel
            )
        ) {
            is NotificationParseOutcome.ParsedTransaction -> outcome
            is NotificationParseOutcome.Ignored -> {
                LocalNotificationParser.buildRetainedCandidate(
                    packageName = pkg,
                    title = title,
                    text = text,
                    bigText = bigText,
                    postTimeMillis = postTime,
                    appLabel = appLabel
                ) ?: run {
                    Log.d(TAG, "Ignored notification from $pkg: ${outcome.reason}")
                    return Delivery.IGNORED
                }
            }
        }
        val recorded = transactionRepository.ingestNotificationWithOutcome(
            parsed = parsedOutcome,
            notificationKey = notificationKey,
            mode = settings.mode
        ) ?: return Delivery.IGNORED
        if (recorded.status == TransactionStatus.PENDING) {
            if (parsedOutcome.unclearReason != CanonicalReasons.RETAINED_NOTIFICATION) {
                PendingTransactionNotifier.notifyPendingTransaction(
                    context = applicationContext,
                    entity = recorded.entity,
                    config = DisplayConfigResolver.resolve(applicationContext, settings)
                )
            }
        } else {
            PendingTransactionNotifier.cancelForTransaction(applicationContext, recorded.transactionId)
        }
        WidgetUpdater.refreshAllAsync(applicationContext)
        Log.d(TAG, "Ingested local notification transaction id=${recorded.transactionId} status=${recorded.status} from $pkg")
        return if (recorded.isNewlyRecorded) Delivery.NEW else Delivery.EXISTING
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
        activeService.compareAndSet(this, null)
        notifications.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
