package com.aiyu.worth.core.money

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

/** One row of the amortization schedule. Amounts in minor units. */
data class Installment(
    val number: Int,
    val dueDate: LocalDate,
    val amount: Long,
    val interest: Long,
    val principal: Long,
    val balanceAfter: Long,
)

/** EMI and schedule math (03-DATA-MODEL.md §3). Pure, unit tested. */
object EmiCalculator {
    private val MC = MathContext.DECIMAL128
    const val MAX_RATE_BPS = 6000
    const val MAX_TENURE = 480

    private fun monthlyRate(annualRateBps: Int): BigDecimal =
        BigDecimal(annualRateBps).divide(BigDecimal(120_000), MC)

    /**
     * EMI in minor units. r > 0: standard formula rounded HALF_UP to a whole currency unit ([minorPerUnit]).
     * r = 0 (no-cost EMI): floor(P / n) to a whole unit; the schedule's last row absorbs the remainder.
     */
    fun emi(principal: Long, annualRateBps: Int, tenureMonths: Int, minorPerUnit: Long = 100): Long {
        require(principal > 0 && tenureMonths in 1..MAX_TENURE && annualRateBps in 0..MAX_RATE_BPS)
        val unit = BigDecimal(minorPerUnit)
        if (annualRateBps == 0) {
            return BigDecimal(principal).divide(BigDecimal(tenureMonths).multiply(unit), 0, RoundingMode.FLOOR).multiply(unit).toLong()
        }
        val r = monthlyRate(annualRateBps)
        val pow = BigDecimal.ONE.add(r).pow(tenureMonths, MC)
        val exact = BigDecimal(principal).multiply(r, MC).multiply(pow, MC).divide(pow.subtract(BigDecimal.ONE), MC)
        return exact.divide(unit, 0, RoundingMode.HALF_UP).multiply(unit).toLong()
    }

    /** Loan amount that [emi] repays over [tenureMonths], to a whole currency unit. */
    fun principalFor(emi: Long, annualRateBps: Int, tenureMonths: Int, minorPerUnit: Long = 100): Long {
        require(emi > 0 && tenureMonths in 1..MAX_TENURE && annualRateBps in 0..MAX_RATE_BPS)
        if (annualRateBps == 0) return emi * tenureMonths
        val r = monthlyRate(annualRateBps)
        val pow = BigDecimal.ONE.add(r).pow(tenureMonths, MC)
        val exact = BigDecimal(emi).multiply(pow.subtract(BigDecimal.ONE), MC).divide(r.multiply(pow, MC), MC)
        val unit = BigDecimal(minorPerUnit)
        return exact.divide(unit, 0, RoundingMode.HALF_UP).multiply(unit).toLong()
    }

    /**
     * Fewest months whose standard EMI is at most [emi]; the schedule's last row absorbs the difference.
     * Null when [emi] never covers the interest or needs more than [MAX_TENURE] months.
     */
    fun tenureFor(principal: Long, annualRateBps: Int, emi: Long, minorPerUnit: Long = 100): Int? {
        if (principal <= 0 || emi <= firstInterest(principal, annualRateBps)) return null
        if (emi(principal, annualRateBps, MAX_TENURE, minorPerUnit) > emi) return null
        var low = 1
        var high = MAX_TENURE
        while (low < high) {
            val mid = (low + high) / 2
            if (emi(principal, annualRateBps, mid, minorPerUnit) <= emi) high = mid else low = mid + 1
        }
        return low
    }

    /** Interest of the first installment; an EMI at or below it never closes the loan. */
    fun firstInterest(principal: Long, annualRateBps: Int): Long =
        BigDecimal(principal).multiply(monthlyRate(annualRateBps), MC).setScale(0, RoundingMode.HALF_UP).toLong()

    fun isValidOverride(emi: Long, principal: Long, annualRateBps: Int, tenureMonths: Int): Boolean =
        emi > firstInterest(principal, annualRateBps) && emi > 0 && tenureMonths > 0

    /** Due date of installment [number] (1-based): month of [firstDue] + (number − 1) on [emiDay], clamped. */
    fun dueDate(firstDue: LocalDate, emiDay: Int, number: Int): LocalDate =
        YearMonth.from(firstDue).plusMonths((number - 1).toLong()).clampedDay(emiDay)

    /** Full schedule; the last row pays the remaining balance so it closes at exactly 0. */
    fun schedule(principal: Long, annualRateBps: Int, tenureMonths: Int, emi: Long, firstDue: LocalDate, emiDay: Int): List<Installment> {
        val r = monthlyRate(annualRateBps)
        var balance = principal
        val rows = ArrayList<Installment>(tenureMonths)
        for (k in 1..tenureMonths) {
            val interest = BigDecimal(balance).multiply(r, MC).setScale(0, RoundingMode.HALF_UP).toLong()
            val last = k == tenureMonths || balance + interest <= emi
            val principalPart = if (last) balance else emi - interest
            balance -= principalPart
            rows += Installment(k, dueDate(firstDue, emiDay, k), principalPart + interest, interest, principalPart, balance)
            if (last) break
        }
        return rows
    }
}
