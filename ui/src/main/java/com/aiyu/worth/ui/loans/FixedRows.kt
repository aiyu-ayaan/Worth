package com.aiyu.worth.ui.loans

import com.aiyu.worth.core.db.Subscription
import com.aiyu.worth.core.money.LoanStatus
import com.aiyu.worth.core.money.nextCharge
import java.time.LocalDate

/** What the Loans screen lists (05-SCREENS-AND-MOTION.md §6). */
enum class FixedFilter { ALL, LOANS, SUBSCRIPTIONS }

/** One row of the merged list of loans and subscriptions. */
sealed interface FixedRow {
    val key: String
    val due: LocalDate?
    val ended: Boolean

    data class OfLoan(val status: LoanStatus) : FixedRow {
        override val key get() = "loan${status.loan.id}"
        override val due get() = status.next?.installment?.dueDate
        override val ended get() = status.isClosed
    }

    data class OfSubscription(val sub: Subscription, override val due: LocalDate?) : FixedRow {
        override val key get() = "sub${sub.id}"
        override val ended get() = sub.cancelledEpochDay != null
    }
}

/** Running rows ordered by next due date, then ended rows (loans before subscriptions). */
fun fixedRows(loans: List<LoanStatus>, subscriptions: List<Subscription>, filter: FixedFilter, today: LocalDate): Pair<List<FixedRow>, List<FixedRow>> {
    val rows = buildList<FixedRow> {
        if (filter != FixedFilter.SUBSCRIPTIONS) loans.forEach { add(FixedRow.OfLoan(it)) }
        if (filter != FixedFilter.LOANS) subscriptions.forEach { add(FixedRow.OfSubscription(it, it.nextCharge(today))) }
    }
    val (ended, running) = rows.partition { it.ended }
    return running.sortedBy { it.due ?: LocalDate.MAX } to ended
}
