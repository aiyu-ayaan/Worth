package com.aiyu.worth.ui.loans

import com.aiyu.worth.core.db.Loan
import com.aiyu.worth.core.db.LoanType
import com.aiyu.worth.core.db.Subscription
import com.aiyu.worth.core.money.loanStatus
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class FixedRowsTest {
    private val today = LocalDate.of(2026, 12, 1)

    private fun loan(id: Long, firstEmi: LocalDate, closed: Long? = null) = loanStatus(
        Loan(id = id, name = "L$id", type = LoanType.PERSONAL, principalMinor = 600_000, annualRateBps = 0, tenureMonths = 6,
            firstEmiEpochDay = firstEmi.toEpochDay(), emiDay = firstEmi.dayOfMonth, emiMinor = 100_000, closedEpochDay = closed, toneKey = "INDIGO"),
        emptyList(), today,
    )

    private fun sub(id: Long, start: LocalDate, cancelled: Long? = null) = Subscription(
        id = id, name = "S$id", amountMinor = 100, everyMonths = 1, startEpochDay = start.toEpochDay(), cancelledEpochDay = cancelled, toneKey = "PURPLE",
    )

    private val loans = listOf(loan(1, today.plusDays(20)), loan(2, today.plusDays(2), closed = today.toEpochDay()))
    private val subs = listOf(sub(3, today.plusDays(5)), sub(4, today, cancelled = today.toEpochDay()))

    private fun ids(rows: List<FixedRow>) = rows.map { it.key }

    @Test fun allMergesActiveByNextDueAndKeepsEndedApart() {
        val (active, ended) = fixedRows(loans, subs, FixedFilter.ALL, today)
        assertEquals(listOf("sub3", "loan1"), ids(active))
        assertEquals(listOf("loan2", "sub4"), ids(ended))
    }

    @Test fun filtersShowOneKind() {
        assertEquals(listOf("loan1"), ids(fixedRows(loans, subs, FixedFilter.LOANS, today).first))
        val (active, ended) = fixedRows(loans, subs, FixedFilter.SUBSCRIPTIONS, today)
        assertEquals(listOf("sub3"), ids(active))
        assertEquals(listOf("sub4"), ids(ended))
    }
}
