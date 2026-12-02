package com.aiyu.worth.core.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class IncomeType { SALARY, FREELANCE, RENTAL, INTEREST, OTHER }
enum class Recurrence { MONTHLY, ONE_TIME }
/** How a loan's rate charges interest: on the balance still owed (REDUCING) or on the full amount for the whole term (FLAT). */
enum class RateType { REDUCING, FLAT }

/** What a recurring charge is: a subscription, rent paid on a house or a shop, or any other fixed cost (v6). */
enum class SubKind { SUBSCRIPTION, RENT_HOME, RENT_SHOP, OTHER }

enum class LoanType { HOME, VEHICLE, PERSONAL, EDUCATION, CONSUMER, GOLD, CREDIT_CARD, OTHER }
enum class PayMethod { UPI, CARD, CASH, BANK, OTHER }
/** Persisted by name: never rename an entry. */
/** How often interest is added (FD / RD). Persisted by name. */
enum class Compounding(val perYear: Int) { MONTHLY(12), QUARTERLY(4), HALF_YEARLY(2), YEARLY(1) }
enum class VaultType { SAVINGS, DEPOSIT, INVESTMENT, RETIREMENT, GOLD, CASH, PROPERTY, OTHER }

/** Expected income. ONE_TIME sources use [startEpochDay] as their date. */
@Entity(tableName = "income_source")
data class IncomeSource(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: IncomeType,
    val amountMinor: Long,
    val recurrence: Recurrence,
    val payDay: Int,
    val startEpochDay: Long,
    val endEpochDay: Long? = null,
    val toneKey: String,
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** Regular extra pay (bonus, quarterly variable pay): [extraMinor] every [extraEveryMonths] months from [extraStartMonth] (yyyymm). 0 = none. */
    @ColumnInfo(defaultValue = "0") val extraMinor: Long = 0,
    @ColumnInfo(defaultValue = "0") val extraEveryMonths: Int = 0,
    val extraStartMonth: Int? = null,
)

/** The expected amount for one month, edited by hand ("this month I get ₹41,000"). Wins over amount + extra. */
@Entity(
    tableName = "income_override",
    primaryKeys = ["sourceId", "month"],
    foreignKeys = [ForeignKey(IncomeSource::class, ["id"], ["sourceId"], onDelete = ForeignKey.CASCADE)],
)
data class IncomeOverride(
    val sourceId: Long,
    val month: Int,
    val amountMinor: Long,
)

/** Money actually credited to the account. */
@Entity(
    tableName = "income_entry",
    foreignKeys = [ForeignKey(IncomeSource::class, ["id"], ["sourceId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("sourceId"), Index("month")],
)
data class IncomeEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: Long?,
    val amountMinor: Long,
    val receivedEpochDay: Long,
    val month: Int,
    val note: String = "",
)

/**
 * A loan is an EMI plan. [linkedIncomeId] = the income that pays it (D8).
 * [paidBefore] installments were paid before tracking started; with [autoDebit] an installment counts as paid on its due date.
 */
@Entity(
    tableName = "loan",
    foreignKeys = [
        ForeignKey(IncomeSource::class, ["id"], ["linkedIncomeId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(VaultItem::class, ["id"], ["vaultItemId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("linkedIncomeId"), Index("vaultItemId")],
)
data class Loan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val lender: String = "",
    val type: LoanType,
    val principalMinor: Long,
    val annualRateBps: Int,
    val tenureMonths: Int,
    val firstEmiEpochDay: Long,
    val emiDay: Int,
    val emiMinor: Long,
    val emiOverridden: Boolean = false,
    val linkedIncomeId: Long? = null,
    val paidBefore: Int = 0,
    val autoDebit: Boolean = true,
    val closedEpochDay: Long? = null,
    val toneKey: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** Subtracted from Vault net worth: true / false when the user chose, null = follow the setting (D31). */
    val inVault: Boolean? = null,
    /** The holding this loan is tied to (a house for a home loan); set only while [inVault] is true. */
    val vaultItemId: Long? = null,
    /** v5: how [annualRateBps] charges interest. Loans from before v5 are reducing. */
    @ColumnInfo(defaultValue = "REDUCING") val rateType: RateType = RateType.REDUCING,
)

/**
 * A recurring charge (D32): [amountMinor] on [startEpochDay] and every [everyMonths] months after, up to and
 * including [cancelledEpochDay]. [linkedIncomeId] pays it; [vaultItemId] only lists it on that holding.
 */
@Entity(
    tableName = "subscription",
    foreignKeys = [
        ForeignKey(IncomeSource::class, ["id"], ["linkedIncomeId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(VaultItem::class, ["id"], ["vaultItemId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("linkedIncomeId"), Index("vaultItemId")],
)
data class Subscription(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountMinor: Long,
    val everyMonths: Int,
    val startEpochDay: Long,
    val linkedIncomeId: Long? = null,
    val vaultItemId: Long? = null,
    val cancelledEpochDay: Long? = null,
    val toneKey: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** v6: rows from before it are subscriptions. */
    @ColumnInfo(defaultValue = "SUBSCRIPTION") val kind: SubKind = SubKind.SUBSCRIPTION,
)

@Entity(
    tableName = "emi_payment",
    foreignKeys = [ForeignKey(Loan::class, ["id"], ["loanId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["loanId", "installmentNo"], unique = true)],
)
data class EmiPayment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val loanId: Long,
    val installmentNo: Int,
    val paidEpochDay: Long,
    val amountMinor: Long,
)

@Entity(tableName = "category")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String,
    val toneKey: String,
    val sortOrder: Int,
    val archived: Boolean = false,
    val isDefault: Boolean = false,
)

/** [incomeId] = "paid from" (D21). */
@Entity(
    tableName = "expense",
    foreignKeys = [
        ForeignKey(Category::class, ["id"], ["categoryId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(IncomeSource::class, ["id"], ["incomeId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("month", "spentEpochDay"), Index("categoryId"), Index("incomeId")],
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountMinor: Long,
    val categoryId: Long,
    val spentEpochDay: Long,
    val month: Int,
    val method: PayMethod,
    val incomeId: Long?,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "budget",
    foreignKeys = [ForeignKey(Category::class, ["id"], ["categoryId"], onDelete = ForeignKey.CASCADE)],
)
data class Budget(
    @PrimaryKey val categoryId: Long,
    val monthlyLimitMinor: Long,
)

/**
 * Something the user owns (D23). Without [rateBps] the value is [amountMinor], edited by hand and logged in
 * `vault_value`. With [rateBps] it grows (D25): [amountMinor] is the lump sum on [startEpochDay], plus
 * [monthlyDepositMinor] on each monthly anniversary (RD / SIP), compounded [compounding] until [maturityEpochDay].
 */
@Entity(tableName = "vault_item")
data class VaultItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: VaultType,
    val amountMinor: Long,
    val note: String = "",
    val toneKey: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val goalMinor: Long? = null,
    val rateBps: Int? = null,
    val compounding: Compounding? = null,
    val startEpochDay: Long? = null,
    val maturityEpochDay: Long? = null,
    @ColumnInfo(defaultValue = "0") val monthlyDepositMinor: Long = 0,
) {
    val grows: Boolean get() = rateBps != null && startEpochDay != null
}

/** Value log of a hand-valued vault item; one row per day (a second update the same day replaces it). */
@Entity(
    tableName = "vault_value",
    foreignKeys = [ForeignKey(VaultItem::class, ["id"], ["itemId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["itemId", "epochDay"], unique = true)],
)
data class VaultValue(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val epochDay: Long,
    val amountMinor: Long,
)
