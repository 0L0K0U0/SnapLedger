package com.example.domain

import com.example.data.TransactionEntity
import com.example.ui.i18n.stringsForLanguage
import java.time.LocalDate

data class DayExpenseStat(
    val date: LocalDate,
    val shortLabel: String,
    val expenseCents: Long,
    val count: Int,
    val isToday: Boolean
)

data class WidgetSnapshotData(
    val todayDate: LocalDate,
    val todayExpenseCents: Long,
    val todayExpenseCount: Int,
    val last7Days: List<DayExpenseStat>,
    val sevenDayTotalCents: Long,
    val pendingCount: Int,
    val latestPendingMerchant: String?,
    val latestPendingAmountCents: Long?,
    val latestPendingUnclear: Boolean
)

object WidgetDataCalculator {

    fun compute(
        transactions: List<TransactionEntity>,
        today: LocalDate = MalaysiaTime.today(),
        language: AppLanguage = AppLanguage.ZH
    ): WidgetSnapshotData {
        val strings = stringsForLanguage(language)
        val postedExpenses = transactions.filter {
            it.status == TransactionStatus.POSTED && it.type == TransactionType.EXPENSE
        }

        val todayItems = postedExpenses.filter { MalaysiaTime.toLocalDate(it.timestampMillis) == today }
        val todayExpenseCents = todayItems.sumOf { it.amountCents }

        val days = (6L downTo 0L).map { offset ->
            val d = today.minusDays(offset)
            val dayItems = postedExpenses.filter { MalaysiaTime.toLocalDate(it.timestampMillis) == d }
            val label = if (offset == 0L) {
                strings.widgetTodayBarLabel
            } else {
                strings.weekdayNarrowLabel(d.dayOfWeek)
            }
            DayExpenseStat(
                date = d,
                shortLabel = label,
                expenseCents = dayItems.sumOf { it.amountCents },
                count = dayItems.size,
                isToday = offset == 0L
            )
        }
        val sevenDayTotalCents = days.sumOf { it.expenseCents }

        val pendingItems = transactions
            .filter { it.status == TransactionStatus.PENDING }
            .sortedWith(compareByDescending<TransactionEntity> { it.timestampMillis }.thenByDescending { it.id })

        val latestPending = pendingItems.firstOrNull()

        return WidgetSnapshotData(
            todayDate = today,
            todayExpenseCents = todayExpenseCents,
            todayExpenseCount = todayItems.size,
            last7Days = days,
            sevenDayTotalCents = sevenDayTotalCents,
            pendingCount = pendingItems.size,
            latestPendingMerchant = latestPending?.merchant,
            latestPendingAmountCents = latestPending?.amountCents,
            latestPendingUnclear = latestPending?.let { it.isAmountUnclear || it.amountCents <= 0L } ?: false
        )
    }
}
