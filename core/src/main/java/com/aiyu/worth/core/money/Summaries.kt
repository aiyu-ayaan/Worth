package com.aiyu.worth.core.money

import com.aiyu.worth.core.db.EmiPayment
import com.aiyu.worth.core.db.Expense
import com.aiyu.worth.core.db.IncomeEntry
import com.aiyu.worth.core.db.IncomeSource
import com.aiyu.worth.core.db.Loan
import com.aiyu.worth.core.db.Recurrence
import com.aiyu.worth.core.db.Subscription
import com.aiyu.worth.core.db.Compounding
import com.aiyu.worth.core.db.IncomeOverride
import com.aiyu.worth.core.db.VaultItem
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class EmiState { PAID, DUE, OVERDUE, UPCOMING }

/** One installment of one loan with its state on a given day. */
data class DueEmi(val loan: Loan, val installment: Installment, val state: EmiState)

fun Loan.schedule(): List<Installment> =
    EmiCalculator.schedule(principalMinor, annualRateBps, tenureMonths, emiMinor, LocalDate.ofEpochDay(firstEmiEpochDay), emiDay, rateType)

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

/**
 * Dates a subscription charges inside [from]..[to]: the start date, then every [Subscription.everyMonths] months
 * (each counted from the start, so the 31st survives short months), nothing after it was cancelled (03 §4f).
 */
fun Subscription.chargesBetween(from: LocalDate, to: LocalDate): List<LocalDate> {
    val start = LocalDate.ofEpochDay(startEpochDay)
    val last = cancelledEpochDay?.let { minOf(to, LocalDate.ofEpochDay(it)) } ?: to
    val step = everyMonths.coerceAtLeast(1).toLong()
    return generateSequence(0L) { it + step }.map { start.plusMonths(it) }
        .takeWhile { !it.isAfter(last) }.filter { !it.isBefore(from) }.toList()
}

/** The next charge on or after [today]; null once cancelled. */
fun Subscription.nextCharge(today: LocalDate): LocalDate? {
    if (cancelledEpochDay != null) return null
    val start = LocalDate.ofEpochDay(startEpochDay)
    val step = everyMonths.coerceAtLeast(1).toLong()
    return generateSequence(0L) { it + step }.map { start.plusMonths(it) }.first { !it.isBefore(today) }
}

/**
 * A cancelled subscription started again. When no charge was missed the cancel is simply undone; otherwise a new
 * record (id 0) starts at the next charge, so the months it was off stay uncharged.
 */
fun Subscription.resumed(today: LocalDate): Subscription {
    val stopped = cancelledEpochDay ?: return this
    val running = copy(cancelledEpochDay = null)
    if (running.chargesBetween(LocalDate.ofEpochDay(stopped + 1), today.minusDays(1)).isEmpty()) return running
    return running.copy(id = 0, startEpochDay = running.nextCharge(today)!!.toEpochDay())
}

/** What it costs per month on average. */
val Subscription.monthlyCost: Long get() = amountMinor / everyMonths.coerceAtLeast(1)

fun subscriptionsDue(subscriptions: List<Subscription>, from: LocalDate, to: LocalDate): Long =
    subscriptions.sumOf { it.amountMinor * it.chargesBetween(from, to).size }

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
    /** Subscription charges falling in the month. */
    val subscriptions: Long = 0,
) {
    val income: Long get() = if (incomeIsExpected) incomeExpected else incomeReceived
    val emiDue: Long get() = emis.sumOf { it.installment.amount }
    val emiPaid: Long get() = emis.filter { it.state == EmiState.PAID }.sumOf { it.installment.amount }
    /** Money spoken for before any spending: EMIs and subscriptions. */
    val committed: Long get() = emiDue + subscriptions
    val left: Long get() = income - committed - spent
    /** Null for past months (nothing left to plan). */
    val safeToSpendPerDay: Long? get() = if (daysLeft > 0) left.coerceAtLeast(0) / daysLeft else null
    val usedFraction: Float get() = if (income > 0) ((committed + spent).toFloat() / income).coerceAtLeast(0f) else 0f
}

/** Extra pay due in [month] (yyyymm): every [IncomeSource.extraEveryMonths] months from the start month (03 §4d). */
fun IncomeSource.extraIn(month: Int): Long {
    val start = extraStartMonth ?: return 0
    if (extraEveryMonths <= 0 || extraMinor <= 0 || month < start) return 0
    val a = MonthKey(start).yearMonth
    val b = MonthKey(month).yearMonth
    val gap = (b.year - a.year) * 12 + (b.monthValue - a.monthValue)
    return if (gap % extraEveryMonths == 0) extraMinor else 0
}

/** Expected amount for [month]: a hand-set override wins, else the regular amount plus any extra due that month. */
fun IncomeSource.expectedIn(month: Int, overrides: List<IncomeOverride>): Long =
    overrides.firstOrNull { it.sourceId == id && it.month == month }?.amountMinor ?: (amountMinor + extraIn(month))

fun expectedIncome(sources: List<IncomeSource>, from: LocalDate, to: LocalDate, overrides: List<IncomeOverride> = emptyList()): Long = sources.filter { s ->
    val start = LocalDate.ofEpochDay(s.startEpochDay)
    when (s.recurrence) {
        Recurrence.MONTHLY -> !start.isAfter(to) && (s.endEpochDay == null || s.endEpochDay >= from.toEpochDay())
        Recurrence.ONE_TIME -> !start.isBefore(from) && !start.isAfter(to)
    }
}.sumOf { if (it.recurrence == Recurrence.MONTHLY) it.expectedIn(MonthKey.of(from).value, overrides) else it.amountMinor }

fun monthSummary(
    month: MonthKey,
    today: LocalDate,
    sources: List<IncomeSource>,
    entries: List<IncomeEntry>,
    loans: List<Loan>,
    payments: List<EmiPayment>,
    expenses: List<Expense>,
    overrides: List<IncomeOverride> = emptyList(),
    subscriptions: List<Subscription> = emptyList(),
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
        incomeExpected = expectedIncome(sources, month.firstDay, month.lastDay, overrides),
        incomeIsExpected = received.isEmpty(),
        emis = emisDueBetween(loans, payments, month.firstDay, month.lastDay, today),
        spent = inMonth.sumOf { it.amountMinor },
        byCategory = inMonth.groupBy { it.categoryId }.map { (k, v) -> k to v.sumOf { it.amountMinor } }.sortedByDescending { it.second },
        daysLeft = daysLeft,
        subscriptions = subscriptionsDue(subscriptions, month.firstDay, month.lastDay),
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
    /** Regular amount + extra due this cycle, or the hand-set amount for this cycle's month. */
    val expected: Long = source.amountMinor,
    /** The hand-set amount is in use for this cycle. */
    val isOverridden: Boolean = false,
    /** Subscription charges this income pays in the cycle. */
    val subscriptions: Long = 0,
) {
    /** Extra pay included in [expected] this cycle (0 when overridden or none due). */
    val extra: Long get() = if (isOverridden) 0 else (expected - source.amountMinor).coerceAtLeast(0)
    val base: Long get() = credited ?: expected
    val emiTotal: Long get() = emis.sumOf { it.installment.amount }
    val committed: Long get() = emiTotal + subscriptions
    val left: Long get() = base - committed - spent
    val safeToSpendPerDay: Long? get() = if (daysLeft > 0) left.coerceAtLeast(0) / daysLeft else null
    val usedFraction: Float get() = if (base > 0) (committed + spent).toFloat() / base else 0f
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
    overrides: List<IncomeOverride> = emptyList(),
    subscriptions: List<Subscription> = emptyList(),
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
        // A cycle belongs to the month its payday falls in.
        expected = source.expectedIn(MonthKey.of(from).value, overrides),
        isOverridden = overrides.any { it.sourceId == source.id && it.month == MonthKey.of(from).value },
        subscriptions = subscriptionsDue(subscriptions.filter { it.linkedIncomeId == source.id }, from, to),
    )
}

/** Salary minus the EMIs of its active linked loans and the monthly cost of its subscriptions (03-DATA-MODEL.md §4). */
fun takeHome(source: IncomeSource, loans: List<Loan>, subscriptions: List<Subscription> = emptyList()): Long =
    source.amountMinor - loans.filter { it.linkedIncomeId == source.id && it.closedEpochDay == null }.sumOf { it.emiMinor } -
        subscriptions.filter { it.linkedIncomeId == source.id && it.cancelledEpochDay == null }.sumOf { it.monthlyCost }

/** Whether a loan is subtracted from net worth: the user's choice for it, else the setting [byDefault]. */
fun Loan.countsInVault(byDefault: Boolean): Boolean = inVault ?: byDefault

/**
 * What the user owns ([assets], the vault) against what they still owe ([debt], outstanding on the open loans that
 * count). [excluded] = open loans left out.
 */
data class NetWorth(val assets: Long, val debt: Long, val excluded: Int = 0) {
    val net: Long get() = assets - debt
}

/** Vault total minus the outstanding principal of every open loan counted in the vault (03-DATA-MODEL.md §4b). */
fun netWorth(vault: List<VaultItem>, loans: List<Loan>, payments: List<EmiPayment>, today: LocalDate, loansByDefault: Boolean = true): NetWorth {
    val (counted, excluded) = loans.map { loanStatus(it, payments, today) }.filterNot { it.isClosed }
        .partition { it.loan.countsInVault(loansByDefault) }
    return NetWorth(vault.sumOf { vaultValueOn(it, today) }, counted.sumOf { it.outstanding }, excluded.size)
}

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

/**
 * Value of a vault item on [on] (03 §4e). Hand-valued items: [VaultItem.amountMinor]. Growing items (D25): the lump
 * sum from the start date plus each monthly deposit from its own date, compounded [VaultItem.compounding] times a year
 * for whole periods and simple interest for the days after the last period, frozen at maturity. Indian banks quote
 * FDs this way (quarterly compounding).
 */
fun vaultValueOn(item: VaultItem, on: LocalDate): Long {
    if (!item.grows) return item.amountMinor
    val start = LocalDate.ofEpochDay(item.startEpochDay!!)
    val end = item.maturityEpochDay?.let { minOf(on, LocalDate.ofEpochDay(it)) } ?: on
    if (end.isBefore(start)) return 0
    val rate = item.rateBps!!
    val per = (item.compounding ?: Compounding.QUARTERLY).perYear
    var total = grow(item.amountMinor, rate, per, start, end)
    if (item.monthlyDepositMinor > 0) {
        var k = 1L
        while (!start.plusMonths(k).isAfter(end)) { total += grow(item.monthlyDepositMinor, rate, per, start.plusMonths(k), end); k++ }
    }
    return total
}

/** Money paid in so far: lump sum + deposits made up to [on] (for "interest earned = value − invested"). */
fun vaultInvestedOn(item: VaultItem, on: LocalDate): Long {
    if (!item.grows) return item.amountMinor
    val start = LocalDate.ofEpochDay(item.startEpochDay!!)
    val end = item.maturityEpochDay?.let { minOf(on, LocalDate.ofEpochDay(it)) } ?: on
    if (end.isBefore(start)) return 0
    return item.amountMinor + item.monthlyDepositMinor * ChronoUnit.MONTHS.between(start, end)
}

private fun grow(principal: Long, rateBps: Int, perYear: Int, from: LocalDate, to: LocalDate): Long {
    if (principal == 0L) return 0
    val mc = MathContext.DECIMAL64
    val r = BigDecimal(rateBps).divide(BigDecimal(10_000), mc)
    val monthsPer = 12 / perYear
    val periods = (ChronoUnit.MONTHS.between(from, to) / monthsPer).toInt()
    val afterPeriods = from.plusMonths(periods.toLong() * monthsPer)
    val days = ChronoUnit.DAYS.between(afterPeriods, to)
    val compounded = BigDecimal.ONE.add(r.divide(BigDecimal(perYear), mc)).pow(periods, mc)
    val simple = BigDecimal.ONE.add(r.multiply(BigDecimal(days)).divide(BigDecimal(365), mc))
    return BigDecimal(principal).multiply(compounded, mc).multiply(simple, mc).setScale(0, RoundingMode.HALF_UP).toLong()
}
