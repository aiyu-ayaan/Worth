package com.aiyu.worth.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.aiyu.worth.ui.R
import kotlinx.serialization.Serializable

@Serializable data object IncomeRoute
@Serializable data object LoansRoute
@Serializable data object VaultRoute
@Serializable data object ExpensesRoute
@Serializable data object InsightsRoute
@Serializable data object SettingsRoute
@Serializable data object AboutRoute
@Serializable data object UpdateRoute
@Serializable data object AcknowledgementsRoute
@Serializable data class IncomeDetailRoute(val id: Long)
@Serializable data class LoanDetailRoute(val id: Long)
@Serializable data class VaultItemRoute(val id: Long)
/** [loanId] 0 = new loan; [incomeId] pre-selects "Paid from" when opened from an income. */
@Serializable data class AddLoanRoute(val loanId: Long = 0, val incomeId: Long = 0)

/** Bottom navigation tabs (D19). No Home tab: the app opens on Expenses. Vault added by D23. Settings is a gear on every tab's top bar. Outlined at rest, rounded when selected. */
enum class Tab(val route: Any, @StringRes val label: Int, val icon: ImageVector, val selectedIcon: ImageVector) {
    Income(IncomeRoute, R.string.section_income, Icons.Outlined.Payments, Icons.Rounded.Payments),
    Loans(LoansRoute, R.string.tab_loans, Icons.Outlined.AccountBalance, Icons.Rounded.AccountBalance),
    Vault(VaultRoute, R.string.section_vault, Icons.Outlined.Savings, Icons.Rounded.Savings),
    Expenses(ExpensesRoute, R.string.section_expenses, Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Rounded.ReceiptLong),
    Insights(InsightsRoute, R.string.section_insights, Icons.Outlined.Insights, Icons.Rounded.Insights),
}
