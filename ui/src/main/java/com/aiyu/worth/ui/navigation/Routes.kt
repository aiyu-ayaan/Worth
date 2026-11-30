package com.aiyu.worth.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.theme.ToneKey
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object IncomeRoute
@Serializable data object LoansRoute
@Serializable data object ExpensesRoute
@Serializable data object InsightsRoute
@Serializable data object SettingsRoute

/** Top-level sections opened from the drawer and from Home cards (D9). */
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
