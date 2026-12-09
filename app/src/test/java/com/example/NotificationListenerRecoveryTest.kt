package com.example

import android.app.Notification
import android.content.ComponentName
import android.os.Process
import android.provider.Settings
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.domain.LedgerTime
import com.example.domain.TransactionStatus
import com.example.notification.NotificationScanOutcome
import com.example.notification.PaymentNotificationListenerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowNotificationListenerService

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationListenerRecoveryTest {
    @Before
    fun resetDatabase() {
        runBlocking(Dispatchers.IO) {
            AppDatabase.getInstance(ApplicationProvider.getApplicationContext()).clearAllTables()
        }
    }

    @Test
    fun `reconnect recovers recent active payments once and continues receiving live payments`() {
        val controller = Robolectric.buildService(PaymentNotificationListenerService::class.java).create()
        val service = controller.get()
        val listener = Shadow.extract<ShadowNotificationListenerService>(service)
        val now = LedgerTime.nowMillis()
        val pkg = "my.com.tngdigital.ewallet"
        fun payment(id: Int, postTime: Long, body: String, packageName: String = pkg): StatusBarNotification {
            val notification = Notification.Builder(service, "payment")
                .setContentTitle("Payment Successful")
                .setContentText(body)
                .build()
            return StatusBarNotification(
                packageName, packageName, id, null, 10_000, 0, 0,
                notification, Process.myUserHandle(), postTime
            )
        }

        val dao = AppDatabase.getInstance(ApplicationProvider.getApplicationContext()).transactionDao()
        try {
            val missed = payment(1, now - 60_000L, "You paid RM12.50 to ABC Mamak.")
            listener.addActiveNotification(missed)
            listener.addActiveNotification(
                payment(2, now - 25L * 60 * 60 * 1_000, "You paid RM9.00 to Kopi Shop.")
            )
            listener.addActiveNotification(
                payment(3, now - 120_000L, "You paid RM8.00 to Shop.", "com.unselected.wallet")
            )

            service.onListenerConnected()
            service.onListenerConnected()
            service.onNotificationPosted(missed)
            val malformed = payment(5, now, "Unreadable")
            malformed.notification.extras.putCharSequence(
                Notification.EXTRA_TEXT,
                object : CharSequence by "Unreadable" {
                    override fun toString(): String = throw android.os.BadParcelableException("Unreadable text")
                }
            )
            service.onNotificationPosted(malformed)
            service.onNotificationPosted(payment(4, now, "You paid RM3.00 to Book Shop. Ref: TNG999"))

            val saved = runBlocking {
                withTimeout(10_000) {
                    dao.observeAll().first { bills -> bills.any { it.transactionRef == "TNG999" } }
                }
            }
            assertEquals(listOf(300L, 1250L), saved.map { it.amountCents })
            assertEquals(listOf(now, now - 60_000L), saved.map { it.timestampMillis })
            assertEquals(listOf(TransactionStatus.POSTED, TransactionStatus.POSTED), saved.map { it.status })
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun `disconnection requests a new binding only while notification access is enabled`() {
        val controller = Robolectric.buildService(PaymentNotificationListenerService::class.java).create()
        val service = controller.get()
        val resolver = service.contentResolver
        val key = "enabled_notification_listeners"
        val original = Settings.Secure.getString(resolver, key)
        try {
            val before = ShadowNotificationListenerService.getRebindRequestCount()
            Settings.Secure.putString(resolver, key, "")
            service.onListenerDisconnected()
            assertEquals(before, ShadowNotificationListenerService.getRebindRequestCount())

            Settings.Secure.putString(resolver, key, ComponentName(service, service.javaClass).flattenToString())
            service.onListenerDisconnected()
            assertEquals(before + 1, ShadowNotificationListenerService.getRebindRequestCount())
        } finally {
            Settings.Secure.putString(resolver, key, original)
            controller.destroy()
        }
    }

    @Test
    fun `manual check scans active notifications and reports only newly recorded bills`() {
        val controller = Robolectric.buildService(PaymentNotificationListenerService::class.java).create()
        val service = controller.get()
        val listener = Shadow.extract<ShadowNotificationListenerService>(service)
        val resolver = service.contentResolver
        val key = "enabled_notification_listeners"
        val original = Settings.Secure.getString(resolver, key)
        val now = LedgerTime.nowMillis()
        val pkg = "my.com.tngdigital.ewallet"
        val notification = Notification.Builder(service, "payment")
            .setContentTitle("Wallet")
            .setStyle(Notification.InboxStyle().addLine("You paid RM18.80 to Kopi Barn. Ref: MANCHECK1"))
            .build()
        val sbn = StatusBarNotification(
            pkg, pkg, 77, null, 10_000, 0, 0,
            notification, Process.myUserHandle(), now
        )
        try {
            Settings.Secure.putString(resolver, key, ComponentName(service, service.javaClass).flattenToString())
            service.onListenerConnected()
            listener.addActiveNotification(sbn)

            val firstScan = runBlocking { PaymentNotificationListenerService.scanActiveNotificationsNow(service) }
            assertTrue(firstScan is NotificationScanOutcome.Scanned)
            firstScan as NotificationScanOutcome.Scanned
            assertEquals(1, firstScan.inspectedCount)
            assertEquals(1, firstScan.recordedCount)

            val secondScan = runBlocking { PaymentNotificationListenerService.scanActiveNotificationsNow(service) }
            assertTrue(secondScan is NotificationScanOutcome.Scanned)
            secondScan as NotificationScanOutcome.Scanned
            assertEquals(1, secondScan.inspectedCount)
            assertEquals(0, secondScan.recordedCount)
            assertEquals(1, secondScan.existingCount)
            val bill = runBlocking {
                AppDatabase.getInstance(service).transactionDao().observeAll().first().single()
            }
            assertEquals(1880L, bill.amountCents)
        } finally {
            Settings.Secure.putString(resolver, key, original)
            controller.destroy()
        }
    }

    @Test
    fun `manual scan waits for listener reconnect before reporting results`() {
        val controller = Robolectric.buildService(PaymentNotificationListenerService::class.java).create()
        val service = controller.get()
        val resolver = service.contentResolver
        val key = "enabled_notification_listeners"
        val original = Settings.Secure.getString(resolver, key)
        try {
            Settings.Secure.putString(resolver, key, ComponentName(service, service.javaClass).flattenToString())
            val before = ShadowNotificationListenerService.getRebindRequestCount()
            runBlocking {
                val scan = async { PaymentNotificationListenerService.scanActiveNotificationsNow(service) }
                withTimeout(3_000) {
                    while (ShadowNotificationListenerService.getRebindRequestCount() == before) delay(10)
                }
                service.onListenerConnected()
                assertTrue(scan.await() is NotificationScanOutcome.Scanned)
            }
        } finally {
            Settings.Secure.putString(resolver, key, original)
            controller.destroy()
        }
    }
}
