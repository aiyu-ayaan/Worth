package com.aiyu.worth.core.export

import com.aiyu.worth.core.money.MonthKey
import java.time.format.TextStyle
import java.util.Locale

private fun long(m: MonthKey) = m.yearMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + m.year
private fun short(m: MonthKey) = m.yearMonth.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + m.year

/** English labels for tests; :ui builds the real ones from strings.xml. */
val englishLabels = ExportLabels(
    reportTitle = "Worth report",
    period = { a, b -> "${short(a)} - ${short(b)}" },
    generatedOn = { "Generated on $it" },
    formatDate = { it.toString() },
    monthLong = ::long,
    monthShort = ::short,
    footer = "Worth & friends",
    sheetSummary = "Summary", sheetCategories = "Categories", sheetLoans = "Loans", sheetSubscriptions = "Subscriptions", sheetVault = "Vault",
    colMonth = "Month", colDate = "Date", colName = "Name", colSource = "Source", colCategory = "Category", colAmount = "Amount",
    colMethod = "Method", colPaidFrom = "Paid from", colNote = "Note", colStatus = "Status", colType = "Type", colShare = "Share",
    colBudget = "Budget", colTotal = "Total", colRank = "#", rowTotal = "Total", rowAverage = "Average", rowMin = "Lowest", rowMax = "Highest",
    emptyTable = "Nothing here", noSource = "None",
    colIncome = "Income", colEmis = "EMIs", colSubscriptions = "Subscriptions", colSpent = "Spent", colLeft = "Left",
    colSavingsRate = "Savings rate", colIncomeBasis = "Income basis", basisReceived = "Received", basisExpected = "Expected",
    bestMonth = "Best month", worstMonth = "Worst month",
    sectionOverview = "Overview", sectionIncome = "Income received", sectionEmis = "EMIs", sectionSubscriptions = "Subscriptions",
    sectionExpenses = "Expenses", sectionCategories = "Category breakdown",
    kpiIncomeReceived = "Income received", kpiIncomeExpected = "Income expected", kpiIncomeUsed = "Income counted", kpiEmiDue = "EMIs due",
    kpiEmiPaid = "EMIs paid", kpiSubscriptions = "Subscriptions", kpiSpent = "Spent", kpiLeft = "Left", kpiSavingsRate = "Savings rate",
    colLoan = "Loan", colInstallment = "Installment", colDueDate = "Due date",
    colLender = "Lender", colPrincipal = "Principal", colRate = "Rate", colRateType = "Rate type", colEmi = "EMI", colTenure = "Tenure",
    colPaidCount = "Paid", colRemaining = "Remaining", colNextDue = "Next due", loanActive = "Active", loanOverdue = "Overdue", loanClosed = "Closed",
    colEvery = "Every", colMonthlyCost = "Monthly cost", colStart = "Start", colNextCharge = "Next charge", colCancelled = "Cancelled",
    everyMonths = { if (it == 1) "Monthly" else "Every $it months" }, rowTotalActive = "Active monthly cost",
    colValue = "Value", colGoal = "Goal", colProgress = "Progress", netWorthTitle = "Net worth", netAssets = "Assets", netDebt = "Debt", netWorth = "Net worth",
    payMethod = { it.name.lowercase() }, loanType = { it.name.lowercase() }, rateType = { it.name.lowercase() },
    subKind = { it.name.lowercase() }, vaultType = { it.name.lowercase() }, emiState = { it.name.lowercase() },
    continued = "continued", pageOf = { p, t -> "$p / $t" }, sectionTrend = "Income, committed and spent", legendCommitted = "EMIs and subscriptions",
)
