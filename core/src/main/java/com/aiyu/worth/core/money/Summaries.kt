package com.aiyu.worth.core.money

import com.aiyu.worth.core.db.EmiPayment
import com.aiyu.worth.core.db.Expense
import com.aiyu.worth.core.db.IncomeEntry
import com.aiyu.worth.core.db.IncomeSource
import com.aiyu.worth.core.db.Loan
import com.aiyu.worth.core.db.Recurrence
import com.aiyu.worth.core.db.VaultItem
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class EmiState { PAID, DUE, OVERDUE, UPCOMING }

/** One installment of one loan with its state on a given day. */
data class DueEmi(val loan: Loan, val installment: Installment, val state: EmiState)

fun Loan.schedule(): List<Installment> =
    EmiCalculator.schedule(principalMinor, annualRateBps, tenureMonths, emiMinor, LocalDate.ofEpochDay(firstEmiEpochDay), emiDay)

/** Paid if before tracking, recorded, or auto-debited on/after its due date (Loan.autoDebit). */
fun Loan.isPaid(i: Installment, paidNumbers: Set<Int>, today: LocalDate): Boolean =
    i.number <= paidBefore || i.number in paidNumbers || (autoDebit && !i.dueDate.isAfter(today))

fun Loan.stateOf(i: Installment, paidNumbers: Set<Int>, today: LocalDate): EmiState = when {
    isPaid(i, paidNumbers, today) -> EmiState.PAID
    i.dueDate.isBefore(today) -> EmiState.OVERDUE
    YearMonth.from(i.dueDate) == YearMonth.from(today) -> EmiState.DUE
    else -> EmiState.UPCOMING
}

private fun List<EmiPayment>.numbersOf(loanId: Long) = filter { it.loanId == loanId }.mapTo(HashSet()) { it.installmentNo }

/** A loan still counts in a period that ends on or after [from] unless it was closed before it. */
private fun Loan.activeOn(from: LocalDate) = closedEpochDay == null || closedEpochDay >= from.toEpochDay()

data class LoanStatus(
    val loan: Loan,
    val schedule: List<Installment>,
    val paidCount: Int,
    val outstanding: Long,
    val totalInterest: Long,
    val interestPaid: Long,
    val next: DueEmi?,
    val overdue: List<DueEmi>,
) {
    val isClosed: Boolean get() = loan.closedEpochDay != null || paidCount >= schedule.size
    val progress: Float get() = if (schedule.isEmpty()) 1f else paidCount.toFloat() / schedule.size
}

fun loanStatus(loan: Loan, payments: List<EmiPayment>, today: LocalDate): LoanStatus {
    val rows = loan.schedule()
    val paid = payments.numbersOf(loan.id)
    val states = rows.map { loan.stateOf(it, paid, today) }
    val paidRows = rows.filterIndexed { i, _ -> states[i] == EmiState.PAID }
    val lastPaid = paidRows.maxByOrNull { it.number }
    val firstUnpaid = rows.indices.firstOrNull { states[it] != EmiState.PAID }
    return LoanStatus(
        loan = loan,
        schedule = rows,
        paidCount = paidRows.size,
        outstanding = lastPaid?.balanceAfter ?: loan.principalMinor,
        totalInterest = rows.sumOf { it.interest },
        interestPaid = paidRows.sumOf { it.interest },
        next = firstUnpaid?.let { DueEmi(loan, rows[it], states[it]) },
        overdue = rows.indices.filter { states[it] == EmiState.OVERDUE }.map { DueEmi(loan, rows[it], states[it]) },
    )
}

/** Unpaid installments due up to [today] + [days], overdue first (03-DATA-MODEL.md §4 `upcoming`). */
fun upcomingEmis(loans: List<Loan>, payments: List<EmiPayment>, today: LocalDate, days: Long = 7): List<DueEmi> {
    val until = today.plusDays(days)
    return loans.filter { it.closedEpochDay == null }.flatMap { loan ->
        val paid = payments.numbersOf(loan.id)
        loan.schedule().asSequence()
            .filter { !it.dueDate.isAfter(until) }
            .map { DueEmi(loan, it, loan.stateOf(it, paid, today)) }
            .filter { it.state != EmiState.PAID }
            .toList()
    }.sortedWith(compareBy<DueEmi> { it.state != EmiState.OVERDUE }.thenBy { it.installment.dueDate })
}

/** Installments of active loans due inside [from]..[to]. */
fun emisDueBetween(loans: List<Loan>, payments: List<EmiPayment>, from: LocalDate, to: LocalDate, today: LocalDate): List<DueEmi> =
    loans.filter { it.activeOn(from) }.flatMap { loan ->
        val paid = payments.numbersOf(loan.id)
        loan.schedule().filter { !it.dueDate.isBefore(from) && !it.dueDate.isAfter(to) }
            .map { DueEmi(loan, it, loan.stateOf(it, paid, today)) }
    }.sortedBy { it.installment.dueDate }

data class MonthSummary(
    val month: MonthKey,
    val incomeReceived: Long,
    val incomeExpected: Long,
    /** True when [income] is the expected figure because nothing was marked received in this month. */
    val incomeIsExpected: Boolean,
    val emis: List<DueEmi>,
    val spent: Long,
    val byCategory: List<Pair<Long, Long>>,
    val daysLeft: Int,
) {
    val income: Long get() = if (incomeIsExpected) incomeExpected else incomeReceived
    val emiDue: Long get() = emis.sumOf { it.installment.amount }
    val emiPaid: Long get() = emis.filter { it.state == EmiState.PAID }.sumOf { it.installment.amount }
    val left: Long get() = income - emiDue - spent
    /** Null for past months (nothing left to plan). */
    val safeToSpendPerDay: Long? get() = if (daysLeft > 0) left.coerceAtLeast(0) / daysLeft else null
    val usedFraction: Float get() = if (income > 0) ((emiDue + spent).toFloat() / income).coerceAtLeast(0f) else 0f
}

fun expectedIncome(sources: List<IncomeSource>, from: LocalDate, to: LocalDate): Long = sources.filter { s ->
    val start = LocalDate.ofEpochDay(s.startEpochDay)
    when (s.recurrence) {
        Recurrence.MONTHLY -> !start.isAfter(to) && (s.endEpochDay == null || s.endEpochDay >= from.toEpochDay())
        Recurrence.ONE_TIME -> !start.isBefore(from) && !start.isAfter(to)
    }
}.sumOf { it.amountMinor }

fun monthSummary(
    month: MonthKey,
    today: LocalDate,
    sources: List<IncomeSource>,
    entries: List<IncomeEntry>,
    loans: List<Loan>,
    payments: List<EmiPayment>,
    expenses: List<Expense>,
): MonthSummary {
    val inMonth = expenses.filter { it.month == month.value }
    val received = entries.filter { it.month == month.value }
    val daysLeft = when {
        today.isAfter(month.lastDay) -> 0
        today.isBefore(month.firstDay) -> month.yearMonth.lengthOfMonth()
        else -> (ChronoUnit.DAYS.between(today, month.lastDay) + 1).toInt()
    }
    return MonthSummary(
        month = month,
        incomeReceived = received.sumOf { it.amountMinor },
        incomeExpected = expectedIncome(sources, month.firstDay, month.lastDay),
        incomeIsExpected = received.isEmpty(),
        emis = emisDueBetween(loans, payments, month.firstDay, month.lastDay, today),
        spent = inMonth.sumOf { it.amountMinor },
        byCategory = inMonth.groupBy { it.categoryId }.map { (k, v) -> k to v.sumOf { it.amountMinor } }.sortedByDescending { it.second },
        daysLeft = daysLeft,
    )
}

/** Pay cycle `[payday_k, payday_{k+1} − 1]` that contains [date]; paydays clamp to short months (03-DATA-MODEL.md §4a). */
fun payCycle(payDay: Int, date: LocalDate): ClosedRange<LocalDate> {
    val ym = YearMonth.from(date)
    val start = ym.clampedDay(payDay).let { if (it.isAfter(date)) ym.minusMonths(1).clampedDay(payDay) else it }
    val end = YearMonth.from(start).plusMonths(1).clampedDay(payDay).minusDays(1)
    return start..end
}

data class IncomeCycle(
    val source: IncomeSource,
    val start: LocalDate,
    val end: LocalDate,
    val credited: Long?,
    val emis: List<DueEmi>,
    val spent: Long,
    val spentByCategory: List<Pair<Long, Long>>,
    val daysLeft: Int,
    val timeFraction: Float,
    /** Today falls inside this cycle; pace only means something then. */
    val isCurrent: Boolean,
) {
    val expected: Long get() = source.amountMinor
    val base: Long get() = credited ?: expected
    val emiTotal: Long get() = emis.sumOf { it.installment.amount }
    val left: Long get() = base - emiTotal - spent
    val safeToSpendPerDay: Long? get() = if (daysLeft > 0) left.coerceAtLeast(0) / daysLeft else null
    val usedFraction: Float get() = if (base > 0) (emiTotal + spent).toFloat() / base else 0f
    /** Spending runs ahead of the calendar by more than 15 points. */
    val paceWarning: Boolean get() = isCurrent && usedFraction - timeFraction > 0.15f
}

fun incomeCycle(
    source: IncomeSource,
    anyDayInCycle: LocalDate,
    today: LocalDate,
    entries: List<IncomeEntry>,
    loans: List<Loan>,
    payments: List<EmiPayment>,
    expenses: List<Expense>,
): IncomeCycle {
    val range = payCycle(source.payDay, anyDayInCycle)
    val from = range.start
    val to = range.endInclusive
    fun inRange(day: Long) = day >= from.toEpochDay() && day <= to.toEpochDay()
    val credited = entries.filter { it.sourceId == source.id && inRange(it.receivedEpochDay) }
    val spentHere = expenses.filter { it.incomeId == source.id && inRange(it.spentEpochDay) }
    val length = ChronoUnit.DAYS.between(from, to) + 1
    val daysLeft = when {
        today.isAfter(to) -> 0L
        today.isBefore(from) -> length
        else -> ChronoUnit.DAYS.between(today, to) + 1
    }
    return IncomeCycle(
        source = source,
        start = from,
        end = to,
        credited = credited.takeIf { it.isNotEmpty() }?.sumOf { it.amountMinor },
        emis = emisDueBetween(loans.filter { it.linkedIncomeId == source.id }, payments, from, to, today),
        spent = spentHere.sumOf { it.amountMinor },
        spentByCategory = spentHere.groupBy { it.categoryId }.map { (k, v) -> k to v.sumOf { it.amountMinor } }.sortedByDescending { it.second },
        daysLeft = daysLeft.toInt(),
        timeFraction = ((length - daysLeft).toFloat() / length).coerceIn(0f, 1f),
        isCurrent = !today.isBefore(from) && !today.isAfter(to),
    )
}

/** Salary minus the EMIs of its active linked loans (03-DATA-MODEL.md §4). */
fun takeHome(source: IncomeSource, loans: List<Loan>): Long =
    source.amountMinor - loans.filter { it.linkedIncomeId == source.id && it.closedEpochDay == null }.sumOf { it.emiMinor }

/** What the user owns ([assets], the vault) against what they still owe ([debt], outstanding on open loans). */
data class NetWorth(val assets: Long, val debt: Long) {
    val net: Long get() = assets - debt
}

/** Vault total minus the outstanding principal of every loan that is not closed (03-DATA-MODEL.md §4b). */
fun netWorth(vault: List<VaultItem>, loans: List<Loan>, payments: List<EmiPayment>, today: LocalDate): NetWorth =
    NetWorth(
        assets = vault.sumOf { it.amountMinor },
        debt = loans.map { loanStatus(it, payments, today) }.filterNot { it.isClosed }.sumOf { it.outstanding },
    )

/**
 * Today's spending limit for someone who struggles to stop (03-DATA-MODEL.md §4c). The [allowance] is fixed for the
 * whole day: what was left this morning spread over the days left, today included. Spending today only lowers
 * [leftToday], so the number the user is told to stay under does not move while they spend.
 */
data class TodayBudget(val allowance: Long, val spentToday: Long, val tomorrowAllowance: Long?) {
    val leftToday: Long get() = allowance - spentToday
    val isOver: Boolean get() = spentToday > allowance
}

/** [left] = month left after EMIs and every expense so far (today's included); [daysLeft] counts today. */
fun todayBudget(left: Long, spentToday: Long, daysLeft: Int): TodayBudget {
    val days = daysLeft.coerceAtLeast(1)
    return TodayBudget(
        allowance = (left + spentToday).coerceAtLeast(0) / days,
        spentToday = spentToday,
        tomorrowAllowance = if (days > 1) left.coerceAtLeast(0) / (days - 1) else null,
    )
}

/**
 * Where this month's spending is heading at the current daily average. [perDay] holds one total per elapsed day
 * (index 0 = day 1, last = today). [runsOutDay] is the day of month the money is gone at this pace (null if it lasts).
 * [reliable] is false in the first three days, when one purchase swings the average.
 */
data class SpendForecast(
    val spentSoFar: Long,
    val dailyAverage: Long,
    val projected: Long,
    val budget: Long,
    val runsOutDay: Int?,
    val reliable: Boolean,
) {
    val projectedLeft: Long get() = budget - projected
}

fun spendForecast(perDay: List<Long>, daysInMonth: Int, budget: Long): SpendForecast {
    val elapsed = perDay.size.coerceAtLeast(1)
    val spent = perDay.sum()
    val avg = spent / elapsed
    val projected = spent + avg * (daysInMonth - perDay.size).coerceAtLeast(0)
    val runsOut = when {
        budget <= 0 -> if (spent > 0) 1 else null
        spent >= budget -> {
            var run = 0L
            perDay.indexOfFirst { run += it; run >= budget } + 1
        }
        avg > 0 && projected > budget -> perDay.size + ((budget - spent + avg - 1) / avg).toInt()
        else -> null
    }
    return SpendForecast(spent, avg, projected, budget, runsOut?.coerceAtMost(daysInMonth), perDay.size >= 3)
}

/** Days in a row, ending yesterday, with spending at or under [dailyLimit]. [perDay] index 0 = day 1, last = today. */
fun underLimitStreak(perDay: List<Long>, dailyLimit: Long): Int =
    perDay.dropLast(1).asReversed().takeWhile { it <= dailyLimit }.size

enum class AffordVerdict { WITHIN_TODAY, OVER_TODAY, OVER_MONTH }

/**
 * "Can I afford ₹x?" before buying (D24). Same inputs as [todayBudget]; [daysOfLimit] reframes the price as days of
 * today's limit ("that is 3 days of spending"), which is the number that makes an impulse buy feel real.
 */
data class AffordCheck(
    val verdict: AffordVerdict,
    val leftTodayAfter: Long,
    val tomorrowAllowanceAfter: Long?,
    val monthLeftAfter: Long,
    val daysOfLimit: Float?,
)

fun affordCheck(amount: Long, left: Long, spentToday: Long, daysLeft: Int): AffordCheck {
    val now = todayBudget(left, spentToday, daysLeft)
    val after = todayBudget(left - amount, spentToday + amount, daysLeft)
    val monthAfter = left - amount
    return AffordCheck(
        verdict = when {
            monthAfter < 0 -> AffordVerdict.OVER_MONTH
            after.isOver -> AffordVerdict.OVER_TODAY
            else -> AffordVerdict.WITHIN_TODAY
        },
        leftTodayAfter = after.leftToday,
        tomorrowAllowanceAfter = after.tomorrowAllowance,
        monthLeftAfter = monthAfter,
        daysOfLimit = if (now.allowance > 0) amount.toFloat() / now.allowance else null,
    )
}
