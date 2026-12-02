package com.aiyu.worth.ui.export

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.aiyu.worth.core.db.LoanType
import com.aiyu.worth.core.db.PayMethod
import com.aiyu.worth.core.db.RateType
import com.aiyu.worth.core.db.SubKind
import com.aiyu.worth.core.db.VaultType
import com.aiyu.worth.core.export.ExportLabels
import com.aiyu.worth.core.money.EmiState
import com.aiyu.worth.core.money.MonthKey
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.util.label
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun rememberExportLabels(): ExportLabels {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    return remember(context, config) { exportLabels(context) }
}

/** Every export string from `strings.xml`, in the current locale. */
fun exportLabels(context: Context): ExportLabels {
    val locale = Locale.getDefault()
    fun s(id: Int) = context.getString(id)
    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    fun short(m: MonthKey) = m.yearMonth.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale) + " " + m.year
    fun long(m: MonthKey) = m.yearMonth.month.getDisplayName(TextStyle.FULL_STANDALONE, locale) + " " + m.year
    return ExportLabels(
        period = { a, b -> context.getString(R.string.export_period, long(a), long(b)) },
        generatedOn = { context.getString(R.string.export_generated_on, it) },
        formatDate = { it.format(date) },
        monthLong = ::long,
        monthShort = ::short,
        reportTitle = s(R.string.export_report_title),
        footer = s(R.string.export_footer),
        sheetSummary = s(R.string.export_sheet_summary),
        sheetCategories = s(R.string.export_sheet_categories),
        sheetLoans = s(R.string.export_sheet_loans),
        sheetSubscriptions = s(R.string.export_sheet_subscriptions),
        sheetVault = s(R.string.export_sheet_vault),
        colMonth = s(R.string.export_col_month),
        colDate = s(R.string.export_col_date),
        colName = s(R.string.export_col_name),
        colSource = s(R.string.export_col_source),
        colCategory = s(R.string.export_col_category),
        colAmount = s(R.string.export_col_amount),
        colMethod = s(R.string.export_col_method),
        colPaidFrom = s(R.string.export_col_paid_from),
        colNote = s(R.string.export_col_note),
        colStatus = s(R.string.export_col_status),
        colType = s(R.string.export_col_type),
        colShare = s(R.string.export_col_share),
        colBudget = s(R.string.export_col_budget),
        colTotal = s(R.string.export_col_total),
        colRank = s(R.string.export_col_rank),
        rowTotal = s(R.string.export_row_total),
        rowAverage = s(R.string.export_row_average),
        rowMin = s(R.string.export_row_min),
        rowMax = s(R.string.export_row_max),
        emptyTable = s(R.string.export_empty_table),
        noSource = s(R.string.export_no_source),
        colIncome = s(R.string.export_col_income),
        colEmis = s(R.string.export_col_emis),
        colSubscriptions = s(R.string.export_col_subscriptions),
        colSpent = s(R.string.export_col_spent),
        colLeft = s(R.string.export_col_left),
        colSavingsRate = s(R.string.export_col_savings_rate),
        colIncomeBasis = s(R.string.export_col_income_basis),
        basisReceived = s(R.string.export_basis_received),
        basisExpected = s(R.string.export_basis_expected),
        bestMonth = s(R.string.export_best_month),
        worstMonth = s(R.string.export_worst_month),
        sectionOverview = s(R.string.export_section_overview),
        sectionIncome = s(R.string.export_section_income),
        sectionEmis = s(R.string.export_section_emis),
        sectionSubscriptions = s(R.string.export_section_subscriptions),
        sectionExpenses = s(R.string.export_section_expenses),
        sectionCategories = s(R.string.export_section_categories),
        kpiIncomeReceived = s(R.string.export_kpi_income_received),
        kpiIncomeExpected = s(R.string.export_kpi_income_expected),
        kpiIncomeUsed = s(R.string.export_kpi_income_used),
        kpiEmiDue = s(R.string.export_kpi_emi_due),
        kpiEmiPaid = s(R.string.export_kpi_emi_paid),
        kpiSubscriptions = s(R.string.export_kpi_subscriptions),
        kpiSpent = s(R.string.export_kpi_spent),
        kpiLeft = s(R.string.export_kpi_left),
        kpiSavingsRate = s(R.string.export_kpi_savings_rate),
        colLoan = s(R.string.export_col_loan),
        colInstallment = s(R.string.export_col_installment),
        colDueDate = s(R.string.export_col_due_date),
        colLender = s(R.string.export_col_lender),
        colPrincipal = s(R.string.export_col_principal),
        colRate = s(R.string.export_col_rate),
        colRateType = s(R.string.export_col_rate_type),
        colEmi = s(R.string.export_col_emi),
        colTenure = s(R.string.export_col_tenure),
        colPaidCount = s(R.string.export_col_paid_count),
        colRemaining = s(R.string.export_col_remaining),
        colNextDue = s(R.string.export_col_next_due),
        loanActive = s(R.string.export_loan_active),
        loanOverdue = s(R.string.export_loan_overdue),
        loanClosed = s(R.string.export_loan_closed),
        colEvery = s(R.string.export_col_every),
        colMonthlyCost = s(R.string.export_col_monthly_cost),
        colStart = s(R.string.export_col_start),
        colNextCharge = s(R.string.export_col_next_charge),
        colCancelled = s(R.string.export_col_cancelled),
        rowTotalActive = s(R.string.export_row_total_active),
        colValue = s(R.string.export_col_value),
        colGoal = s(R.string.export_col_goal),
        colProgress = s(R.string.export_col_progress),
        netWorthTitle = s(R.string.export_net_worth_title),
        netAssets = s(R.string.export_net_assets),
        netDebt = s(R.string.export_net_debt),
        netWorth = s(R.string.export_net_worth),
        everyMonths = { context.resources.getQuantityString(R.plurals.export_every_months, it, it) },
        payMethod = { s(it.label) },
        loanType = { s(it.label) },
        rateType = { s(if (it == RateType.REDUCING) R.string.loan_rate_reducing else R.string.loan_rate_flat) },
        subKind = {
            s(when (it) {
                SubKind.SUBSCRIPTION -> R.string.export_kind_subscription
                SubKind.RENT_HOME -> R.string.sub_kind_rent_home
                SubKind.RENT_SHOP -> R.string.sub_kind_rent_shop
                SubKind.OTHER -> R.string.export_kind_other
            })
        },
        vaultType = { s(it.label) },
        emiState = {
            s(when (it) {
                EmiState.PAID -> R.string.emi_state_paid
                EmiState.DUE -> R.string.emi_state_due
                EmiState.OVERDUE -> R.string.emi_state_overdue
                EmiState.UPCOMING -> R.string.emi_state_upcoming
            })
        },
        continued = s(R.string.export_continued),
        pageOf = { p, t -> context.getString(R.string.export_page_of, p, t) },
        sectionTrend = s(R.string.export_section_trend),
        legendCommitted = s(R.string.export_legend_committed),
    )
}
