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
import com.example.notification.PaymentNotificationListenerService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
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
}
