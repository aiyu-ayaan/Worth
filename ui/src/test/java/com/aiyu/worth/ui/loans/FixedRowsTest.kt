package com.aiyu.worth.ui.loans

import com.aiyu.worth.core.db.Loan
import com.aiyu.worth.core.db.LoanType
import com.aiyu.worth.core.db.SubKind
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

    private fun sub(id: Long, start: LocalDate, cancelled: Long? = null, kind: SubKind = SubKind.SUBSCRIPTION) = Subscription(
        id = id, name = "S$id", amountMinor = 100, everyMonths = 1, startEpochDay = start.toEpochDay(), cancelledEpochDay = cancelled, toneKey = "PURPLE", kind = kind,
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

    @Test fun rentsAndOtherHaveTheirOwnFilters() {
        val costs = subs + sub(5, today.plusDays(3), kind = SubKind.RENT_HOME) + sub(6, today.plusDays(4), kind = SubKind.RENT_SHOP) + sub(7, today.plusDays(6), kind = SubKind.OTHER)
        assertEquals(listOf("sub5", "sub6"), ids(fixedRows(loans, costs, FixedFilter.RENTS, today).first))
        assertEquals(listOf("sub7"), ids(fixedRows(loans, costs, FixedFilter.OTHER, today).first))
        assertEquals(listOf("sub3"), ids(fixedRows(loans, costs, FixedFilter.SUBSCRIPTIONS, today).first))
        assertEquals(listOf("sub5", "sub6", "sub3", "sub7", "loan1"), ids(fixedRows(loans, costs, FixedFilter.ALL, today).first))
    }
}
