package com.example.domain

import com.example.data.TransactionEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

data class DayExpenseStat(
    val date: LocalDate,
    val shortLabel: String,
    val expenseCents: Long,
    val expensesByCurrency: Map<String, Long> = emptyMap(),
    val count: Int,
    val isToday: Boolean
)

data class WidgetSnapshotData(
    val todayDate: LocalDate,
    val todayExpenseCents: Long,
    val todayExpenseByCurrency: Map<String, Long>,
    val todayExpenseCount: Int,
    val last7Days: List<DayExpenseStat>,
    val sevenDayTotalCents: Long,
    val sevenDayTotalByCurrency: Map<String, Long>,
    val pendingCount: Int,
    val latestPendingMerchant: String?,
    val latestPendingAmountCents: Long?,
    val latestPendingCurrency: String,
    val latestPendingUnclear: Boolean,
    val defaultCurrency: String
)

object WidgetDataCalculator {

    private fun sumByCurrency(items: List<TransactionEntity>): Map<String, Long> {
        val map = linkedMapOf<String, Long>()
        for (tx in items) {
            val cur = CurrencyCatalog.normalizeCode(tx.currency)
            map[cur] = (map[cur] ?: 0L) + tx.amountCents
        }
        return map
    }

    fun compute(
        transactions: List<TransactionEntity>,
        today: LocalDate? = null,
        zoneId: ZoneId = MalaysiaTime.ZONE_ID,
        defaultCurrency: String = CurrencyCatalog.DEFAULT_CODE,
        todayBarLabel: String = "今",
        weekdayLabelProvider: (DayOfWeek) -> String = { day ->
            when (day) {
                DayOfWeek.MONDAY -> "一"
                DayOfWeek.TUESDAY -> "二"
                DayOfWeek.WEDNESDAY -> "三"
                DayOfWeek.THURSDAY -> "四"
                DayOfWeek.FRIDAY -> "五"
                DayOfWeek.SATURDAY -> "六"
                DayOfWeek.SUNDAY -> "日"
            }
        }
    ): WidgetSnapshotData {
        val anchorToday = today ?: LedgerTime.today(zoneId)
        val normDefaultCurrency = CurrencyCatalog.normalizeCode(defaultCurrency)

        val postedExpenses = transactions.filter {
            it.status == TransactionStatus.POSTED && it.type == TransactionType.EXPENSE
        }

        val todayItems = postedExpenses.filter { LedgerTime.toLocalDate(it.timestampMillis, zoneId) == anchorToday }
        val todayByCurrency = sumByCurrency(todayItems)
        val todayExpenseCents = todayItems.sumOf { it.amountCents }

        val days = (6L downTo 0L).map { offset ->
            val d = anchorToday.minusDays(offset)
            val dayItems = postedExpenses.filter { LedgerTime.toLocalDate(it.timestampMillis, zoneId) == d }
            val label = if (offset == 0L) {
                todayBarLabel
            } else {
                weekdayLabelProvider(d.dayOfWeek)
            }
            DayExpenseStat(
                date = d,
                shortLabel = label,
                expenseCents = dayItems.sumOf { it.amountCents },
                expensesByCurrency = sumByCurrency(dayItems),
                count = dayItems.size,
                isToday = offset == 0L
            )
        }
        val sevenDayTotals = linkedMapOf<String, Long>()
        for (day in days) {
            for ((cur, amt) in day.expensesByCurrency) {
                sevenDayTotals[cur] = (sevenDayTotals[cur] ?: 0L) + amt
            }
        }
        val sevenDayTotalCents = days.sumOf { it.expenseCents }

        val pendingItems = transactions
            .filter { it.status == TransactionStatus.PENDING }
            .sortedWith(compareByDescending<TransactionEntity> { it.timestampMillis }.thenByDescending { it.id })

        val latestPending = pendingItems.firstOrNull()

        return WidgetSnapshotData(
            todayDate = anchorToday,
            todayExpenseCents = todayExpenseCents,
            todayExpenseByCurrency = todayByCurrency,
            todayExpenseCount = todayItems.size,
            last7Days = days,
            sevenDayTotalCents = sevenDayTotalCents,
            sevenDayTotalByCurrency = sevenDayTotals,
            pendingCount = pendingItems.size,
            latestPendingMerchant = latestPending?.merchant,
            latestPendingAmountCents = latestPending?.amountCents,
            latestPendingCurrency = latestPending?.let { CurrencyCatalog.normalizeCode(it.currency) } ?: normDefaultCurrency,
            latestPendingUnclear = latestPending?.let { it.isAmountUnclear || it.amountCents <= 0L } ?: false,
            defaultCurrency = normDefaultCurrency
        )
    }
}
