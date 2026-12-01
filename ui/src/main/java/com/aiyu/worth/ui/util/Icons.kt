package com.aiyu.worth.ui.util

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Money
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.House
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.aiyu.worth.core.db.Category
import com.aiyu.worth.core.db.IncomeType
import com.aiyu.worth.core.db.LoanType
import com.aiyu.worth.core.db.PayMethod
import com.aiyu.worth.core.db.VaultType
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.theme.ToneKey

/** Seeded categories (01-PRODUCT.md §3). The key is persisted as `iconKey`: never rename one. */
enum class DefaultCategories(@StringRes val label: Int, val icon: ImageVector, val tone: ToneKey) {
    FOOD(R.string.cat_food, Icons.Rounded.Restaurant, ToneKey.ORANGE),
    GROCERIES(R.string.cat_groceries, Icons.Rounded.LocalGroceryStore, ToneKey.GREEN),
    TRANSPORT(R.string.cat_transport, Icons.Rounded.DirectionsBus, ToneKey.BLUE),
    FUEL(R.string.cat_fuel, Icons.Rounded.LocalGasStation, ToneKey.AMBER),
    RENT(R.string.cat_rent, Icons.Rounded.House, ToneKey.BROWN),
    BILLS(R.string.cat_bills, Icons.Rounded.Bolt, ToneKey.CYAN),
    SHOPPING(R.string.cat_shopping, Icons.Rounded.ShoppingBag, ToneKey.PINK),
    HEALTH(R.string.cat_health, Icons.Rounded.LocalHospital, ToneKey.ROSE),
    EDUCATION(R.string.cat_education, Icons.Rounded.School, ToneKey.INDIGO),
    ENTERTAINMENT(R.string.cat_entertainment, Icons.Rounded.Movie, ToneKey.PURPLE),
    TRAVEL(R.string.cat_travel, Icons.Rounded.Flight, ToneKey.TEAL),
    GIFTS(R.string.cat_gifts, Icons.Rounded.CardGiftcard, ToneKey.ROSE),
    PERSONAL(R.string.cat_personal, Icons.Rounded.Spa, ToneKey.LIME),
    OTHER(R.string.cat_other, Icons.Rounded.Category, ToneKey.SLATE);

    companion object {
        fun seed(context: Context): List<Category> = entries.mapIndexed { i, c ->
            Category(name = context.getString(c.label), iconKey = c.name, toneKey = c.tone.name, sortOrder = i, isDefault = true)
        }
    }
}

val Category.icon: ImageVector get() = runCatching { DefaultCategories.valueOf(iconKey).icon }.getOrDefault(Icons.Rounded.Category)
val Category.tone: ToneKey get() = runCatching { ToneKey.valueOf(toneKey) }.getOrDefault(ToneKey.SLATE)
fun toneOf(key: String): ToneKey = runCatching { ToneKey.valueOf(key) }.getOrDefault(ToneKey.SLATE)

val IncomeType.icon: ImageVector get() = when (this) {
    IncomeType.SALARY -> Icons.Rounded.Work
    IncomeType.FREELANCE -> Icons.Rounded.Computer
    IncomeType.RENTAL -> Icons.Rounded.House
    IncomeType.INTEREST -> Icons.Rounded.Savings
    IncomeType.OTHER -> Icons.Rounded.Payments
}

val IncomeType.label: Int get() = when (this) {
    IncomeType.SALARY -> R.string.income_type_salary
    IncomeType.FREELANCE -> R.string.income_type_freelance
    IncomeType.RENTAL -> R.string.income_type_rental
    IncomeType.INTEREST -> R.string.income_type_interest
    IncomeType.OTHER -> R.string.income_type_other
}

val LoanType.icon: ImageVector get() = when (this) {
    LoanType.HOME -> Icons.Rounded.House
    LoanType.VEHICLE -> Icons.Rounded.DirectionsCar
    LoanType.PERSONAL -> Icons.Rounded.Person
    LoanType.EDUCATION -> Icons.Rounded.School
    LoanType.CONSUMER -> Icons.Rounded.Smartphone
    LoanType.GOLD -> Icons.Rounded.Diamond
    LoanType.CREDIT_CARD -> Icons.Rounded.CreditCard
    LoanType.OTHER -> Icons.Rounded.AccountBalance
}

val LoanType.label: Int get() = when (this) {
    LoanType.HOME -> R.string.loan_type_home
    LoanType.VEHICLE -> R.string.loan_type_vehicle
    LoanType.PERSONAL -> R.string.loan_type_personal
    LoanType.EDUCATION -> R.string.loan_type_education
    LoanType.CONSUMER -> R.string.loan_type_consumer
    LoanType.GOLD -> R.string.loan_type_gold
    LoanType.CREDIT_CARD -> R.string.loan_type_credit_card
    LoanType.OTHER -> R.string.loan_type_other
}

val PayMethod.label: Int get() = when (this) {
    PayMethod.UPI -> R.string.method_upi
    PayMethod.CARD -> R.string.method_card
    PayMethod.CASH -> R.string.method_cash
    PayMethod.BANK -> R.string.method_bank
    PayMethod.OTHER -> R.string.method_other
}

val ReceiptIcon: ImageVector get() = Icons.AutoMirrored.Rounded.ReceiptLong

val VaultType.icon: ImageVector get() = when (this) {
    VaultType.SAVINGS -> Icons.Rounded.AccountBalanceWallet
    VaultType.DEPOSIT -> Icons.Rounded.Lock
    VaultType.INVESTMENT -> Icons.Rounded.ShowChart
    VaultType.RETIREMENT -> Icons.Rounded.BeachAccess
    VaultType.GOLD -> Icons.Rounded.Diamond
    VaultType.CASH -> Icons.Rounded.Money
    VaultType.PROPERTY -> Icons.Rounded.Apartment
    VaultType.OTHER -> Icons.Rounded.Inventory2
}

val VaultType.label: Int get() = when (this) {
    VaultType.SAVINGS -> R.string.vault_type_savings
    VaultType.DEPOSIT -> R.string.vault_type_deposit
    VaultType.INVESTMENT -> R.string.vault_type_investment
    VaultType.RETIREMENT -> R.string.vault_type_retirement
    VaultType.GOLD -> R.string.vault_type_gold
    VaultType.CASH -> R.string.vault_type_cash
    VaultType.PROPERTY -> R.string.vault_type_property
    VaultType.OTHER -> R.string.vault_type_other
}

/** Default tone per kind; stored on the item as `toneKey` so the list and the split bar agree. */
val VaultType.tone: ToneKey get() = when (this) {
    VaultType.SAVINGS -> ToneKey.GREEN
    VaultType.DEPOSIT -> ToneKey.TEAL
    VaultType.INVESTMENT -> ToneKey.BLUE
    VaultType.RETIREMENT -> ToneKey.PURPLE
    VaultType.GOLD -> ToneKey.AMBER
    VaultType.CASH -> ToneKey.LIME
    VaultType.PROPERTY -> ToneKey.BROWN
    VaultType.OTHER -> ToneKey.SLATE
}
