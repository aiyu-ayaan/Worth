package com.aiyu.worth.core.data

import com.aiyu.worth.core.db.Budget
import com.aiyu.worth.core.db.Category
import com.aiyu.worth.core.db.EmiPayment
import com.aiyu.worth.core.db.Expense
import com.aiyu.worth.core.db.ExpenseDao
import com.aiyu.worth.core.db.IncomeDao
import com.aiyu.worth.core.db.IncomeEntry
import com.aiyu.worth.core.db.IncomeSource
import com.aiyu.worth.core.db.Loan
import com.aiyu.worth.core.db.LoanDao
import com.aiyu.worth.core.db.Subscription
import com.aiyu.worth.core.db.SubscriptionDao
import com.aiyu.worth.core.db.IncomeOverride
import com.aiyu.worth.core.db.IncomeOverrideDao
import com.aiyu.worth.core.db.VaultDao
import com.aiyu.worth.core.db.VaultValue
import com.aiyu.worth.core.db.VaultItem
import com.aiyu.worth.core.money.MonthKey
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Everything the app stores, as one snapshot; summaries are computed from it with the pure functions in `money/`. */
data class Ledger(
    val sources: List<IncomeSource> = emptyList(),
    val entries: List<IncomeEntry> = emptyList(),
    val loans: List<Loan> = emptyList(),
    val payments: List<EmiPayment> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val categories: List<Category> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val vault: List<VaultItem> = emptyList(),
    val vaultValues: List<VaultValue> = emptyList(),
    val incomeOverrides: List<IncomeOverride> = emptyList(),
    val subscriptions: List<Subscription> = emptyList(),
)

/** What a vault delete removed, so an undo can bring it all back. */
data class DeletedVaultItem(val item: VaultItem, val values: List<VaultValue>, val loanIds: List<Long>, val subscriptionIds: List<Long>)

/**
 * Single repository over the three DAOs. shortcut: the whole ledger is loaded into memory and recomputed on change,
 * fine for one person's records (thousands of rows); move month/cycle sums into SQL if it ever gets slow.
 */
@Singleton
class WorthRepository @Inject constructor(
    private val income: IncomeDao,
    private val loans: LoanDao,
    private val expenses: ExpenseDao,
    private val vaultDao: VaultDao,
    private val overrides: IncomeOverrideDao,
    private val subscriptions: SubscriptionDao,
) {
    val ledger: Flow<Ledger> = combine(
        combine(income.observeSources(), income.observeEntries(), loans.observeLoans(), loans.observePayments(), subscriptions.observeAll()) { s, e, l, p, sub ->
            Ledger(sources = s, entries = e, loans = l, payments = p, subscriptions = sub)
        },
        expenses.observeAll(),
        expenses.observeCategories(),
        expenses.observeBudgets(),
        combine(vaultDao.observeAll(), vaultDao.observeValues(), overrides.observeAll()) { v, vv, o -> Triple(v, vv, o) },
    ) { base, ex, cats, budgets, (vault, values, ov) ->
        base.copy(expenses = ex, categories = cats, budgets = budgets, vault = vault, vaultValues = values, incomeOverrides = ov)
    }

    suspend fun seedCategoriesIfEmpty(defaults: List<Category>) {
        if (expenses.categoryCount() == 0) expenses.insertCategories(defaults)
    }

    // Income
    suspend fun saveIncome(source: IncomeSource): Long = income.upsertSource(source).let { if (source.id != 0L) source.id else it }
    suspend fun deleteIncome(source: IncomeSource) = income.deleteSource(source)
    suspend fun markReceived(sourceId: Long?, amount: Long, day: LocalDate, note: String = "") =
        income.insertEntry(IncomeEntry(sourceId = sourceId, amountMinor = amount, receivedEpochDay = day.toEpochDay(), month = MonthKey.of(day).value, note = note))
    suspend fun deleteEntry(entry: IncomeEntry) = income.deleteEntry(entry)

    // Loans and links
    suspend fun saveLoan(loan: Loan): Long = loans.upsert(loan).let { if (loan.id != 0L) loan.id else it }
    suspend fun deleteLoan(loan: Loan) = loans.delete(loan)
    suspend fun setPaidFrom(loanId: Long, incomeId: Long?) = loans.setLink(loanId, incomeId)
    suspend fun replaceLinks(incomeId: Long, loanIds: List<Long>) = loans.replaceLinks(incomeId, loanIds)
    suspend fun markPaid(loan: Loan, number: Int, amount: Long, day: LocalDate) =
        loans.insertPayment(EmiPayment(loanId = loan.id, installmentNo = number, paidEpochDay = day.toEpochDay(), amountMinor = amount))
    suspend fun markUnpaid(loan: Loan, number: Int) = loans.deletePayment(loan.id, number)

    // Subscriptions
    suspend fun saveSubscription(subscription: Subscription) { subscriptions.upsert(subscription) }
    suspend fun deleteSubscription(subscription: Subscription) = subscriptions.delete(subscription)
    /** Undo of a delete, under a new id for the same reason as [restoreExpense]. */
    suspend fun restoreSubscription(subscription: Subscription) = saveSubscription(subscription.copy(id = 0))

    // Expenses
    suspend fun saveExpense(expense: Expense): Long = expenses.upsert(expense)
    suspend fun deleteExpense(expense: Expense) = expenses.delete(expense)
    /** Undo of a delete. Re-inserted under a new id: list rows keep saved swipe state per key, the old key would come back dismissed. */
    suspend fun restoreExpense(expense: Expense) = expenses.restore(expense.copy(id = 0))
    suspend fun saveCategory(category: Category) = expenses.upsertCategory(category)
    suspend fun setBudget(categoryId: Long, limit: Long?) =
        if (limit == null || limit <= 0) expenses.deleteBudget(categoryId) else expenses.upsertBudget(Budget(categoryId, limit))

    // Vault
    suspend fun saveVaultItem(item: VaultItem, today: LocalDate = LocalDate.now()) = vaultDao.save(item.copy(updatedAt = System.currentTimeMillis()), today.toEpochDay())
    /** Deletes and returns what went with it so an undo can bring it back. */
    suspend fun deleteVaultItem(item: VaultItem): DeletedVaultItem {
        val deleted = DeletedVaultItem(item, vaultDao.valuesOf(item.id), vaultDao.loanIdsOf(item.id), vaultDao.subscriptionIdsOf(item.id))
        vaultDao.delete(item)
        return deleted
    }
    /** Undo of a delete, under a new id for the same reason as [restoreExpense]. */
    suspend fun restoreVaultItem(deleted: DeletedVaultItem) = vaultDao.restore(deleted.item, deleted.values, deleted.loanIds, deleted.subscriptionIds)

    // Vault links (D31)
    /** Count the loan against net worth (on its holding, if any) or leave it out, which also unties it. */
    suspend fun setLoanInVault(loanId: Long, inVault: Boolean, itemId: Long? = null) = vaultDao.setLoanLink(loanId, inVault, itemId.takeIf { inVault })
    suspend fun replaceVaultLinks(itemId: Long, loanIds: List<Long>, subscriptionIds: List<Long>) = vaultDao.replaceLinks(itemId, loanIds, subscriptionIds)

    // Variable income
    suspend fun setIncomeOverride(sourceId: Long, month: Int, amount: Long?) =
        if (amount == null) overrides.delete(sourceId, month) else overrides.upsert(IncomeOverride(sourceId, month, amount))
}
