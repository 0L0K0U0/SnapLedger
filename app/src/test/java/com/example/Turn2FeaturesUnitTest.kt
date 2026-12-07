package com.example

import com.example.data.AutoRecordSettings
import com.example.data.TransactionEntity
import com.example.domain.AiProvider
import com.example.domain.AppLanguage
import com.example.domain.MalaysiaTime
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.domain.WidgetDataCalculator
import com.example.ui.components.FloatingNavController
import com.example.ui.i18n.stringsForLanguage
import com.example.ui.screens.SettingsSubPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class Turn2FeaturesUnitTest {

    @Test
    fun `floating nav full required path bills scroll collapse switch to stats stay collapsed then swipe top expand`() {
        val nav = FloatingNavController()
        assertFalse(nav.isCollapsed)
        assertFalse(nav.isMenuOpen)

        // 1. User scrolls down in Bills page (finger moves up beyond 44dp threshold)
        nav.onTouchStart()
        nav.onDragDeltaDp(-24f)
        assertFalse(nav.isCollapsed)
        nav.onDragDeltaDp(-28f) // total -52dp >= 44dp
        assertTrue(nav.isCollapsed)
        assertFalse(nav.isMenuOpen)

        // 2. User taps collapsed circular button -> popup menu opens
        nav.onCollapsedButtonClick()
        assertTrue(nav.isCollapsed)
        assertTrue(nav.isMenuOpen)

        // 3. User selects Stats tab from popup menu -> menu closes, button MUST stay collapsed
        nav.onSelectTabFromMenu()
        assertFalse(nav.isMenuOpen)
        assertTrue(nav.isCollapsed)

        // 4. Micro-jitter / small downward drag below expand threshold must NOT expand nav
        nav.onTouchStart()
        nav.onDragDeltaDp(20f)
        assertTrue(nav.isCollapsed)

        // 5. Even on a short/non-scrollable Stats page, deliberate swipe toward top (> 48dp) expands nav
        nav.onTouchStart()
        nav.onDragDeltaDp(30f)
        assertTrue(nav.isCollapsed)
        nav.onDragDeltaDp(26f) // total 56dp >= 48dp
        assertFalse(nav.isCollapsed)
        assertFalse(nav.isMenuOpen)
    }

    @Test
    fun `floating nav jitter and direction reversal do not cause repeated morphing`() {
        val nav = FloatingNavController()

        // Oscillating finger jitter inside a single touch gesture
        nav.onTouchStart()
        nav.onDragDeltaDp(-18f)
        nav.onDragDeltaDp(16f) // > 12dp reversal resets accumulatedUpDp
        nav.onDragDeltaDp(-20f)
        assertFalse(nav.isCollapsed)

        // Single touch crossing collapse threshold stays collapsed even with immediate opposite motion
        nav.onTouchStart()
        nav.onDragDeltaDp(-55f)
        assertTrue(nav.isCollapsed)
        nav.onDragDeltaDp(80f) // same touch gesture shouldn't bounce right back open
        assertTrue(nav.isCollapsed)
    }

    @Test
    fun `widget calculator computes today and 7 day totals while excluding pending and transfers`() {
        val today = LocalDate.of(2026, 12, 7)
        fun atDay(daysAgo: Long, hour: Int = 12): Long =
            today.minusDays(daysAgo).atTime(hour, 0).atZone(MalaysiaTime.ZONE_ID).toInstant().toEpochMilli()

        val txns = listOf(
            // Today posted expense: RM12.50 + RM3.00 = RM15.50
            TransactionEntity(
                id = 1,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.POSTED,
                amountCents = 1250L,
                merchant = "ABC Mamak",
                category = "餐饮",
                paymentMethod = "Touch 'n Go eWallet",
                timestampMillis = atDay(0, 13),
                source = RecordSource.NOTIFICATION
            ),
            TransactionEntity(
                id = 2,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.POSTED,
                amountCents = 300L,
                merchant = "停车费",
                category = "交通",
                paymentMethod = "现金",
                timestampMillis = atDay(0, 15),
                source = RecordSource.MANUAL
            ),
            // Today transfer (e-wallet reload) MUST be excluded from expense stats
            TransactionEntity(
                id = 3,
                type = TransactionType.TRANSFER,
                status = TransactionStatus.POSTED,
                amountCents = 10000L,
                merchant = "Touch 'n Go 充值",
                category = "充值转账",
                paymentMethod = "Maybank MAE",
                timestampMillis = atDay(0, 10),
                source = RecordSource.NOTIFICATION
            ),
            // Today pending expense MUST be excluded from expense stats, included in pending widget
            TransactionEntity(
                id = 4,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.PENDING,
                amountCents = 2890L,
                merchant = "Village Grocer",
                category = "日用",
                paymentMethod = "Maybank MAE",
                timestampMillis = atDay(0, 16),
                source = RecordSource.NOTIFICATION
            ),
            // Older pending with unclear amount
            TransactionEntity(
                id = 5,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.PENDING,
                amountCents = 0L,
                merchant = "Grab",
                category = "交通",
                paymentMethod = "GrabPay",
                timestampMillis = atDay(1, 9),
                source = RecordSource.NOTIFICATION,
                isAmountUnclear = true
            ),
            // 3 days ago posted expense: RM20.00
            TransactionEntity(
                id = 6,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.POSTED,
                amountCents = 2000L,
                merchant = "Kopitiam",
                category = "餐饮",
                paymentMethod = "现金",
                timestampMillis = atDay(3, 8),
                source = RecordSource.MANUAL
            ),
            // 8 days ago (outside 7-day window): RM50.00
            TransactionEntity(
                id = 7,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.POSTED,
                amountCents = 5000L,
                merchant = "Old Mall",
                category = "购物",
                paymentMethod = "银行卡",
                timestampMillis = atDay(8, 12),
                source = RecordSource.RECEIPT
            )
        )

        val snapshot = WidgetDataCalculator.compute(txns, today)

        assertEquals(1550L, snapshot.todayExpenseCents)
        assertEquals(2, snapshot.todayExpenseCount)

        assertEquals(7, snapshot.last7Days.size)
        assertTrue(snapshot.last7Days.last().isToday)
        assertEquals("今", snapshot.last7Days.last().shortLabel)
        assertEquals(1550L, snapshot.last7Days.last().expenseCents)
        assertEquals(3550L, snapshot.sevenDayTotalCents) // 1550 + 2000

        assertEquals(2, snapshot.pendingCount)
        assertEquals("Village Grocer", snapshot.latestPendingMerchant)
        assertEquals(2890L, snapshot.latestPendingAmountCents)
        assertFalse(snapshot.latestPendingUnclear)
    }

    @Test
    fun `widget calculator shows cleared pending state when no pending bills exist`() {
        val today = LocalDate.of(2026, 12, 7)
        val snapshot = WidgetDataCalculator.compute(emptyList(), today)

        assertEquals(0, snapshot.pendingCount)
        assertNull(snapshot.latestPendingMerchant)
        assertNull(snapshot.latestPendingAmountCents)
        assertEquals(0L, snapshot.todayExpenseCents)
        assertEquals(7, snapshot.last7Days.size)
        assertEquals(0L, snapshot.sevenDayTotalCents)
    }

    @Test
    fun `default glass transparency is 35 percent and widget amount is visible`() {
        val defaults = AutoRecordSettings()
        assertEquals(35, defaults.glassTransparencyPercent)
        assertFalse(defaults.hideWidgetAmount)
        assertEquals(AppLanguage.ZH, defaults.language)
    }

    @Test
    fun `trilingual strings cover zh en ms and widget bar labels`() {
        val zh = stringsForLanguage(AppLanguage.ZH)
        val en = stringsForLanguage(AppLanguage.EN)
        val ms = stringsForLanguage(AppLanguage.MS)

        assertEquals("随手记", zh.appBrandTitle)
        assertEquals("SnapLedger", en.appBrandTitle)
        assertEquals("SnapLedger", ms.appBrandTitle)

        assertEquals("餐饮", zh.categoryLabel("餐饮"))
        assertEquals("Food & Dining", en.categoryLabel("餐饮"))
        assertEquals("Makanan", ms.categoryLabel("餐饮"))

        assertEquals(4, SettingsSubPage.entries.size)
        assertTrue(SettingsSubPage.MONITORED_APPS in SettingsSubPage.entries)
        assertTrue(SettingsSubPage.LANGUAGE in SettingsSubPage.entries)
        assertTrue(SettingsSubPage.GEMINI_API_KEY in SettingsSubPage.entries)
        AiProvider.entries.forEach { provider ->
            assertEquals(4, zh.apiKeyTutorialStepsFor(provider).size)
            assertEquals(4, en.apiKeyTutorialStepsFor(provider).size)
            assertEquals(4, ms.apiKeyTutorialStepsFor(provider).size)
        }

        val today = LocalDate.of(2026, 12, 7)
        val enSnapshot = WidgetDataCalculator.compute(emptyList(), today, AppLanguage.EN)
        val msSnapshot = WidgetDataCalculator.compute(emptyList(), today, AppLanguage.MS)
        assertEquals("Today", enSnapshot.last7Days.last().shortLabel)
        assertEquals("Kini", msSnapshot.last7Days.last().shortLabel)
    }
}
