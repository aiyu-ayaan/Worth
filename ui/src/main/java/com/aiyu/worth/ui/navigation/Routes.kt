package com.aiyu.worth.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.theme.ToneKey
import kotlinx.serialization.Serializable

@Serializable data object IncomeRoute
@Serializable data object LoansRoute
@Serializable data object ExpensesRoute
@Serializable data object InsightsRoute
@Serializable data object SettingsRoute

/** Bottom navigation tabs (D19). No Home tab: the app opens on Expenses. Settings is a gear on every tab's top bar. Outlined at rest, rounded when selected. */
enum class Tab(val route: Any, @StringRes val label: Int, val icon: ImageVector, val selectedIcon: ImageVector) {
    Income(IncomeRoute, R.string.section_income, Icons.Outlined.Payments, Icons.Rounded.Payments),
    Loans(LoansRoute, R.string.tab_loans, Icons.Outlined.AccountBalance, Icons.Rounded.AccountBalance),
    Expenses(ExpensesRoute, R.string.section_expenses, Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Rounded.ReceiptLong),
    Insights(InsightsRoute, R.string.section_insights, Icons.Outlined.Insights, Icons.Rounded.Insights),
}

/** Screen content for each section until its milestone lands (placeholder title, icon, body). */
enum class Section(
    val route: Any,
    @StringRes val title: Int,
    @StringRes val body: Int,
    val icon: ImageVector,
    val tone: ToneKey,
) {
    Income(IncomeRoute, R.string.section_income, R.string.section_income_body, Icons.Rounded.Payments, ToneKey.GREEN),
    Loans(LoansRoute, R.string.section_loans, R.string.section_loans_body, Icons.Rounded.AccountBalance, ToneKey.INDIGO),
    Expenses(ExpensesRoute, R.string.section_expenses, R.string.section_expenses_body, Icons.AutoMirrored.Rounded.ReceiptLong, ToneKey.ROSE),
    Insights(InsightsRoute, R.string.section_insights, R.string.section_insights_body, Icons.Rounded.Insights, ToneKey.AMBER),
    Settings(SettingsRoute, R.string.section_settings, R.string.section_settings_body, Icons.Rounded.Settings, ToneKey.SLATE),
}
