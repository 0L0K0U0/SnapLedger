package com.example

import com.example.data.TransactionEntity
import com.example.domain.DeduplicationEngine
import com.example.domain.LedgerQueryExecutor
import com.example.domain.LocalNotificationParser
import com.example.domain.LocalQueryParser
import com.example.domain.LocalSentenceParser
import com.example.domain.MalaysiaTime
import com.example.domain.NotificationParseOutcome
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerUnitTest {

    @Test
    fun `parse tng payment notification produces expense in catering`() {
        val outcome = LocalNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            title = "Payment Successful",
            text = "You paid RM12.50 to ABC Mamak. Ref: TNG889912"
        )
        assertTrue(outcome is NotificationParseOutcome.ParsedTransaction)
        val tx = outcome as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals(1250L, tx.amountCents)
        assertEquals("ABC Mamak", tx.merchant)
        assertEquals("餐饮", tx.category)
        assertEquals("Touch 'n Go eWallet", tx.paymentMethod)
        assertEquals("TNG889912", tx.transactionRef)
    }

    @Test
    fun `ignore otp promo and failed payment notifications`() {
        val otp = LocalNotificationParser.parse(
            packageName = "com.maybank2u.life",
            title = "TAC",
            text = "Your OTP is 884210. Do not share."
        )
        assertTrue(otp is NotificationParseOutcome.Ignored)

        val promo = LocalNotificationParser.parse(
            packageName = "com.grabtaxi.passenger",
            title = "Flash Sale",
            text = "Get RM10 cashback promo voucher today!"
        )
        assertTrue(promo is NotificationParseOutcome.Ignored)

        val failed = LocalNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            title = "Payment Failed",
            text = "Your payment of RM15.00 to XYZ Cafe was declined due to insufficient balance."
        )
        assertTrue(failed is NotificationParseOutcome.Ignored)
    }

    @Test
    fun `wallet reload treated as account transfer not expense`() {
        val reload = LocalNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            title = "Reload Successful",
            text = "You reloaded RM100.00 to your eWallet via DuitNow."
        )
        assertTrue(reload is NotificationParseOutcome.ParsedTransaction)
        val tx = reload as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.TRANSFER, tx.type)
        assertEquals(10000L, tx.amountCents)
        assertEquals("充值转账", tx.category)
    }

    @Test
    fun `unclear amount notification marked unclear for pending queue`() {
        val unclear = LocalNotificationParser.parse(
            packageName = "com.maybank2u.life",
            title = "Payment Processing",
            text = "Your DuitNow QR payment is currently processing."
        )
        assertTrue(unclear is NotificationParseOutcome.ParsedTransaction)
        val tx = unclear as NotificationParseOutcome.ParsedTransaction
        assertTrue(tx.isAmountUnclear)
        assertTrue(tx.isStatusUnclear)
    }

    @Test
    fun `deduplication does not merge on amount alone when merchant differs`() {
        val now = MalaysiaTime.nowMillis()
        val existing = listOf(
            TransactionEntity(
                id = 1L,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.POSTED,
                amountCents = 1250L,
                merchant = "ABC Mamak",
                category = "餐饮",
                paymentMethod = "Touch 'n Go eWallet",
                timestampMillis = now,
                source = RecordSource.NOTIFICATION
            )
        )
        val differentMerchant = DeduplicationEngine.findDuplicateForReceipt(
            existing = existing,
            amountCents = 1250L,
            merchant = "Uniqlo Pavilion",
            timestampMillis = now + 60_000L,
            transactionRef = null,
            type = TransactionType.EXPENSE
        )
        assertNull(differentMerchant)

        val sameMerchant = DeduplicationEngine.findDuplicateForReceipt(
            existing = existing,
            amountCents = 1250L,
            merchant = "Restoran ABC Mamak",
            timestampMillis = now + 1800_000L,
            transactionRef = null,
            type = TransactionType.EXPENSE
        )
        assertNotNull(sameMerchant)
    }

    @Test
    fun `offline sentence parser splits two expenses cleanly`() {
        val items = LocalSentenceParser.parse("今天午餐 12 块，搭 Grab 花了 8 块")
        assertEquals(2, items.size)
        assertEquals(1200L, items[0].amountCents)
        assertEquals("餐饮", items[0].category)
        assertEquals(800L, items[1].amountCents)
        assertEquals("交通", items[1].category)
    }

    @Test
    fun `natural query executor sums only posted expenses`() {
        val now = MalaysiaTime.nowMillis()
        val list = listOf(
            TransactionEntity(
                id = 1L,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.POSTED,
                amountCents = 800L,
                merchant = "Grab Ride",
                category = "交通",
                paymentMethod = "GrabPay",
                timestampMillis = now,
                source = RecordSource.MANUAL
            ),
            TransactionEntity(
                id = 2L,
                type = TransactionType.EXPENSE,
                status = TransactionStatus.PENDING,
                amountCents = 1500L,
                merchant = "Grab Ride",
                category = "交通",
                paymentMethod = "GrabPay",
                timestampMillis = now,
                source = RecordSource.NOTIFICATION
            )
        )
        val spec = LocalQueryParser.parse("这个月搭 Grab 花了多少？")
        val answer = LedgerQueryExecutor.execute(list, spec)
        assertEquals(800L, answer.totalCents)
        assertEquals(1, answer.count)
    }

    @Test
    fun `parse tng payment notification without comma keeps full 1250_00 amount`() {
        val noCommaOutcome = LocalNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            title = "Payment Successful",
            text = "You paid RM1250.00 to ABC Mamak. Ref: TNG1250"
        )
        assertTrue(noCommaOutcome is NotificationParseOutcome.ParsedTransaction)
        val noCommaTx = noCommaOutcome as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.EXPENSE, noCommaTx.type)
        assertEquals("MYR", noCommaTx.currency)
        assertEquals(125000L, noCommaTx.amountCents)

        val withCommaOutcome = LocalNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            title = "Payment Successful",
            text = "You paid RM1,250.00 to ABC Mamak. Ref: TNG1250C"
        )
        assertTrue(withCommaOutcome is NotificationParseOutcome.ParsedTransaction)
        val withCommaTx = withCommaOutcome as NotificationParseOutcome.ParsedTransaction
        assertEquals(125000L, withCommaTx.amountCents)
    }

    @Test
    fun `ignore non-payment order shipping notification even with price currency`() {
        val shopeeOrder = LocalNotificationParser.parse(
            packageName = "com.shopee.my",
            title = "订单准备发货",
            text = "您的商品正在打包准备发货，商品价格 SGD 22.50"
        )
        assertTrue(shopeeOrder is NotificationParseOutcome.Ignored)

        val priceOnly = LocalNotificationParser.parse(
            packageName = "com.shopee.my",
            title = "订单动态",
            text = "商品价格 SGD 22.50"
        )
        assertTrue(priceOnly is NotificationParseOutcome.Ignored)
    }

    @Test
    fun `valid paid foreign currency notification still parses as expense`() {
        val paidOutcome = LocalNotificationParser.parse(
            packageName = "com.shopee.my",
            title = "Payment Successful",
            text = "You paid SGD 22.50 to Shopee. Ref: SHP2250"
        )
        assertTrue(paidOutcome is NotificationParseOutcome.ParsedTransaction)
        val tx = paidOutcome as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals("SGD", tx.currency)
        assertEquals(2250L, tx.amountCents)
    }
}
