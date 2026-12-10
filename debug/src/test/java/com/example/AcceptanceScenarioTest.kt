package com.example

import com.example.data.TransactionDao
import com.example.data.TransactionEntity
import com.example.data.TransactionRepository
import com.example.data.ConfirmByIdOutcome
import com.example.domain.AutoRecordMode
import com.example.domain.LocalNotificationParser
import com.example.domain.MalaysiaTime
import com.example.domain.NotificationParseOutcome
import com.example.domain.RecordSource
import com.example.domain.TransactionStatus
import com.example.domain.TransactionType
import com.example.domain.WalletTransfers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class InMemoryTransactionDao : TransactionDao {
    private val items = MutableStateFlow<List<TransactionEntity>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<TransactionEntity>> =
        items.map { list -> list.sortedWith(compareByDescending<TransactionEntity> { it.timestampMillis }.thenByDescending { it.id }) }

    override suspend fun getAllSnapshot(): List<TransactionEntity> =
        items.value.sortedWith(compareByDescending<TransactionEntity> { it.timestampMillis }.thenByDescending { it.id })

    override fun observeByStatus(status: TransactionStatus): Flow<List<TransactionEntity>> =
        observeAll().map { list -> list.filter { it.status == status } }

    override suspend fun getById(id: Long): TransactionEntity? =
        items.value.firstOrNull { it.id == id }

    override suspend fun insert(entity: TransactionEntity): Long {
        val assignedId = if (entity.id == 0L) nextId++ else entity.id
        val saved = entity.copy(id = assignedId)
        items.value = items.value.filterNot { it.id == assignedId } + saved
        return assignedId
    }

    override suspend fun insertAll(entities: List<TransactionEntity>): List<Long> =
        entities.map { insert(it) }

    override suspend fun update(entity: TransactionEntity) {
        items.value = items.value.map { if (it.id == entity.id) entity else it }
    }

    override suspend fun confirmIfEligible(
        id: Long,
        postedStatus: TransactionStatus,
        pendingStatus: TransactionStatus,
        updatedAtMillis: Long
    ): Int {
        val current = getById(id) ?: return 0
        if (!current.canQuickConfirm() || current.status != pendingStatus) return 0
        update(
            current.copy(
                status = postedStatus,
                isAmountUnclear = false,
                isStatusUnclear = false,
                needsReviewReason = null,
                updatedAtMillis = updatedAtMillis
            )
        )
        return 1
    }

    override suspend fun deleteById(id: Long) {
        items.value = items.value.filterNot { it.id == id }
    }
}

class AcceptanceScenarioTest {

    private lateinit var repository: TransactionRepository

    @Before
    fun setup() {
        repository = TransactionRepository(InMemoryTransactionDao())
    }

    @Test
    fun `matching wallet notices require review when only amounts and times agree`() = runTest {
        val tng = walletNotice(WalletTransfers.TNG_PACKAGE, "You transferred RM1.00.", 0L)
        val shopee = walletNotice(WalletTransfers.SHOPEE_PACKAGE, "You received RM1.00.", 2_000L)
        val outgoing = repository.ingestNotificationWithOutcome(tng, "tng", AutoRecordMode.DIRECT)!!
        val incoming = repository.ingestNotificationWithOutcome(shopee, "shopee", AutoRecordMode.DIRECT)!!
        assertEquals(TransactionStatus.PENDING, incoming.status)
        assertTrue(repository.confirmPendingByIdIfEligible(incoming.transactionId) is ConfirmByIdOutcome.RequiresReview)
        assertTrue(repository.confirmWalletTransfer(incoming.transactionId, outgoing.transactionId))
        assertFalse(repository.confirmWalletTransfer(incoming.transactionId, outgoing.transactionId))
        repository.ingestNotificationWithOutcome(shopee, "shopee", AutoRecordMode.DIRECT)
        repository.ingestNotificationWithOutcome(tng, "tng", AutoRecordMode.DIRECT)
        val transfer = repository.getAllSnapshot().single()
        assertTrue(transfer.isConfirmedWalletTransfer)
        assertEquals(100L, transfer.amountCents)
        assertEquals(WalletTransfers.ROUTE, transfer.merchant)
    }

    @Test
    fun `explicit wallet transfer is one confirmed route but Shopee order stays an expense`() = runTest {
        val inNotice = walletNotice(WalletTransfers.SHOPEE_PACKAGE, "You received RM1.00 from TNG eWallet.", 0L)
        val outNotice = walletNotice(WalletTransfers.TNG_PACKAGE, "You transferred RM1.00 to ShopeePay.", 1_000L)
        val first = repository.ingestNotificationWithOutcome(inNotice, "shopee", AutoRecordMode.CONFIRM_FIRST)!!
        val second = repository.ingestNotificationWithOutcome(outNotice, "tng", AutoRecordMode.CONFIRM_FIRST)!!
        assertEquals(first.transactionId, second.transactionId)
        assertEquals(TransactionStatus.PENDING, second.status)
        assertTrue(repository.confirmPendingByIdIfEligible(second.transactionId) is ConfirmByIdOutcome.Confirmed)
        repository.ingestNotificationWithOutcome(inNotice, "shopee", AutoRecordMode.DIRECT)
        val order = walletNotice(WalletTransfers.TNG_PACKAGE, "You paid RM1.00 to Shopee. Order ID: ORDER99", 2_000L)
        repository.ingestNotificationWithOutcome(order, "order", AutoRecordMode.DIRECT)
        val rows = repository.getAllSnapshot()
        assertEquals(2, rows.size)
        assertTrue(rows.single { it.type == TransactionType.TRANSFER }.isConfirmedWalletTransfer)
        assertFalse(rows.single { it.type == TransactionType.EXPENSE }.isWalletTransfer)
    }

    private fun walletNotice(packageName: String, text: String, offset: Long) =
        LocalNotificationParser.parse(
            packageName, "Transaction successful", text, postTimeMillis = 1_700_000_000_000L + offset
        ) as NotificationParseOutcome.ParsedTransaction

    @Test
    fun `acceptance scenario notification plus attached receipt plus manual parking equals RM15_50`() = runTest {
        val now = MalaysiaTime.nowMillis()

        // 1. Receive RM12.50 successful payment notification
        val parsed = LocalNotificationParser.parse(
            packageName = "my.com.tngdigital.ewallet",
            title = "Payment Successful",
            text = "You paid RM12.50 to ABC Mamak",
            postTimeMillis = now
        ) as NotificationParseOutcome.ParsedTransaction

        val notifId = repository.ingestNotification(
            parsed = parsed,
            notificationKey = "my.com.tngdigital.ewallet|key_1|1",
            mode = AutoRecordMode.DIRECT
        )
        assertNotNull(notifId)

        // Duplicate push of same notification should not create a second entry
        repository.ingestNotification(
            parsed = parsed,
            notificationKey = "my.com.tngdigital.ewallet|key_1|1",
            mode = AutoRecordMode.DIRECT
        )
        assertEquals(1, repository.getAllSnapshot().size)

        // 2. Scan/photograph receipt for the same RM12.50 ABC Mamak spend and attach to existing bill
        val duplicate = repository.findDuplicateForReceipt(
            amountCents = 1250L,
            merchant = "ABC Mamak",
            timestampMillis = now + 600_000L,
            transactionRef = null,
            type = TransactionType.EXPENSE
        )
        assertNotNull(duplicate)

        val attached = repository.attachReceiptToExisting(
            existingId = duplicate!!.id,
            receiptImageUri = "file:///receipts/abc_mamak.jpg",
            merchantFromReceipt = "ABC Mamak",
            categoryFromReceipt = "餐饮",
            transactionRefFromReceipt = "RCPT-1001",
            noteFromReceipt = "纸质收据核对"
        )
        assertTrue(attached)

        // Still only 1 transaction, expense remains RM12.50
        val afterAttach = repository.getAllSnapshot()
        assertEquals(1, afterAttach.size)
        assertEquals("file:///receipts/abc_mamak.jpg", afterAttach.first().receiptImageUri)

        // 3. Manually record RM3.00 cash parking fee
        repository.insertManualTransaction(
            type = TransactionType.EXPENSE,
            amountCents = 300L,
            merchant = "停车费",
            category = "交通",
            paymentMethod = "现金",
            timestampMillis = now + 1200_000L,
            source = RecordSource.MANUAL
        )

        val all = repository.getAllSnapshot()
        assertEquals(2, all.size)

        val monthlyExpenseCents = all
            .filter { it.status == TransactionStatus.POSTED && it.type == TransactionType.EXPENSE }
            .sumOf { it.amountCents }

        // Total monthly expense increase MUST be RM15.50 (1550 cents)
        assertEquals(1550L, monthlyExpenseCents)
    }

    @Test
    fun `retained notification in pending upgrades cleanly when settled payment arrives with same ref`() = runTest {
        val now = MalaysiaTime.nowMillis()
        val retained = LocalNotificationParser.buildRetainedCandidate(
            packageName = "com.shopee.my",
            title = "订单准备发货",
            text = "商品价格 SGD 22.50 Ref: SHP9001",
            postTimeMillis = now
        )!!
        val pendingOutcome = repository.ingestNotificationWithOutcome(
            parsed = retained,
            notificationKey = "com.shopee.my|k1|1",
            mode = AutoRecordMode.DIRECT
        )!!
        assertEquals(TransactionStatus.PENDING, pendingOutcome.status)

        val settled = LocalNotificationParser.parse(
            packageName = "com.shopee.my",
            title = "Payment Successful",
            text = "You paid SGD 22.50 to Shopee. Ref: SHP9001",
            postTimeMillis = now + 5_000L
        ) as NotificationParseOutcome.ParsedTransaction
        val upgraded = repository.ingestNotificationWithOutcome(
            parsed = settled,
            notificationKey = "com.shopee.my|k2|2",
            mode = AutoRecordMode.DIRECT
        )!!
        assertEquals(pendingOutcome.transactionId, upgraded.transactionId)
        assertEquals(TransactionStatus.POSTED, upgraded.status)
        assertEquals("Shopee", upgraded.entity.merchant)
        assertEquals(2250L, upgraded.entity.amountCents)
        assertEquals("SGD", upgraded.entity.currency)
    }
}
