package com.aiyu.worth.core.export

import com.aiyu.worth.core.db.LoanType
import com.aiyu.worth.core.db.PayMethod
import com.aiyu.worth.core.db.RateType
import com.aiyu.worth.core.db.SubKind
import com.aiyu.worth.core.db.VaultType
import com.aiyu.worth.core.money.EmiState
import com.aiyu.worth.core.money.MonthKey
import java.time.LocalDate

/**
 * Every user-visible string the xlsx and pdf writers print. :core has no string resources; :ui fills this from
 * `strings.xml` (and the locale), tests use an English instance. Writers never hardcode text.
 */
data class ExportLabels(
    // Document
    val reportTitle: String,
    /** "Jan 2026 - Mar 2026" style range text for the subtitle. */
    val period: (from: MonthKey, to: MonthKey) -> String,
    /** "Generated on 2 Dec 2026"; receives the date already formatted by [formatDate]. */
    val generatedOn: (formattedDate: String) -> String,
    val formatDate: (LocalDate) -> String,
    /** Long month name, e.g. "January 2026" (headings, summary rows). */
    val monthLong: (MonthKey) -> String,
    /** Short month name for a sheet tab, e.g. "Jan 2026". Writers fix illegal characters and duplicates. */
    val monthShort: (MonthKey) -> String,
    /** Print footer text (left side); page numbers are added by the writer. */
    val footer: String,

    // Sheet names
    val sheetSummary: String,
    val sheetCategories: String,
    val sheetLoans: String,
    val sheetSubscriptions: String,
    val sheetVault: String,

    // Shared columns and rows
    val colMonth: String,
    val colDate: String,
    val colName: String,
    val colSource: String,
    val colCategory: String,
    val colAmount: String,
    val colMethod: String,
    val colPaidFrom: String,
    val colNote: String,
    val colStatus: String,
    val colType: String,
    val colShare: String,
    val colBudget: String,
    val colTotal: String,
    val colRank: String,
    val rowTotal: String,
    val rowAverage: String,
    val rowMin: String,
    val rowMax: String,
    /** Shown in an empty table. */
    val emptyTable: String,
    /** Shown when an entry has no income source. */
    val noSource: String,

    // Summary sheet
    val colIncome: String,
    val colEmis: String,
    val colSubscriptions: String,
    val colSpent: String,
    val colLeft: String,
    val colSavingsRate: String,
    val colIncomeBasis: String,
    val basisReceived: String,
    val basisExpected: String,
    val bestMonth: String,
    val worstMonth: String,

    // Month sheet
    val sectionOverview: String,
    val sectionIncome: String,
    val sectionEmis: String,
    val sectionSubscriptions: String,
    val sectionExpenses: String,
    val sectionCategories: String,
    val kpiIncomeReceived: String,
    val kpiIncomeExpected: String,
    val kpiIncomeUsed: String,
    val kpiEmiDue: String,
    val kpiEmiPaid: String,
    val kpiSubscriptions: String,
    val kpiSpent: String,
    val kpiLeft: String,
    val kpiSavingsRate: String,
    val colLoan: String,
    val colInstallment: String,
    val colDueDate: String,

    // Loans sheet
    val colLender: String,
    val colPrincipal: String,
    val colRate: String,
    val colRateType: String,
    val colEmi: String,
    val colTenure: String,
    val colPaidCount: String,
    val colRemaining: String,
    val colNextDue: String,
    val loanActive: String,
    val loanOverdue: String,
    val loanClosed: String,

    // Subscriptions sheet
    val colEvery: String,
    val colMonthlyCost: String,
    val colStart: String,
    val colNextCharge: String,
    val colCancelled: String,
    /** "Every 3 months" / "Monthly". */
    val everyMonths: (Int) -> String,
    /** Label of the monthly-cost total, which counts active charges only. */
    val rowTotalActive: String,

    // Vault sheet
    val colValue: String,
    val colGoal: String,
    val colProgress: String,
    val netWorthTitle: String,
    val netAssets: String,
    val netDebt: String,
    val netWorth: String,

    // Enums
    val payMethod: (PayMethod) -> String,
    val loanType: (LoanType) -> String,
    val rateType: (RateType) -> String,
    val subKind: (SubKind) -> String,
    val vaultType: (VaultType) -> String,
    val emiState: (EmiState) -> String,

    // PDF only
    /** Added to a table or list title that continues on the next page. */
    val continued: String,
    /** Page footer, right side: "2 / 9". */
    val pageOf: (page: Int, total: Int) -> String,
    /** Title of the income / committed / spent chart. */
    val sectionTrend: String,
    /** Legend of the chart bar for EMIs plus subscriptions. */
    val legendCommitted: String,
)
