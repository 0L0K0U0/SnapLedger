package com.example

import com.example.data.TransactionEntity
import com.example.domain.DeduplicationEngine
import com.example.domain.LedgerQueryExecutor
import com.example.domain.LocalNotificationParser
import com.example.domain.LocalQueryParser
import com.example.domain.LocalSentenceParser
import com.example.domain.MalaysiaTime
import com.example.domain.NotificationBlockMatcher
import com.example.domain.NotificationBlockRule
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

    @Test
    fun `notification block matcher requires exact text or hash and respects app scope`() {
        val scopedRule = NotificationBlockRule(
            id = "rule-1",
            messagePattern = "TAC   Your OTP is 884210. Do not share.",
            packageName = "my.com.tngdigital.ewallet",
            appLabel = "Touch 'n Go eWallet",
            exactHash = "hash-123"
        )
        assertTrue(
            NotificationBlockMatcher.matches(
                rule = scopedRule,
                packageName = "my.com.tngdigital.ewallet",
                fullText = "TAC Your OTP is 884210.\nDo not share.",
                textHash = "other-hash"
            )
        )
        assertTrue(
            NotificationBlockMatcher.matches(
                rule = scopedRule,
                packageName = "my.com.tngdigital.ewallet",
                fullText = "Completely different long body",
                textHash = "hash-123"
            )
        )
        assertEquals(
            false,
            NotificationBlockMatcher.matches(
                rule = scopedRule,
                packageName = "com.maybank2u.life",
                fullText = "TAC Your OTP is 884210. Do not share.",
                textHash = "hash-123"
            )
        )
        assertEquals(
            false,
            NotificationBlockMatcher.matches(
                rule = scopedRule,
                packageName = "my.com.tngdigital.ewallet",
                fullText = "TAC Your OTP is 999999. Do not share.",
                textHash = "other-hash"
            )
        )

        val globalRule = NotificationBlockRule(
            id = "rule-2",
            messagePattern = "Flash Sale RM10 voucher",
            packageName = null
        )
        assertTrue(
            NotificationBlockMatcher.isBlocked(
                rules = listOf(globalRule),
                packageName = "com.shopee.my",
                fullText = "Flash Sale RM10 voucher"
            )
        )
    }

    @Test
    fun `parse tng duitnow chinese transfer notifications with and without amount`() {
        val titleOnly = LocalNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            title = "DuitNow转账成功",
            text = null
        )
        assertTrue(titleOnly is NotificationParseOutcome.ParsedTransaction)
        val noAmt = titleOnly as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.EXPENSE, noAmt.type)
        assertTrue(noAmt.isAmountUnclear)
        assertEquals("DuitNow 转账", noAmt.merchant)
        assertEquals("Touch 'n Go eWallet", noAmt.paymentMethod)

        val withAmount = LocalNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            title = "DuitNow转账成功",
            text = "您已向 Ali 转账 RM50.00"
        )
        assertTrue(withAmount is NotificationParseOutcome.ParsedTransaction)
        val settled = withAmount as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.EXPENSE, settled.type)
        assertEquals(5000L, settled.amountCents)
        assertEquals(false, settled.isAmountUnclear)
        assertEquals(false, settled.isStatusUnclear)
        assertEquals("Ali", settled.merchant)
    }

    @Test
    fun `parse shopeepay income notice 已收到ShopeePay with and without amount`() {
        val noticeOnly = LocalNotificationParser.parse(
            packageName = "com.shopeepay.my",
            title = "已收到ShopeePay",
            text = null
        )
        assertTrue(noticeOnly is NotificationParseOutcome.ParsedTransaction)
        val pendingIncome = noticeOnly as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.INCOME, pendingIncome.type)
        assertTrue(pendingIncome.isAmountUnclear)
        assertEquals("ShopeePay", pendingIncome.paymentMethod)
        assertEquals("收款", pendingIncome.category)

        val settledNotice = LocalNotificationParser.parse(
            packageName = "com.shopee.my",
            title = "已收到ShopeePay",
            text = "已收到 RM18.50"
        )
        assertTrue(settledNotice is NotificationParseOutcome.ParsedTransaction)
        val income = settledNotice as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.INCOME, income.type)
        assertEquals(1850L, income.amountCents)
        assertEquals(false, income.isAmountUnclear)
        assertEquals("ShopeePay", income.paymentMethod)
    }

    @Test
    fun `settled payment mentioning taco or reward points is not misclassified as otp or promo`() {
        val taco = LocalNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            title = "Payment Successful",
            text = "You paid RM21.00 to Taco Bell. Earn reward points!"
        )
        assertTrue(taco is NotificationParseOutcome.ParsedTransaction)
        val tx = taco as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.EXPENSE, tx.type)
        assertEquals(2100L, tx.amountCents)
        assertEquals("Taco Bell", tx.merchant)
    }

    @Test
    fun `parse real malaysian bank and ewallet notification formats`() {
        // Maybank MAE DuitNow QR outgoing
        val maeOut = LocalNotificationParser.parse(
            packageName = "com.maybank2u.life",
            title = "Scan & Pay Successful",
            text = "Your DuitNow QR payment of RM15.00 to Kedai Runcit Ali has been successfully processed on 09/12/2026. Ref: MAE7788"
        ) as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.EXPENSE, maeOut.type)
        assertEquals(1500L, maeOut.amountCents)
        assertEquals("Kedai Runcit Ali", maeOut.merchant)
        assertEquals("MAE7788", maeOut.transactionRef)

        // Maybank MAE DuitNow incoming
        val maeIn = LocalNotificationParser.parse(
            packageName = "com.maybank2u.life",
            title = "Successful Transfer Received",
            text = "You have received RM50.00 from Ahmad via DuitNow QR. Tap to view details."
        ) as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.INCOME, maeIn.type)
        assertEquals(5000L, maeIn.amountCents)
        assertEquals("Ahmad", maeIn.merchant)

        // CIMB OCTO card spend
        val cimbCard = LocalNotificationParser.parse(
            packageName = "com.cimb.cimbocto",
            title = "CIMB OCTO",
            text = "CIMB: MYR 45.00 was charged to your card ending 1234 at Starbucks on 09/12."
        ) as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.EXPENSE, cimbCard.type)
        assertEquals(4500L, cimbCard.amountCents)
        assertEquals("Starbucks", cimbCard.merchant)
        assertEquals("餐饮", cimbCard.category)
        assertEquals("CIMB OCTO", cimbCard.paymentMethod)

        // CIMB OCTO SecureTAC authorisation prompt must stay unclear / pending
        val cimbAuth = LocalNotificationParser.parse(
            packageName = "com.cimb.cimbocto",
            title = "CIMB OCTO",
            text = "Please approve your transaction of RM500.00 to Ahmad. Tap to view SecureTAC."
        ) as NotificationParseOutcome.ParsedTransaction
        assertTrue(cimbAuth.isStatusUnclear)

        // Boost Cash-In & Spend Alert
        val boostCashIn = LocalNotificationParser.parse(
            packageName = "my.com.myboost",
            title = "Cash-In Successful",
            text = "Cash-In Successful: You have added RM100.00 to your Boost Wallet."
        ) as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.TRANSFER, boostCashIn.type)
        assertEquals(10000L, boostCashIn.amountCents)

        val boostSpend = LocalNotificationParser.parse(
            packageName = "my.com.myboost",
            title = "Spend Alert",
            text = "Spend Alert: RM18.00 deducted via Boost for Zus Coffee."
        ) as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.EXPENSE, boostSpend.type)
        assertEquals(1800L, boostSpend.amountCents)
        assertEquals("Zus Coffee", boostSpend.merchant)
        assertEquals("餐饮", boostSpend.category)

        // BigPay DuitNow incoming
        val bigPayIn = LocalNotificationParser.parse(
            packageName = "com.bigpayme.app",
            title = "DuitNow Transfer Received",
            text = "DuitNow Transfer Received: RM80.00 from Siti"
        ) as NotificationParseOutcome.ParsedTransaction
        assertEquals(TransactionType.INCOME, bigPayIn.type)
        assertEquals(8000L, bigPayIn.amountCents)
        assertEquals("Siti", bigPayIn.merchant)
    }
}
