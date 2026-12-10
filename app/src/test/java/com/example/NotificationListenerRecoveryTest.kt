package com.example

import android.app.Notification
import android.content.ComponentName
import android.os.Process
import android.provider.Settings
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.ConfirmByIdOutcome
import com.example.data.SettingsRepository
import com.example.data.TransactionRepository
import com.example.domain.CanonicalReasons
import com.example.domain.LedgerTime
import com.example.domain.LocalNotificationParser
import com.example.domain.NotificationBlockMatcher
import com.example.domain.NotificationBlockRule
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
import org.junit.Assert.assertFalse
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

    @Test
    fun `all non-empty notifications from monitored apps are retained as pending bills without duplicates`() {
        val controller = Robolectric.buildService(PaymentNotificationListenerService::class.java).create()
        val service = controller.get()
        val listener = Shadow.extract<ShadowNotificationListenerService>(service)
        val resolver = service.contentResolver
        val key = "enabled_notification_listeners"
        val original = Settings.Secure.getString(resolver, key)
        val now = LedgerTime.nowMillis()
        val monitoredPkg = "my.com.tngdigital.ewallet"
        val unselectedPkg = "com.unselected.wallet"

        fun notif(id: Int, pkg: String, title: String, text: String, postTime: Long): StatusBarNotification {
            val n = Notification.Builder(service, "general")
                .setContentTitle(title)
                .setContentText(text)
                .build()
            return StatusBarNotification(pkg, pkg, id, null, 10_000, 0, 0, n, Process.myUserHandle(), postTime)
        }

        val dao = AppDatabase.getInstance(service).transactionDao()
        try {
            Settings.Secure.putString(resolver, key, ComponentName(service, service.javaClass).flattenToString())
            service.onListenerConnected()

            // Non-standard alert, promo/OTP, and unselected package notifications
            listener.addActiveNotification(
                notif(101, monitoredPkg, "TNG Card Alert", "Card movement detected for RM42.00 at Tea House", now - 30_000L)
            )
            listener.addActiveNotification(
                notif(102, monitoredPkg, "TAC", "Your OTP is 884210. Do not share.", now - 20_000L)
            )
            listener.addActiveNotification(
                notif(103, unselectedPkg, "Promo", "Unmonitored app promo RM10.00", now - 10_000L)
            )

            val firstScan = runBlocking { PaymentNotificationListenerService.scanActiveNotificationsNow(service) }
            assertTrue(firstScan is NotificationScanOutcome.Scanned)
            firstScan as NotificationScanOutcome.Scanned
            assertEquals(2, firstScan.inspectedCount)
            assertEquals(2, firstScan.recordedCount)

            val secondScan = runBlocking { PaymentNotificationListenerService.scanActiveNotificationsNow(service) }
            secondScan as NotificationScanOutcome.Scanned
            assertEquals(2, secondScan.inspectedCount)
            assertEquals(0, secondScan.recordedCount)
            assertEquals(2, secondScan.existingCount)

            val saved = runBlocking { dao.getAllSnapshot() }
            assertEquals(2, saved.size)
            assertTrue(saved.all { it.status == TransactionStatus.PENDING })
            assertTrue(saved.all { it.needsReviewReason == CanonicalReasons.RETAINED_NOTIFICATION })

            val cardAlert = saved.first { it.merchant == "TNG Card Alert" }
            assertEquals(4200L, cardAlert.amountCents)
            assertFalse(cardAlert.isAmountUnclear)
            assertTrue(cardAlert.isStatusUnclear)
            assertFalse(cardAlert.canQuickConfirm())

            val otpAlert = saved.first { it.merchant == "TAC" }
            assertEquals(0L, otpAlert.amountCents)
            assertTrue(otpAlert.isAmountUnclear)
            assertFalse(otpAlert.canQuickConfirm())

            val repo = TransactionRepository(dao)
            val quickConfirmOutcome = runBlocking { repo.confirmPendingByIdIfEligible(cardAlert.id) }
            assertTrue(quickConfirmOutcome is ConfirmByIdOutcome.RequiresReview)
        } finally {
            Settings.Secure.putString(resolver, key, original)
            controller.destroy()
        }
    }

    @Test
    fun `blocked notification rule skips identical incoming notification and resumes after rule deletion`() {
        val controller = Robolectric.buildService(PaymentNotificationListenerService::class.java).create()
        val service = controller.get()
        val listener = Shadow.extract<ShadowNotificationListenerService>(service)
        val resolver = service.contentResolver
        val key = "enabled_notification_listeners"
        val original = Settings.Secure.getString(resolver, key)
        val now = LedgerTime.nowMillis()
        val pkg = "my.com.tngdigital.ewallet"
        val title = "TAC Alert"
        val body = "Your TAC is 445566. Do not share."
        val ruleId = "test-block-rule-1"
        val settingsRepo = SettingsRepository(service)

        fun buildSbn(id: Int, msgTitle: String, msgBody: String, postTime: Long): StatusBarNotification {
            val n = Notification.Builder(service, "general")
                .setContentTitle(msgTitle)
                .setContentText(msgBody)
                .build()
            return StatusBarNotification(pkg, pkg, id, null, 10_000, 0, 0, n, Process.myUserHandle(), postTime)
        }

        val dao = AppDatabase.getInstance(service).transactionDao()
        try {
            Settings.Secure.putString(resolver, key, ComponentName(service, service.javaClass).flattenToString())
            service.onListenerConnected()

            listener.addActiveNotification(buildSbn(201, title, body, now - 20_000L))
            val firstScan = runBlocking { PaymentNotificationListenerService.scanActiveNotificationsNow(service) }
            firstScan as NotificationScanOutcome.Scanned
            assertEquals(1, firstScan.recordedCount)

            val savedPending = runBlocking { dao.getAllSnapshot() }.single()
            val rule = NotificationBlockRule(
                id = ruleId,
                messagePattern = NotificationBlockMatcher.normalizeMessage(savedPending.note),
                packageName = pkg,
                appLabel = savedPending.paymentMethod,
                exactHash = savedPending.notificationTextHash
            )
            runBlocking {
                settingsRepo.addBlockedNotificationRule(rule)
                dao.deleteById(savedPending.id)
            }
            assertTrue(runBlocking { dao.getAllSnapshot() }.isEmpty())

            // Re-post an identical notification -> must not be recorded again
            listener.addActiveNotification(buildSbn(202, title, body, now - 10_000L))
            val blockedScan = runBlocking { PaymentNotificationListenerService.scanActiveNotificationsNow(service) }
            blockedScan as NotificationScanOutcome.Scanned
            assertEquals(0, blockedScan.recordedCount)
            assertTrue(runBlocking { dao.getAllSnapshot() }.isEmpty())

            // Delete rule -> notification is recorded into pending again
            runBlocking { settingsRepo.removeBlockedNotificationRule(ruleId) }
            val afterDeleteScan = runBlocking { PaymentNotificationListenerService.scanActiveNotificationsNow(service) }
            afterDeleteScan as NotificationScanOutcome.Scanned
            assertTrue(afterDeleteScan.recordedCount >= 1)
            assertTrue(runBlocking { dao.getAllSnapshot() }.isNotEmpty())
        } finally {
            runBlocking { settingsRepo.removeBlockedNotificationRule(ruleId) }
            Settings.Secure.putString(resolver, key, original)
            controller.destroy()
        }
    }

    @Test
    fun `editing a blocked notification rule updates which notification is skipped`() {
        val controller = Robolectric.buildService(PaymentNotificationListenerService::class.java).create()
        val service = controller.get()
        val listener = Shadow.extract<ShadowNotificationListenerService>(service)
        val resolver = service.contentResolver
        val key = "enabled_notification_listeners"
        val original = Settings.Secure.getString(resolver, key)
        val now = LedgerTime.nowMillis()
        val pkg = "my.com.tngdigital.ewallet"
        val ruleId = "test-block-rule-2"
        val settingsRepo = SettingsRepository(service)

        fun buildSbn(id: Int, msgTitle: String, msgBody: String, postTime: Long): StatusBarNotification {
            val n = Notification.Builder(service, "general")
                .setContentTitle(msgTitle)
                .setContentText(msgBody)
                .build()
            return StatusBarNotification(pkg, pkg, id, null, 10_000, 0, 0, n, Process.myUserHandle(), postTime)
        }

        val dao = AppDatabase.getInstance(service).transactionDao()
        try {
            Settings.Secure.putString(resolver, key, ComponentName(service, service.javaClass).flattenToString())
            service.onListenerConnected()

            val oldMessage = LocalNotificationParser.buildCombinedMessage("Old Promo", "Save RM5 today", null)!!
            val oldHash = LocalNotificationParser.computeTextHash(pkg, oldMessage)
            runBlocking {
                settingsRepo.addBlockedNotificationRule(
                    NotificationBlockRule(
                        id = ruleId,
                        messagePattern = oldMessage,
                        packageName = pkg,
                        appLabel = "Touch 'n Go eWallet",
                        exactHash = oldHash
                    )
                )
                val newMessage = LocalNotificationParser.buildCombinedMessage("New Promo", "RM10 voucher awaiting", null)!!
                settingsRepo.updateBlockedNotificationRule(
                    id = ruleId,
                    messagePattern = newMessage,
                    packageName = pkg,
                    appLabel = "Touch 'n Go eWallet"
                )
            }

            listener.addActiveNotification(buildSbn(301, "New Promo", "RM10 voucher awaiting", now - 10_000L))
            listener.addActiveNotification(buildSbn(302, "Old Promo", "Save RM5 today", now - 5_000L))
            val scan = runBlocking { PaymentNotificationListenerService.scanActiveNotificationsNow(service) }
            scan as NotificationScanOutcome.Scanned
            assertEquals(1, scan.recordedCount)

            val saved = runBlocking { dao.getAllSnapshot() }.single()
            assertEquals("Old Promo", saved.merchant)
        } finally {
            runBlocking { settingsRepo.removeBlockedNotificationRule(ruleId) }
            Settings.Secure.putString(resolver, key, original)
            controller.destroy()
        }
    }

    @Test
    fun `default monitored apps record tng duitnow transfer, shopeepay income, and multiline inbox notifications`() {
        val controller = Robolectric.buildService(PaymentNotificationListenerService::class.java).create()
        val service = controller.get()
        val listener = Shadow.extract<ShadowNotificationListenerService>(service)
        val resolver = service.contentResolver
        val key = "enabled_notification_listeners"
        val original = Settings.Secure.getString(resolver, key)
        val now = LedgerTime.nowMillis()

        fun buildSbn(id: Int, pkg: String, title: String, text: String?, postTime: Long): StatusBarNotification {
            val n = Notification.Builder(service, "general")
                .setContentTitle(title)
                .setContentText(text)
                .build()
            return StatusBarNotification(pkg, pkg, id, null, 10_000, 0, 0, n, Process.myUserHandle(), postTime)
        }

        val multiLineNotification = Notification.Builder(service, "general")
            .setContentTitle("ShopeePay")
            .setStyle(
                Notification.InboxStyle()
                    .addLine("已收到ShopeePay")
                    .addLine("已收到 RM25.00")
            )
            .build()
        val multiLineSbn = StatusBarNotification(
            "com.shopeepay.my", "com.shopeepay.my", 403, null, 10_000, 0, 0,
            multiLineNotification, Process.myUserHandle(), now - 5_000L
        )

        val dao = AppDatabase.getInstance(service).transactionDao()
        try {
            Settings.Secure.putString(resolver, key, ComponentName(service, service.javaClass).flattenToString())
            service.onListenerConnected()

            listener.addActiveNotification(
                buildSbn(401, "my.com.tngdigital.ewallet", "DuitNow转账成功", null, now - 15_000L)
            )
            listener.addActiveNotification(
                buildSbn(402, "com.shopee.my", "已收到ShopeePay", null, now - 10_000L)
            )
            listener.addActiveNotification(multiLineSbn)

            val scan = runBlocking { PaymentNotificationListenerService.scanActiveNotificationsNow(service) }
            scan as NotificationScanOutcome.Scanned
            assertEquals(3, scan.inspectedCount)
            assertEquals(3, scan.recordedCount)

            val saved = runBlocking { dao.getAllSnapshot() }
            assertEquals(3, saved.size)
            assertTrue(saved.any { it.paymentMethod == "Touch 'n Go eWallet" && it.merchant == "DuitNow 转账" && it.status == TransactionStatus.PENDING })
            assertTrue(saved.any { it.paymentMethod == "ShopeePay" && it.type == com.example.domain.TransactionType.INCOME && it.amountCents == 0L && it.status == TransactionStatus.PENDING })
            assertTrue(saved.any { it.paymentMethod == "ShopeePay" && it.type == com.example.domain.TransactionType.INCOME && it.amountCents == 2500L && it.status == TransactionStatus.POSTED })
        } finally {
            Settings.Secure.putString(resolver, key, original)
            controller.destroy()
        }
    }

    @Test
    fun `pending notifications matching already auto-recorded bills are skipped before entering pending queue`() {
        val controller = Robolectric.buildService(PaymentNotificationListenerService::class.java).create()
        val service = controller.get()
        val listener = Shadow.extract<ShadowNotificationListenerService>(service)
        val resolver = service.contentResolver
        val key = "enabled_notification_listeners"
        val original = Settings.Secure.getString(resolver, key)
        val now = LedgerTime.nowMillis()

        fun buildSbn(id: Int, pkg: String, title: String, text: String, postTime: Long): StatusBarNotification {
            val n = Notification.Builder(service, "payment")
                .setContentTitle(title)
                .setContentText(text)
                .build()
            return StatusBarNotification(pkg, pkg, id, null, 10_000, 0, 0, n, Process.myUserHandle(), postTime)
        }

        val dao = AppDatabase.getInstance(service).transactionDao()
        val settingsRepo = SettingsRepository(service)
        try {
            Settings.Secure.putString(resolver, key, ComponentName(service, service.javaClass).flattenToString())
            runBlocking { settingsRepo.togglePackage("com.cimb.cimbocto") }
            service.onListenerConnected()

            // 1. Auto-recorded transactions (POSTED)
            listener.addActiveNotification(
                buildSbn(501, "com.cimb.cimbocto", "CIMB OCTO", "CIMB: MYR 500.00 was charged to your card ending 1234 at Ahmad on 09/12.", now - 40_000L)
            )
            listener.addActiveNotification(
                buildSbn(502, "my.com.tngdigital.ewallet", "Payment Successful", "You paid RM15.00 to Mixue", now - 30_000L)
            )
            listener.addActiveNotification(
                buildSbn(503, "com.shopeepay.my", "ShopeePay", "已收到ShopeePay 已收到 RM25.00", now - 20_000L)
            )

            val initialScan = runBlocking { PaymentNotificationListenerService.scanActiveNotificationsNow(service) }
            initialScan as NotificationScanOutcome.Scanned
            assertEquals(3, initialScan.recordedCount)

            // 2. Follow-up notifications that would normally enter PENDING:
            // - SecureTAC prompt for the already-posted RM500.00 Ahmad CIMB charge
            // - Identical Mixue payment re-posted with different notification ID & timestamp
            // - Retained card movement alert for RM15.00 at Mixue
            // - Amountless Shopee summary echo right after ShopeePay RM25.00 posted
            // - A genuine different Mixue transaction with a distinct Ref -> MUST be recorded!
            listener.addActiveNotification(
                buildSbn(511, "com.cimb.cimbocto", "CIMB OCTO", "Please approve your transaction of RM500.00 to Ahmad. Tap to view SecureTAC.", now - 15_000L)
            )
            listener.addActiveNotification(
                buildSbn(512, "my.com.tngdigital.ewallet", "Payment Successful", "You paid RM15.00 to Mixue", now - 10_000L)
            )
            listener.addActiveNotification(
                buildSbn(513, "my.com.tngdigital.ewallet", "TNG Card Alert", "Card movement detected for RM15.00 at Mixue", now - 8_000L)
            )
            listener.addActiveNotification(
                buildSbn(514, "com.shopee.my", "已收到ShopeePay", "已收到ShopeePay", now - 5_000L)
            )
            listener.addActiveNotification(
                buildSbn(515, "my.com.tngdigital.ewallet", "Payment Successful", "You paid RM15.00 to Mixue. Ref: TNGNEW99", now - 2_000L)
            )

            val followUpScan = runBlocking { PaymentNotificationListenerService.scanActiveNotificationsNow(service) }
            followUpScan as NotificationScanOutcome.Scanned
            assertEquals(1, followUpScan.recordedCount)

            val all = runBlocking { dao.getAllSnapshot() }
            assertEquals(4, all.size)
            assertEquals(0, all.count { it.status == TransactionStatus.PENDING })
            assertTrue(all.any { it.transactionRef == "TNGNEW99" && it.status == TransactionStatus.POSTED })
        } finally {
            runBlocking { settingsRepo.resetDefaultPackages() }
            Settings.Secure.putString(resolver, key, original)
            controller.destroy()
        }
    }
}
