package com.aiyu.worth.core.export

import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.db.LoanType
import com.aiyu.worth.core.db.PayMethod
import com.aiyu.worth.core.db.RateType
import com.aiyu.worth.core.db.SubKind
import com.aiyu.worth.core.db.VaultType
import com.aiyu.worth.core.money.EmiState
import com.aiyu.worth.core.money.MonthKey
import com.aiyu.worth.core.money.chargesBetween
import com.aiyu.worth.core.money.loanStatus
import com.aiyu.worth.core.money.monthSummary
import com.aiyu.worth.core.money.monthlyCost
import com.aiyu.worth.core.money.netWorth
import com.aiyu.worth.core.money.nextCharge
import com.aiyu.worth.core.money.vaultValueOn
import java.time.LocalDate

/**
 * Everything an export (xlsx, pdf) prints, resolved from a [Ledger]. Pure Kotlin: money is `Long` minor units, rates are
 * basis points, enums stay enums (writers map them to text with `ExportLabels`).
 */
data class ExportReport(
    val generatedAt: LocalDate,
    val currencyCode: String,
    /** Shown in front of amounts, e.g. the rupee sign. */
    val currencySymbol: String,
    val fractionDigits: Int,
    val from: MonthKey,
    val to: MonthKey,
    /** One entry per month from..to inclusive, oldest first, empty months included. */
    val months: List<MonthReport>,
    val categoryMatrix: CategoryMatrix,
    val loans: List<LoanRow>,
    val subscriptions: List<SubRow>,
    val vault: List<VaultRow>,
    val netWorth: NetWorthRow,
)

data class MonthReport(
    val month: MonthKey,
    val incomeReceived: Long,
    val incomeExpected: Long,
    /** The figure the month is judged on: expected when nothing was received. */
    val incomeUsed: Long,
    val incomeIsExpected: Boolean,
    val emiDue: Long,
    val emiPaid: Long,
    val subscriptions: Long,
    val spent: Long,
    val left: Long,
    /** left / incomeUsed in basis points (can be negative); 0 when there is no income. */
    val savingsRateBps: Long,
    val incomes: List<IncomeRow>,
    val emis: List<EmiRow>,
    val subscriptionCharges: List<SubChargeRow>,
    val expenses: List<ExpenseRow>,
    val categories: List<CategoryTotal>,
)

data class IncomeRow(val date: LocalDate, val source: String?, val amount: Long, val note: String)
data class EmiRow(val loan: String, val installmentNo: Int, val dueDate: LocalDate, val amount: Long, val state: EmiState)
data class SubChargeRow(val name: String, val kind: SubKind, val date: LocalDate, val amount: Long)
data class ExpenseRow(val date: LocalDate, val category: String, val amount: Long, val method: PayMethod, val paidFrom: String?, val note: String)

/** [shareBps] = this category's part of the month's spending; [budget] = monthly limit, null when none. */
data class CategoryTotal(val name: String, val amount: Long, val shareBps: Long, val budget: Long?)

/** Category by month over the whole range; every row has one amount per entry of [ExportReport.months]. */
data class CategoryMatrix(val rows: List<CategoryMatrixRow>)
data class CategoryMatrixRow(val name: String, val perMonth: List<Long>) {
    val total: Long get() = perMonth.sum()
}

enum class LoanRowState { ACTIVE, OVERDUE, CLOSED }

data class LoanRow(
    val name: String,
    val lender: String,
    val type: LoanType,
    val principal: Long,
    val annualRateBps: Int,
    val rateType: RateType,
    val tenureMonths: Int,
    val emi: Long,
    val paidCount: Int,
    val remainingPrincipal: Long,
    val nextDue: LocalDate?,
    val state: LoanRowState,
)

/** Active charges come first in [ExportReport.subscriptions]. */
data class SubRow(
    val name: String,
    val kind: SubKind,
    val amount: Long,
    val everyMonths: Int,
    val monthlyCost: Long,
    val start: LocalDate,
    val nextCharge: LocalDate?,
    val cancelled: LocalDate?,
    val paidFrom: String?,
) {
    val active: Boolean get() = cancelled == null
}

data class VaultRow(val name: String, val type: VaultType, val value: Long, val goal: Long?)

data class NetWorthRow(val assets: Long, val debt: Long) {
    val net: Long get() = assets - debt
}

fun buildExportReport(
    ledger: Ledger,
    from: MonthKey,
    to: MonthKey,
    today: LocalDate,
    currencyCode: String,
    fractionDigits: Int,
    currencySymbol: String = currencyCode,
): ExportReport {
    val first = minOf(from, to)
    val last = maxOf(from, to)
    val keys = generateSequence(first) { it + 1 }.takeWhile { it <= last }.toList()
    val categoryName = ledger.categories.associate { it.id to it.name }
    val sourceName = ledger.sources.associate { it.id to it.name }
    val budgets = ledger.budgets.associate { it.categoryId to it.monthlyLimitMinor }
    fun category(id: Long) = categoryName[id] ?: "?"
    fun source(id: Long?): String? = id?.let { sourceName[it] }

    val months = keys.map { m ->
        val s = monthSummary(m, today, ledger.sources, ledger.entries, ledger.loans, ledger.payments, ledger.expenses, ledger.incomeOverrides, ledger.subscriptions)
        MonthReport(
            month = m,
            incomeReceived = s.incomeReceived,
            incomeExpected = s.incomeExpected,
            incomeUsed = s.income,
            incomeIsExpected = s.incomeIsExpected,
            emiDue = s.emiDue,
            emiPaid = s.emiPaid,
            subscriptions = s.subscriptions,
            spent = s.spent,
            left = s.left,
            savingsRateBps = if (s.income > 0) s.left * 10_000 / s.income else 0,
            incomes = ledger.entries.filter { it.month == m.value }.sortedWith(compareBy({ it.receivedEpochDay }, { it.id }))
                .map { IncomeRow(LocalDate.ofEpochDay(it.receivedEpochDay), source(it.sourceId), it.amountMinor, it.note) },
            emis = s.emis.map { EmiRow(it.loan.name, it.installment.number, it.installment.dueDate, it.installment.amount, it.state) },
            subscriptionCharges = ledger.subscriptions
                .flatMap { sub -> sub.chargesBetween(m.firstDay, m.lastDay).map { SubChargeRow(sub.name, sub.kind, it, sub.amountMinor) } }
                .sortedWith(compareBy({ it.date }, { it.name })),
            expenses = ledger.expenses.filter { it.month == m.value }.sortedWith(compareBy({ it.spentEpochDay }, { it.id }))
                .map { ExpenseRow(LocalDate.ofEpochDay(it.spentEpochDay), category(it.categoryId), it.amountMinor, it.method, source(it.incomeId), it.note) },
            categories = s.byCategory.map { (id, amount) ->
                CategoryTotal(category(id), amount, if (s.spent > 0) amount * 10_000 / s.spent else 0, budgets[id])
            },
        )
    }

    val perCategory = ledger.expenses.filter { it.month in first.value..last.value }.groupBy { it.categoryId }
    val matrix = perCategory.map { (id, list) ->
        CategoryMatrixRow(category(id), keys.map { k -> list.filter { it.month == k.value }.sumOf { it.amountMinor } })
    }.sortedWith(compareByDescending<CategoryMatrixRow> { it.total }.thenBy { it.name })

    val loans = ledger.loans.map { loanStatus(it, ledger.payments, today) }.map { st ->
        LoanRow(
            name = st.loan.name, lender = st.loan.lender, type = st.loan.type, principal = st.loan.principalMinor,
            annualRateBps = st.loan.annualRateBps, rateType = st.loan.rateType, tenureMonths = st.loan.tenureMonths, emi = st.loan.emiMinor,
            paidCount = st.paidCount, remainingPrincipal = if (st.isClosed) 0 else st.outstanding,
            nextDue = if (st.isClosed) null else st.next?.installment?.dueDate,
            state = when { st.isClosed -> LoanRowState.CLOSED; st.overdue.isNotEmpty() -> LoanRowState.OVERDUE; else -> LoanRowState.ACTIVE },
        )
    }.sortedWith(compareBy<LoanRow> { it.state == LoanRowState.CLOSED }.thenBy { it.name })

    val subs = ledger.subscriptions.map {
        SubRow(
            name = it.name, kind = it.kind, amount = it.amountMinor, everyMonths = it.everyMonths, monthlyCost = it.monthlyCost,
            start = LocalDate.ofEpochDay(it.startEpochDay), nextCharge = it.nextCharge(today),
            cancelled = it.cancelledEpochDay?.let(LocalDate::ofEpochDay), paidFrom = source(it.linkedIncomeId),
        )
    }.sortedWith(compareBy<SubRow> { !it.active }.thenBy { it.name })

    val vault = ledger.vault.map { VaultRow(it.name, it.type, vaultValueOn(it, today), it.goalMinor) }.sortedByDescending { it.value }
    val nw = netWorth(ledger.vault, ledger.loans, ledger.payments, today)

    return ExportReport(
        generatedAt = today, currencyCode = currencyCode, currencySymbol = currencySymbol, fractionDigits = fractionDigits,
        from = first, to = last, months = months, categoryMatrix = CategoryMatrix(matrix),
        loans = loans, subscriptions = subs, vault = vault, netWorth = NetWorthRow(nw.assets, nw.debt),
    )
}
