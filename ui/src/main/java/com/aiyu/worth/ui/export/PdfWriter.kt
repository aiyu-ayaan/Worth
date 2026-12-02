package com.aiyu.worth.ui.export

import android.graphics.pdf.PdfDocument
import com.aiyu.worth.core.export.ExportLabels
import com.aiyu.worth.core.export.ExportReport
import com.aiyu.worth.core.export.LoanRowState
import com.aiyu.worth.core.export.MonthReport
import com.aiyu.worth.ui.util.MoneyFormat
import java.io.OutputStream

private const val UP = "▲"
private const val DOWN = "▼"

/**
 * A4 report: cover (totals, trend chart, category split, net worth), one section per month, then loans,
 * subscriptions and vault. Drawn twice: the first pass only counts pages so the footer can say "n / total".
 */
fun writePdf(report: ExportReport, labels: ExportLabels, palette: PdfPalette, out: OutputStream) {
    val total = PdfDocument().let { d -> try { render(d, report, labels, palette, 0) } finally { d.close() } }
    val doc = PdfDocument()
    try {
        render(doc, report, labels, palette, total)
        doc.writeTo(out)
    } finally {
        doc.close()
    }
    out.flush()
}

private fun render(doc: PdfDocument, r: ExportReport, l: ExportLabels, pal: PdfPalette, totalPages: Int): Int {
    val money = PdfMoney(r.currencyCode, r.fractionDigits, r.currencySymbol, runCatching { MoneyFormat(r.currencyCode)::short }.getOrElse { { it.toString() } })
    val kit = PdfKit(doc, pal, l.footer, l.pageOf, l.continued, totalPages)
    fun m(v: Long) = money.format(v)
    fun trend(v: Long, text: String) = (if (v > 0) "$UP " else if (v < 0) "$DOWN " else "") + text
    fun tone(v: Long) = if (v > 0) pal.income else if (v < 0) pal.spend else null

    // Cover
    kit.newPage()
    kit.text(l.reportTitle, MARGIN, kit.paint(26f, true, pal.accent), baseline = 26f)
    kit.gap(34f)
    kit.text(l.period(r.from, r.to), MARGIN, kit.paint(12f, true), baseline = 12f)
    kit.gap(16f)
    kit.text(l.generatedOn(l.formatDate(r.generatedAt)), MARGIN, kit.paint(9f, color = pal.inkMuted), baseline = 9f)
    kit.gap(22f)
    val ms = r.months
    val income = ms.sumOf { it.incomeUsed }
    val emis = ms.sumOf { it.emiDue }
    val subs = ms.sumOf { it.subscriptions }
    val spent = ms.sumOf { it.spent }
    val left = ms.sumOf { it.left }
    val rate = if (income > 0) left * 10_000 / income else 0L
    kit.kpis(listOf(
        PdfKpi(l.colIncome, m(income), valueColor = pal.income),
        PdfKpi(l.colEmis, m(emis), valueColor = pal.emi),
        PdfKpi(l.colSubscriptions, m(subs)),
        PdfKpi(l.colSpent, m(spent), valueColor = pal.spend),
        PdfKpi(l.colLeft, trend(left, money.format(left, signed = true)), valueColor = tone(left)),
        PdfKpi(l.colSavingsRate, trend(rate, pct(rate)), valueColor = tone(rate)),
    ))
    kit.gap(6f)
    kit.groupedBars(
        l.sectionTrend,
        ms.map { l.monthShort(it.month).let { s -> if (ms.size > 6) s.substringBefore(' ') else s } },
        listOf(l.colIncome to pal.income, l.legendCommitted to pal.emi, l.colSpent to pal.spend),
        listOf(ms.map { it.incomeUsed }, ms.map { it.emiDue + it.subscriptions }, ms.map { it.spent }),
        money.short,
    )
    val cats = r.categoryMatrix.rows
    val catSum = cats.sumOf { it.total }
    val catMax = cats.maxOfOrNull { it.total } ?: 1L
    kit.bars(
        l.sectionCategories,
        cats.take(8).map { PdfBar(it.name, m(it.total), it.total.toFloat() / catMax, pct(if (catSum > 0) it.total * 10_000 / catSum else 0), pal.spend) },
        l.emptyTable,
    )
    kit.heading(l.netWorthTitle)
    kit.kpis(listOf(
        PdfKpi(l.netAssets, m(r.netWorth.assets), valueColor = pal.income),
        PdfKpi(l.netDebt, m(r.netWorth.debt), valueColor = pal.spend),
        PdfKpi(l.netWorth, trend(r.netWorth.net, money.format(r.netWorth.net)), valueColor = tone(r.netWorth.net)),
    ))

    ms.forEach { month(kit, it, l, pal, money) }

    // Loans, subscriptions, vault
    kit.newPage()
    kit.table(
        l.sheetLoans,
        listOf(PdfCol(l.colName, 14f), PdfCol(l.colLender, 12f), PdfCol(l.colPrincipal, 12f, true), PdfCol(l.colRate, 7f, true), PdfCol(l.colEmi, 10f, true),
            PdfCol(l.colPaidCount, 6f, true), PdfCol(l.colRemaining, 12f, true), PdfCol(l.colNextDue, 11f), PdfCol(l.colStatus, 9f)),
        r.loans.map {
            listOf(it.name, it.lender, m(it.principal), java.math.BigDecimal.valueOf(it.annualRateBps.toLong(), 2).stripTrailingZeros().toPlainString() + "%",
                m(it.emi), it.paidCount.toString(), m(it.remainingPrincipal), it.nextDue?.let(l.formatDate) ?: "",
                when (it.state) { LoanRowState.ACTIVE -> l.loanActive; LoanRowState.OVERDUE -> l.loanOverdue; LoanRowState.CLOSED -> l.loanClosed })
        },
        l.emptyTable,
    )
    kit.table(
        l.sheetSubscriptions,
        listOf(PdfCol(l.colName, 18f), PdfCol(l.colType, 12f), PdfCol(l.colEvery, 12f), PdfCol(l.colAmount, 12f, true), PdfCol(l.colMonthlyCost, 13f, true),
            PdfCol(l.colNextCharge, 12f), PdfCol(l.colStatus, 14f)),
        r.subscriptions.map {
            listOf(it.name, l.subKind(it.kind), l.everyMonths(it.everyMonths), m(it.amount), m(it.monthlyCost), it.nextCharge?.let(l.formatDate) ?: "",
                it.cancelled?.let { c -> l.colCancelled + " " + l.formatDate(c) } ?: l.loanActive)
        },
        l.emptyTable,
        total = r.subscriptions.takeIf { it.isNotEmpty() }?.let { s -> listOf(l.rowTotalActive, "", "", "", m(s.filter { it.active }.sumOf { it.monthlyCost }), "", "") },
    )
    kit.table(
        l.sheetVault,
        listOf(PdfCol(l.colName, 28f), PdfCol(l.colType, 20f), PdfCol(l.colValue, 18f, true), PdfCol(l.colGoal, 18f, true), PdfCol(l.colProgress, 12f, true)),
        r.vault.map { v -> listOf(v.name, l.vaultType(v.type), m(v.value), v.goal?.let(::m) ?: "", v.goal?.takeIf { it > 0 }?.let { pct(v.value * 10_000 / it) } ?: "") },
        l.emptyTable,
    )
    kit.finish()
    return kit.pageNo
}

private fun month(kit: PdfKit, mo: MonthReport, l: ExportLabels, pal: PdfPalette, money: PdfMoney) {
    fun m(v: Long) = money.format(v)
    fun trend(v: Long, text: String) = (if (v > 0) "$UP " else if (v < 0) "$DOWN " else "") + text
    fun tone(v: Long) = if (v > 0) pal.income else if (v < 0) pal.spend else null

    kit.newPage()
    kit.banner(
        l.monthLong(mo.month),
        l.kpiLeft + " " + trend(mo.left, money.format(mo.left, signed = true)),
        l.colIncomeBasis + ": " + if (mo.incomeIsExpected) l.basisExpected else l.basisReceived,
    )
    kit.kpis(listOf(
        PdfKpi(l.kpiIncomeUsed, m(mo.incomeUsed), l.kpiIncomeReceived + " " + m(mo.incomeReceived), pal.income),
        PdfKpi(l.kpiEmiDue, m(mo.emiDue), l.kpiEmiPaid + " " + m(mo.emiPaid), pal.emi),
        PdfKpi(l.kpiSubscriptions, m(mo.subscriptions)),
        PdfKpi(l.kpiSpent, m(mo.spent), valueColor = pal.spend),
        PdfKpi(l.kpiLeft, trend(mo.left, money.format(mo.left, signed = true)), valueColor = tone(mo.left)),
        PdfKpi(l.kpiSavingsRate, trend(mo.savingsRateBps, pct(mo.savingsRateBps)), valueColor = tone(mo.savingsRateBps)),
    ))
    kit.gap(4f)
    kit.table(
        l.sectionIncome,
        listOf(PdfCol(l.colDate, 14f), PdfCol(l.colSource, 24f), PdfCol(l.colNote, 40f), PdfCol(l.colAmount, 18f, true)),
        mo.incomes.map { listOf(l.formatDate(it.date), it.source ?: l.noSource, it.note, m(it.amount)) },
        l.emptyTable,
        total = mo.incomes.takeIf { it.isNotEmpty() }?.let { listOf(l.rowTotal, "", "", m(it.sumOf { i -> i.amount })) },
    )
    kit.table(
        l.sectionEmis,
        listOf(PdfCol(l.colLoan, 34f), PdfCol(l.colInstallment, 12f, true), PdfCol(l.colDueDate, 16f), PdfCol(l.colStatus, 16f), PdfCol(l.colAmount, 18f, true)),
        mo.emis.map { listOf(it.loan, "#${it.installmentNo}", l.formatDate(it.dueDate), l.emiState(it.state), m(it.amount)) },
        l.emptyTable,
        total = mo.emis.takeIf { it.isNotEmpty() }?.let { listOf(l.rowTotal, "", "", "", m(it.sumOf { e -> e.amount })) },
    )
    kit.table(
        l.sectionSubscriptions,
        listOf(PdfCol(l.colName, 34f), PdfCol(l.colType, 22f), PdfCol(l.colDate, 18f), PdfCol(l.colAmount, 18f, true)),
        mo.subscriptionCharges.map { listOf(it.name, l.subKind(it.kind), l.formatDate(it.date), m(it.amount)) },
        l.emptyTable,
        total = mo.subscriptionCharges.takeIf { it.isNotEmpty() }?.let { listOf(l.rowTotal, "", "", m(it.sumOf { c -> c.amount })) },
    )
    kit.table(
        l.sectionExpenses,
        listOf(PdfCol(l.colDate, 12f), PdfCol(l.colCategory, 18f), PdfCol(l.colMethod, 10f), PdfCol(l.colPaidFrom, 16f), PdfCol(l.colNote, 26f), PdfCol(l.colAmount, 16f, true)),
        mo.expenses.map { listOf(l.formatDate(it.date), it.category, l.payMethod(it.method), it.paidFrom ?: l.noSource, it.note, m(it.amount)) },
        l.emptyTable,
        total = mo.expenses.takeIf { it.isNotEmpty() }?.let { listOf(l.rowTotal, "", "", "", "", m(it.sumOf { e -> e.amount })) },
    )
    val top = mo.categories.maxOfOrNull { it.amount } ?: 1L
    kit.bars(
        l.sectionCategories,
        mo.categories.map { PdfBar(it.name, m(it.amount), it.amount.toFloat() / top, pct(it.shareBps), pal.spend) },
        l.emptyTable,
    )
}
