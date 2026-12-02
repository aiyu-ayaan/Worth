package com.aiyu.worth.core.money

import com.aiyu.worth.core.db.RateType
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

    private fun flatTotalInterest(principal: BigDecimal, annualRateBps: Int, months: Int): BigDecimal =
        principal.multiply(BigDecimal(annualRateBps), MC).multiply(BigDecimal(months), MC).divide(BigDecimal(120_000), MC)

    /** Unrounded EMI in minor units. FLAT: (P + P·rate·n/12) / n. REDUCING: the standard formula. */
    private fun exactEmi(principal: BigDecimal, annualRateBps: Int, months: Int, type: RateType): BigDecimal {
        if (annualRateBps == 0) return principal.divide(BigDecimal(months), MC)
        if (type == RateType.FLAT) return principal.add(flatTotalInterest(principal, annualRateBps, months), MC).divide(BigDecimal(months), MC)
        val r = monthlyRate(annualRateBps)
        val pow = BigDecimal.ONE.add(r).pow(months, MC)
        return principal.multiply(r, MC).multiply(pow, MC).divide(pow.subtract(BigDecimal.ONE), MC)
    }

    /**
     * EMI in minor units. r > 0: [type]'s formula rounded HALF_UP to a whole currency unit ([minorPerUnit]).
     * r = 0 (no-cost EMI): floor(P / n) to a whole unit; the schedule's last row absorbs the remainder.
     */
    fun emi(principal: Long, annualRateBps: Int, tenureMonths: Int, minorPerUnit: Long = 100, type: RateType = RateType.REDUCING): Long {
        require(principal > 0 && tenureMonths in 1..MAX_TENURE && annualRateBps in 0..MAX_RATE_BPS)
        val unit = BigDecimal(minorPerUnit)
        if (annualRateBps == 0) {
            return BigDecimal(principal).divide(BigDecimal(tenureMonths).multiply(unit), 0, RoundingMode.FLOOR).multiply(unit).toLong()
        }
        return exactEmi(BigDecimal(principal), annualRateBps, tenureMonths, type).divide(unit, 0, RoundingMode.HALF_UP).multiply(unit).toLong()
    }

    /** Loan amount that [emi] repays over [tenureMonths], to a whole currency unit. */
    fun principalFor(emi: Long, annualRateBps: Int, tenureMonths: Int, minorPerUnit: Long = 100, type: RateType = RateType.REDUCING): Long {
        require(emi > 0 && tenureMonths in 1..MAX_TENURE && annualRateBps in 0..MAX_RATE_BPS)
        if (annualRateBps == 0) return emi * tenureMonths
        val exact = if (type == RateType.FLAT) {
            // P · (1 + rate·n/12) = EMI · n
            val growth = BigDecimal.ONE.add(BigDecimal(annualRateBps).multiply(BigDecimal(tenureMonths), MC).divide(BigDecimal(120_000), MC), MC)
            BigDecimal(emi).multiply(BigDecimal(tenureMonths), MC).divide(growth, MC)
        } else {
            val r = monthlyRate(annualRateBps)
            val pow = BigDecimal.ONE.add(r).pow(tenureMonths, MC)
            BigDecimal(emi).multiply(pow.subtract(BigDecimal.ONE), MC).divide(r.multiply(pow, MC), MC)
        }
        val unit = BigDecimal(minorPerUnit)
        return exact.divide(unit, 0, RoundingMode.HALF_UP).multiply(unit).toLong()
    }

    /**
     * Fewest months whose standard EMI is at most [emi]; the schedule's last row absorbs the difference.
     * Null when [emi] never covers the interest or needs more than [MAX_TENURE] months.
     */
    fun tenureFor(principal: Long, annualRateBps: Int, emi: Long, minorPerUnit: Long = 100, type: RateType = RateType.REDUCING): Int? {
        if (principal <= 0 || emi <= firstInterest(principal, annualRateBps)) return null
        if (emi(principal, annualRateBps, MAX_TENURE, minorPerUnit, type) > emi) return null
        var low = 1
        var high = MAX_TENURE
        while (low < high) {
            val mid = (low + high) / 2
            if (emi(principal, annualRateBps, mid, minorPerUnit, type) <= emi) high = mid else low = mid + 1
        }
        return low
    }

    /**
     * The annual rate (basis points) at which [principal] repaid by [emi] over [tenureMonths] fits [type], the
     * closest whole basis point. Null when the EMI repays less than was borrowed or the rate would pass [MAX_RATE_BPS].
     */
    fun rateFor(principal: Long, emi: Long, tenureMonths: Int, type: RateType = RateType.REDUCING): Int? =
        solveRate(BigDecimal(principal), BigDecimal(emi), tenureMonths, type)

    /** [rateBps] of [from], restated as the rate of [to] that gives the same EMI. Lets a flat quote be compared to a reducing one. */
    fun equivalentRate(principal: Long, rateBps: Int, tenureMonths: Int, from: RateType, to: RateType): Int? {
        if (from == to) return rateBps
        return solveRate(BigDecimal(principal), exactEmi(BigDecimal(principal), rateBps, tenureMonths, from), tenureMonths, to)
    }

    private fun solveRate(principal: BigDecimal, emi: BigDecimal, months: Int, type: RateType): Int? {
        if (principal.signum() <= 0 || emi.signum() <= 0 || months !in 1..MAX_TENURE) return null
        // Allow for an EMI rounded down to a whole unit: below P/n by under 0.5% still means "no interest".
        if (emi.multiply(BigDecimal(months)) < principal.multiply(BigDecimal("0.995"))) return null
        if (exactEmi(principal, MAX_RATE_BPS, months, type) < emi) return null
        // EMI grows with the rate, so the smallest rate whose EMI reaches it brackets the answer.
        var low = 0
        var high = MAX_RATE_BPS
        while (low < high) {
            val mid = (low + high) / 2
            if (exactEmi(principal, mid, months, type) >= emi) high = mid else low = mid + 1
        }
        if (low == 0) return 0
        val below = (exactEmi(principal, low - 1, months, type) - emi).abs()
        val at = (exactEmi(principal, low, months, type) - emi).abs()
        return if (below < at) low - 1 else low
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
    fun schedule(principal: Long, annualRateBps: Int, tenureMonths: Int, emi: Long, firstDue: LocalDate, emiDay: Int, type: RateType = RateType.REDUCING): List<Installment> {
        val r = monthlyRate(annualRateBps)
        // FLAT charges the same interest every month: the whole term's interest split evenly.
        val flatMonthly = flatTotalInterest(BigDecimal(principal), annualRateBps, tenureMonths).divide(BigDecimal(tenureMonths), MC).setScale(0, RoundingMode.HALF_UP).toLong()
        var balance = principal
        val rows = ArrayList<Installment>(tenureMonths)
        for (k in 1..tenureMonths) {
            val interest = if (type == RateType.FLAT) flatMonthly else BigDecimal(balance).multiply(r, MC).setScale(0, RoundingMode.HALF_UP).toLong()
            val last = k == tenureMonths || balance + interest <= emi
            val principalPart = if (last) balance else emi - interest
            balance -= principalPart
            rows += Installment(k, dueDate(firstDue, emiDay, k), principalPart + interest, interest, principalPart, balance)
            if (last) break
        }
        return rows
    }
}
