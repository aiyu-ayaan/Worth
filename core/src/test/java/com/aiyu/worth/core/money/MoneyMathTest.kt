package com.aiyu.worth.core.money

import com.aiyu.worth.core.db.Subscription
import com.aiyu.worth.core.db.Expense
import com.aiyu.worth.core.db.IncomeEntry
import com.aiyu.worth.core.db.IncomeSource
import com.aiyu.worth.core.db.IncomeType
import com.aiyu.worth.core.db.Loan
import com.aiyu.worth.core.db.LoanType
import com.aiyu.worth.core.db.RateType
import com.aiyu.worth.core.db.PayMethod
import com.aiyu.worth.core.db.Recurrence
import com.aiyu.worth.core.db.Compounding
import com.aiyu.worth.core.db.IncomeOverride
import com.aiyu.worth.core.db.VaultItem
import com.aiyu.worth.core.db.VaultType
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every (test) rule of development/docs/03-DATA-MODEL.md. Amounts in paise. */
class MoneyMathTest {
    private val lakh = 100_000L * 100

    @Test fun emiStandard() {
        assertEquals(9_650_00L, EmiCalculator.emi(10 * lakh, 1000, 240))
        assertEquals(26_035_00L, EmiCalculator.emi(30 * lakh, 850, 240))
    }

    @Test fun flatEmiChargesInterestOnTheFullAmount() {
        // 1,00,000 at 12% flat for 12 months: interest 12,000, EMI (1,12,000 / 12) = 9,333.33 -> 9,333.
        assertEquals(9_333_00L, EmiCalculator.emi(1_00_000_00, 1200, 12, type = RateType.FLAT))
    }

    @Test fun flatScheduleSpreadsInterestEvenlyAndCloses() {
        val rows = EmiCalculator.schedule(1_00_000_00, 1200, 12, 9_333_00, LocalDate.of(2026, 1, 5), 5, RateType.FLAT)
        assertEquals(12, rows.size)
        assertTrue(rows.all { it.interest == 1_000_00L })
        assertEquals(12_000_00L, rows.sumOf { it.interest })
        assertEquals(0L, rows.last().balanceAfter)
    }

    @Test fun rateIsSolvedFromAmountEmiAndTenure() {
        val reducing = EmiCalculator.rateFor(10 * lakh, 9_650_00, 240)!!
        assertTrue(reducing in 999..1001)
        val flat = EmiCalculator.rateFor(1_00_000_00, 9_333_00, 12, RateType.FLAT)!!
        assertTrue(flat in 1199..1201)
        assertEquals(0, EmiCalculator.rateFor(1_20_000_00, 10_000_00, 12))
    }

    @Test fun rateHasNoAnswerWhenEmiCannotRepayOrIsAbsurd() {
        assertNull(EmiCalculator.rateFor(1_00_000_00, 5_000_00, 12)) // pays back less than borrowed
        assertNull(EmiCalculator.rateFor(1_00_000_00, 99_000_00, 2)) // would need over 60%
    }

    @Test fun flatRateConvertsToItsReducingEquivalent() {
        val reducing = EmiCalculator.equivalentRate(1_00_000_00, 1200, 12, RateType.FLAT, RateType.REDUCING)!!
        assertTrue(reducing in 2100..2200) // 12% flat over a year is about 21.5% reducing
        val back = EmiCalculator.equivalentRate(1_00_000_00, reducing, 12, RateType.REDUCING, RateType.FLAT)!!
        assertTrue(back in 1195..1205)
    }

    @Test fun flatAmountAndTenureRoundTrip() {
        assertTrue(kotlin.math.abs(EmiCalculator.principalFor(9_333_00, 1200, 12, type = RateType.FLAT) - 1_00_000_00L) <= 100_00)
        assertEquals(12, EmiCalculator.tenureFor(1_00_000_00, 1200, 9_333_00, type = RateType.FLAT))
    }

    @Test fun noCostEmiSplitsRemainderIntoLastInstallment() {
        val emi = EmiCalculator.emi(10_000_00, 0, 3)
        assertEquals(3_333_00L, emi)
        val rows = EmiCalculator.schedule(10_000_00, 0, 3, emi, LocalDate.of(2026, 1, 5), 5)
        assertEquals(listOf(3_333_00L, 3_333_00L, 3_334_00L), rows.map { it.amount })
        assertEquals(0L, rows.last().balanceAfter)
    }

    @Test fun scheduleClosesAtZeroAndPrincipalSumsToLoan() {
        val p = 30 * lakh
        val emi = EmiCalculator.emi(p, 850, 240)
        val rows = EmiCalculator.schedule(p, 850, 240, emi, LocalDate.of(2026, 1, 5), 5)
        assertEquals(240, rows.size)
        assertEquals(0L, rows.last().balanceAfter)
        assertEquals(p, rows.sumOf { it.principal })
    }

    @Test fun overrideBelowFirstInterestIsRejected() {
        val firstInterest = EmiCalculator.firstInterest(10 * lakh, 1200)
        assertEquals(10_000_00L, firstInterest)
        assertFalse(EmiCalculator.isValidOverride(firstInterest, 10 * lakh, 1200, 60))
        assertTrue(EmiCalculator.isValidOverride(firstInterest + 100, 10 * lakh, 1200, 60))
    }

    @Test fun dueDatesClampToShortMonths() {
        val first = LocalDate.of(2026, 1, 31)
        assertEquals(LocalDate.of(2026, 2, 28), EmiCalculator.dueDate(first, 31, 2))
        assertEquals(LocalDate.of(2026, 4, 30), EmiCalculator.dueDate(first, 31, 4))
        assertEquals(LocalDate.of(2028, 2, 29), YearMonth.of(2028, 2).clampedDay(31))
    }

    @Test fun payCycleClampsPayday31() {
        assertEquals(LocalDate.of(2026, 1, 31)..LocalDate.of(2026, 2, 27), payCycle(31, LocalDate.of(2026, 2, 10)))
        assertEquals(LocalDate.of(2026, 2, 28)..LocalDate.of(2026, 3, 30), payCycle(31, LocalDate.of(2026, 3, 1)))
        assertEquals(LocalDate.of(2026, 11, 1)..LocalDate.of(2026, 11, 30), payCycle(1, LocalDate.of(2026, 11, 30)))
    }

    private val salary = IncomeSource(id = 1, name = "Salary", type = IncomeType.SALARY, amountMinor = 1_20_000_00, recurrence = Recurrence.MONTHLY, payDay = 1, startEpochDay = LocalDate.of(2026, 1, 1).toEpochDay(), toneKey = "GREEN")
    @Test fun netWorthIsVaultMinusOpenLoanOutstanding() {
        val today = LocalDate.of(2026, 12, 10)
        val vault = listOf(
            VaultItem(name = "FD", type = VaultType.DEPOSIT, amountMinor = 50_000_00, toneKey = "TEAL"),
            VaultItem(name = "Savings", type = VaultType.SAVINGS, amountMinor = 20_000_00, toneKey = "GREEN"),
        )
        val open = loan(1, 1_000_00, null)          // Nov 5 and Dec 5 auto-debited: 8 of 10 left
        val closed = loan(2, 5_000_00, null).copy(closedEpochDay = today.toEpochDay())
        val w = netWorth(vault, listOf(open, closed), emptyList(), today)
        assertEquals(70_000_00L, w.assets)
        assertEquals(8_000_00L, w.debt)
        assertEquals(62_000_00L, w.net)
        assertEquals(-8_000_00L, netWorth(emptyList(), listOf(open), emptyList(), today).net)
    }

    @Test fun todayAllowanceStaysFixedWhileSpending() {
        // 31 000 left this morning, 31 days to go: 1 000 a day. Spending 400 today leaves 600 for today.
        val b = todayBudget(left = 30_600_00, spentToday = 400_00, daysLeft = 31)
        assertEquals(1_000_00L, b.allowance)
        assertEquals(600_00L, b.leftToday)
        assertEquals(1_020_00L, b.tomorrowAllowance)
        val over = todayBudget(left = 29_500_00, spentToday = 1_500_00, daysLeft = 31)
        assertTrue(over.isOver)
        assertEquals(-500_00L, over.leftToday)
        assertNull(todayBudget(left = 500_00, spentToday = 0, daysLeft = 1).tomorrowAllowance)
    }

    @Test fun forecastProjectsAndFindsRunOutDay() {
        // 30-day month, budget 30 000, 2 000 a day for 5 days: projects 60 000, runs out on day 15.
        val f = spendForecast(List(5) { 2_000_00L }, 30, 30_000_00)
        assertEquals(10_000_00L, f.spentSoFar)
        assertEquals(2_000_00L, f.dailyAverage)
        assertEquals(60_000_00L, f.projected)
        assertEquals(15, f.runsOutDay)
        assertTrue(f.reliable)
        // On pace: lasts the month.
        assertNull(spendForecast(List(10) { 500_00L }, 30, 30_000_00).runsOutDay)
        // Already gone: the day the running total crossed the budget.
        assertEquals(3, spendForecast(listOf(10_000_00L, 10_000_00L, 15_000_00L, 0L), 30, 30_000_00).runsOutDay)
        assertFalse(spendForecast(listOf(100_00L), 30, 30_000_00).reliable)
    }

    @Test fun streakCountsDaysUnderLimitEndingYesterday() {
        assertEquals(2, underLimitStreak(listOf(5_000L, 900L, 1_000L, 99_999L), 1_000L))
        assertEquals(0, underLimitStreak(listOf(900L, 2_000L, 0L), 1_000L))
        assertEquals(0, underLimitStreak(listOf(0L), 1_000L))
    }

    @Test fun affordCheckThreeOutcomes() {
        // 31 000 left this morning, nothing spent yet, 31 days: limit 1 000 today.
        val ok = affordCheck(amount = 600_00, left = 31_000_00, spentToday = 0, daysLeft = 31)
        assertEquals(AffordVerdict.WITHIN_TODAY, ok.verdict)
        assertEquals(400_00L, ok.leftTodayAfter)
        assertEquals(0.6f, ok.daysOfLimit!!, 0.001f)
        val overToday = affordCheck(amount = 4_000_00, left = 31_000_00, spentToday = 0, daysLeft = 31)
        assertEquals(AffordVerdict.OVER_TODAY, overToday.verdict)
        assertEquals(-3_000_00L, overToday.leftTodayAfter)
        assertEquals(900_00L, overToday.tomorrowAllowanceAfter) // 27 000 over 30 days
        assertEquals(4f, overToday.daysOfLimit!!, 0.001f)
        val overMonth = affordCheck(amount = 40_000_00, left = 31_000_00, spentToday = 0, daysLeft = 31)
        assertEquals(AffordVerdict.OVER_MONTH, overMonth.verdict)
        assertEquals(-9_000_00L, overMonth.monthLeftAfter)
    }

    @Test fun extraPayEveryThreeMonthsAndOverride() {
        val salary = IncomeSource(id = 1, name = "S", type = IncomeType.SALARY, amountMinor = 34_000_00, recurrence = Recurrence.MONTHLY, payDay = 1,
            startEpochDay = LocalDate.of(2026, 1, 1).toEpochDay(), toneKey = "GREEN", extraMinor = 6_000_00, extraEveryMonths = 3, extraStartMonth = 202603)
        assertEquals(0L, salary.extraIn(202602))
        assertEquals(6_000_00L, salary.extraIn(202603))
        assertEquals(0L, salary.extraIn(202605))
        assertEquals(6_000_00L, salary.extraIn(202606))
        assertEquals(6_000_00L, salary.extraIn(202703)) // across a year
        assertEquals(40_000_00L, expectedIncome(listOf(salary), LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30)))
        val ov = listOf(IncomeOverride(sourceId = 1, month = 202606, amountMinor = 41_500_00))
        assertEquals(41_500_00L, expectedIncome(listOf(salary), LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30), ov))
        val cycle = incomeCycle(salary, LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 10), emptyList(), emptyList(), emptyList(), emptyList(), ov)
        assertEquals(41_500_00L, cycle.expected)
        assertTrue(cycle.isOverridden)
        assertEquals(6_000_00L, incomeCycle(salary, LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 10), emptyList(), emptyList(), emptyList(), emptyList()).extra)
    }

    @Test fun fixedDepositCompoundsQuarterlyAndStopsAtMaturity() {
        val start = LocalDate.of(2026, 1, 1)
        val fd = VaultItem(name = "FD", type = VaultType.DEPOSIT, amountMinor = 1_00_000_00, toneKey = "TEAL", rateBps = 700,
            compounding = Compounding.QUARTERLY, startEpochDay = start.toEpochDay(), maturityEpochDay = start.plusYears(1).toEpochDay())
        // 1,00,000 × 1.0175^4 = 1,07,185.90
        assertEquals(1_07_185_90L, vaultValueOn(fd, start.plusYears(1)))
        assertEquals(1_07_185_90L, vaultValueOn(fd, start.plusYears(3))) // frozen after maturity
        assertEquals(1_00_000_00L, vaultValueOn(fd, start))
        assertEquals(0L, vaultValueOn(fd, start.minusDays(1)))
        // Half a quarter in: simple interest on the days after the last full period.
        assertTrue(vaultValueOn(fd, start.plusDays(45)) in 1_00_800_00L..1_00_900_00L)
    }

    @Test fun recurringDepositAddsEachMonth() {
        val start = LocalDate.of(2026, 1, 1)
        val rd = VaultItem(name = "RD", type = VaultType.DEPOSIT, amountMinor = 0, toneKey = "TEAL", rateBps = 1200,
            compounding = Compounding.MONTHLY, startEpochDay = start.toEpochDay(), monthlyDepositMinor = 1_000_00)
        // Deposits on 1 Feb (one month of 1 % interest by 1 Mar) and 1 Mar (none yet): 1,010 + 1,000.
        assertEquals(2_010_00L, vaultValueOn(rd, LocalDate.of(2026, 3, 1)))
        assertEquals(2_000_00L, vaultInvestedOn(rd, LocalDate.of(2026, 3, 1)))
        // Hand-valued items are what the user typed.
        assertEquals(5_00L, vaultValueOn(VaultItem(name = "C", type = VaultType.CASH, amountMinor = 5_00, toneKey = "LIME"), start))
    }

    private fun loan(id: Long, emi: Long, linked: Long?, auto: Boolean = true) = Loan(id = id, name = "L$id", type = LoanType.PERSONAL, principalMinor = emi * 10, annualRateBps = 0, tenureMonths = 10, firstEmiEpochDay = LocalDate.of(2026, 11, 5).toEpochDay(), emiDay = 5, emiMinor = emi, linkedIncomeId = linked, autoDebit = auto, toneKey = "INDIGO")
    private fun spend(amount: Long, day: LocalDate, income: Long? = 1) = Expense(amountMinor = amount, categoryId = 1, spentEpochDay = day.toEpochDay(), month = MonthKey.of(day).value, method = PayMethod.UPI, incomeId = income)

    @Test fun takeHomeSubtractsLinkedActiveEmisOnly() {
        val loans = listOf(loan(1, 26_035_00, 1), loan(2, 5_000_00, 1), loan(3, 9_999_00, null), loan(4, 1_000_00, 1).copy(closedEpochDay = 1))
        assertEquals(88_965_00L, takeHome(salary, loans))
    }

    @Test fun monthUsesExpectedUntilReceivedAndLeftCanGoNegative() {
        val today = LocalDate.of(2026, 11, 21)
        val nov = MonthKey(202611)
        val loans = listOf(loan(1, 50_000_00, 1))
        val expenses = listOf(spend(80_000_00, LocalDate.of(2026, 11, 10)))
        val expected = monthSummary(nov, today, listOf(salary), emptyList(), loans, emptyList(), expenses)
        assertTrue(expected.incomeIsExpected)
        assertEquals(1_20_000_00L, expected.income)
        assertEquals(-10_000_00L, expected.left)
        assertEquals(0L, expected.safeToSpendPerDay)

        val received = listOf(IncomeEntry(sourceId = 1, amountMinor = 1_50_000_00, receivedEpochDay = LocalDate.of(2026, 11, 1).toEpochDay(), month = 202611))
        val actual = monthSummary(nov, today, listOf(salary), received, loans, emptyList(), expenses)
        assertFalse(actual.incomeIsExpected)
        assertEquals(20_000_00L, actual.left)
        assertEquals(10, actual.daysLeft) // 21..30 Nov, today counts
        assertEquals(2_000_00L, actual.safeToSpendPerDay)
        assertNull(monthSummary(MonthKey(202610), today, listOf(salary), received, loans, emptyList(), expenses).safeToSpendPerDay)
    }

    @Test fun incomeCycleSafeToSpendAndPace() {
        val today = LocalDate.of(2026, 11, 11)
        val cycle = incomeCycle(salary, today, today, emptyList(), listOf(loan(1, 40_000_00, 1), loan(2, 7_000_00, null)), emptyList(),
            listOf(spend(50_000_00, LocalDate.of(2026, 11, 3)), spend(9_000_00, LocalDate.of(2026, 11, 4), income = null)))
        assertNull(cycle.credited)
        assertEquals(40_000_00L, cycle.emiTotal) // only the linked loan
        assertEquals(50_000_00L, cycle.spent)   // only expenses paid from this income
        assertEquals(30_000_00L, cycle.left)
        assertEquals(20, cycle.daysLeft)        // 11..30 Nov
        assertEquals(1_500_00L, cycle.safeToSpendPerDay)
        assertTrue(cycle.paceWarning)           // 75 % used, 33 % of time gone
        val future = incomeCycle(salary, LocalDate.of(2026, 12, 2), today, emptyList(), listOf(loan(1, 40_000_00, 1)), emptyList(), emptyList())
        assertFalse(future.isCurrent)
        assertFalse(future.paceWarning)         // no pace advice for a cycle that has not started
    }

    @Test fun manualLoanShowsOverdueAndAutoDebitDoesNot() {
        val today = LocalDate.of(2026, 12, 20)
        val manual = loanStatus(loan(1, 1_000_00, null, auto = false), emptyList(), today)
        assertEquals(2, manual.overdue.size) // 5 Nov, 5 Dec
        val auto = loanStatus(loan(2, 1_000_00, null), emptyList(), today)
        assertEquals(2, auto.paidCount)
        assertEquals(EmiState.UPCOMING, auto.next?.state)
    }

    @Test fun principalAndTenureInvertTheEmi() {
        for ((p, rate, n) in listOf(Triple(10_00_000_00L, 850, 240), Triple(5_00_000_00L, 1200, 60), Triple(60_000_00L, 0, 12), Triple(2_000_00L, 1400, 3))) {
            val emi = EmiCalculator.emi(p, rate, n)
            assertEquals(n, EmiCalculator.tenureFor(p, rate, emi))
            val back = EmiCalculator.principalFor(emi, rate, n)
            // The EMI is rounded to a whole unit, so the amount comes back within half a unit per month.
            assertTrue("$back != $p", kotlin.math.abs(back - p) <= n * 50L + 50)
            assertEquals(emi, EmiCalculator.emi(back, rate, n))
        }
    }

    @Test fun tenureRoundsUpAndRejectsAnEmiThatNeverCloses() {
        assertEquals(4, EmiCalculator.tenureFor(1_000_00L, 0, 300_00L))
        assertNull(EmiCalculator.tenureFor(10_00_000_00L, 1200, 10_000_00L)) // exactly the first month's interest
        assertNull(EmiCalculator.tenureFor(10_00_000_00L, 0, 1_000_00L)) // 1000 months
    }

    @Test fun subscriptionChargesClampToShortMonthsAndStopWhenCancelled() {
        val s = Subscription(id = 1, name = "Plan", amountMinor = 500_00, everyMonths = 1, startEpochDay = LocalDate.of(2026, 1, 31).toEpochDay(), toneKey = "BLUE")
        assertEquals(
            listOf(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31)),
            s.chargesBetween(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 3, 31)),
        )
        assertEquals(emptyList<LocalDate>(), s.chargesBetween(LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 31)))
        val cancelled = s.copy(cancelledEpochDay = LocalDate.of(2026, 2, 28).toEpochDay())
        assertEquals(500_00L, subscriptionsDue(listOf(cancelled), LocalDate.of(2026, 2, 1), LocalDate.of(2026, 3, 31)))
        assertNull(cancelled.nextCharge(LocalDate.of(2026, 2, 1)))
        val yearly = s.copy(everyMonths = 12, amountMinor = 1_200_00)
        assertEquals(LocalDate.of(2027, 1, 31), yearly.nextCharge(LocalDate.of(2026, 2, 1)))
        assertEquals(100_00L, yearly.monthlyCost)
    }

    @Test fun subscriptionsReduceMonthCycleAndTakeHome() {
        val salary = IncomeSource(id = 1, name = "Salary", type = IncomeType.SALARY, amountMinor = 10_000_00, recurrence = Recurrence.MONTHLY, payDay = 1,
            startEpochDay = LocalDate.of(2026, 1, 1).toEpochDay(), toneKey = "GREEN")
        val day = LocalDate.of(2026, 6, 10)
        val linked = Subscription(id = 1, name = "A", amountMinor = 300_00, everyMonths = 1, startEpochDay = LocalDate.of(2026, 1, 5).toEpochDay(), linkedIncomeId = 1, toneKey = "BLUE")
        val unlinked = linked.copy(id = 2, amountMinor = 200_00, linkedIncomeId = null)
        val subs = listOf(linked, unlinked)
        val month = monthSummary(MonthKey.of(day), day, listOf(salary), emptyList(), emptyList(), emptyList(), emptyList(), subscriptions = subs)
        assertEquals(500_00L, month.subscriptions)
        assertEquals(9_500_00L, month.left)
        val cycle = incomeCycle(salary, day, day, emptyList(), emptyList(), emptyList(), emptyList(), subscriptions = subs)
        assertEquals(9_700_00L, cycle.left)
        assertEquals(9_700_00L, takeHome(salary, emptyList(), subs))
    }

    @Test fun onlyCountedLoansReduceNetWorth() {
        val today = LocalDate.of(2026, 6, 10)
        val follows = Loan(id = 1, name = "L", type = LoanType.HOME, principalMinor = 1_000_00, annualRateBps = 0, tenureMonths = 10,
            firstEmiEpochDay = LocalDate.of(2027, 1, 5).toEpochDay(), emiDay = 5, emiMinor = 100_00, toneKey = "BLUE")
        val loans = listOf(follows, follows.copy(id = 2, inVault = true), follows.copy(id = 3, inVault = false))
        assertEquals(2_000_00L, netWorth(emptyList(), loans, emptyList(), today).debt)
        val off = netWorth(emptyList(), loans, emptyList(), today, loansByDefault = false)
        assertEquals(1_000_00L, off.debt)
        assertEquals(2, off.excluded)
    }

    @Test fun resumingKeepsTheMonthsItWasOffUncharged() {
        val s = Subscription(id = 7, name = "Plan", amountMinor = 100_00, everyMonths = 1, startEpochDay = LocalDate.of(2026, 1, 5).toEpochDay(),
            cancelledEpochDay = LocalDate.of(2026, 2, 10).toEpochDay(), toneKey = "BLUE")
        assertEquals(s.copy(cancelledEpochDay = null), s.resumed(LocalDate.of(2026, 2, 20)))
        val later = s.resumed(LocalDate.of(2026, 6, 10))
        assertEquals(0L, later.id)
        assertEquals(LocalDate.of(2026, 7, 5).toEpochDay(), later.startEpochDay)
    }
}
