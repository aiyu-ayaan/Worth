package com.aiyu.worth.core.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface IncomeDao {
    @Query("SELECT * FROM income_source WHERE archived = 0 ORDER BY type, createdAt")
    fun observeSources(): Flow<List<IncomeSource>>

    @Query("SELECT * FROM income_source WHERE id = :id")
    fun observeSource(id: Long): Flow<IncomeSource?>

    @Query("SELECT * FROM income_entry ORDER BY receivedEpochDay DESC")
    fun observeEntries(): Flow<List<IncomeEntry>>

    @Upsert suspend fun upsertSource(source: IncomeSource): Long
    @Delete suspend fun deleteSource(source: IncomeSource)
    @Insert suspend fun insertEntry(entry: IncomeEntry): Long
    @Delete suspend fun deleteEntry(entry: IncomeEntry)
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loan ORDER BY closedEpochDay IS NOT NULL, createdAt")
    fun observeLoans(): Flow<List<Loan>>

    @Query("SELECT * FROM loan WHERE id = :id")
    fun observeLoan(id: Long): Flow<Loan?>

    @Query("SELECT * FROM emi_payment")
    fun observePayments(): Flow<List<EmiPayment>>

    @Upsert suspend fun upsert(loan: Loan): Long
    @Delete suspend fun delete(loan: Loan)

    @Query("UPDATE loan SET linkedIncomeId = :incomeId WHERE id = :loanId")
    suspend fun setLink(loanId: Long, incomeId: Long?)

    @Query("UPDATE loan SET linkedIncomeId = NULL WHERE linkedIncomeId = :incomeId AND id NOT IN (:keep)")
    suspend fun unlinkAllExcept(incomeId: Long, keep: List<Long>)

    /** Link exactly [loanIds] to [incomeId] (moving them from other incomes) and unlink the rest, atomically. */
    @Transaction
    suspend fun replaceLinks(incomeId: Long, loanIds: List<Long>) {
        unlinkAllExcept(incomeId, loanIds)
        loanIds.forEach { setLink(it, incomeId) }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertPayment(payment: EmiPayment)

    @Query("DELETE FROM emi_payment WHERE loanId = :loanId AND installmentNo = :number")
    suspend fun deletePayment(loanId: Long, number: Int)
}

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscription ORDER BY cancelledEpochDay IS NOT NULL, createdAt")
    fun observeAll(): Flow<List<Subscription>>

    @Upsert suspend fun upsert(subscription: Subscription): Long
    @Delete suspend fun delete(subscription: Subscription)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expense ORDER BY spentEpochDay DESC, createdAt DESC")
    fun observeAll(): Flow<List<Expense>>

    @Query("SELECT * FROM category ORDER BY sortOrder")
    fun observeCategories(): Flow<List<Category>>

    @Query("SELECT COUNT(*) FROM category")
    suspend fun categoryCount(): Int

    @Insert suspend fun insertCategories(categories: List<Category>)
    @Upsert suspend fun upsertCategory(category: Category): Long
    @Upsert suspend fun upsert(expense: Expense): Long
    @Delete suspend fun delete(expense: Expense)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun restore(expense: Expense)

    @Query("SELECT * FROM budget") fun observeBudgets(): Flow<List<Budget>>
    @Upsert suspend fun upsertBudget(budget: Budget)
    @Query("DELETE FROM budget WHERE categoryId = :categoryId") suspend fun deleteBudget(categoryId: Long)
    @Update suspend fun updateCategory(category: Category)
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_item ORDER BY type, createdAt")
    fun observeAll(): Flow<List<VaultItem>>

    @Query("SELECT * FROM vault_value ORDER BY itemId, epochDay")
    fun observeValues(): Flow<List<VaultValue>>

    @Query("SELECT * FROM vault_item WHERE id = :id") suspend fun get(id: Long): VaultItem?
    @Query("SELECT * FROM vault_value WHERE itemId = :id") suspend fun valuesOf(id: Long): List<VaultValue>

    @Upsert suspend fun upsert(item: VaultItem): Long
    @Delete suspend fun delete(item: VaultItem)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertValue(value: VaultValue)
    @Insert suspend fun insertValues(values: List<VaultValue>)

    /** Save and, when the hand-set value changed (or the item is new), log it for today; one transaction. */
    @Transaction
    suspend fun save(item: VaultItem, today: Long): Long {
        val before = if (item.id != 0L) get(item.id) else null
        val id = upsert(item).let { if (item.id != 0L) item.id else it }
        if (!item.grows && (before == null || before.amountMinor != item.amountMinor)) insertValue(VaultValue(itemId = id, epochDay = today, amountMinor = item.amountMinor))
        return id
    }

    /** Undo of a delete: the item, its value log and its links come back under a new id (CASCADE removed the log). */
    @Transaction
    suspend fun restore(item: VaultItem, values: List<VaultValue>, loanIds: List<Long>, subscriptionIds: List<Long>) {
        val id = upsert(item.copy(id = 0))
        insertValues(values.map { it.copy(id = 0, itemId = id) })
        linkLoans(id, loanIds)
        linkSubscriptions(id, subscriptionIds)
    }

    // Links to loans and subscriptions (D31)
    @Query("SELECT id FROM loan WHERE vaultItemId = :itemId") suspend fun loanIdsOf(itemId: Long): List<Long>
    @Query("SELECT id FROM subscription WHERE vaultItemId = :itemId") suspend fun subscriptionIdsOf(itemId: Long): List<Long>
    @Query("UPDATE loan SET inVault = :inVault, vaultItemId = :itemId WHERE id = :loanId") suspend fun setLoanLink(loanId: Long, inVault: Boolean, itemId: Long?)
    @Query("UPDATE loan SET inVault = 1, vaultItemId = :itemId WHERE id IN (:ids)") suspend fun linkLoans(itemId: Long, ids: List<Long>)
    @Query("UPDATE loan SET inVault = 0, vaultItemId = NULL WHERE vaultItemId = :itemId AND id NOT IN (:keep)") suspend fun unlinkLoans(itemId: Long, keep: List<Long>)
    @Query("UPDATE subscription SET vaultItemId = :itemId WHERE id IN (:ids)") suspend fun linkSubscriptions(itemId: Long, ids: List<Long>)
    @Query("UPDATE subscription SET vaultItemId = NULL WHERE vaultItemId = :itemId AND id NOT IN (:keep)") suspend fun unlinkSubscriptions(itemId: Long, keep: List<Long>)

    /** Link exactly these to the item (moving them from other items) and unlink the rest, atomically. */
    @Transaction
    suspend fun replaceLinks(itemId: Long, loanIds: List<Long>, subscriptionIds: List<Long>) {
        unlinkLoans(itemId, loanIds)
        linkLoans(itemId, loanIds)
        unlinkSubscriptions(itemId, subscriptionIds)
        linkSubscriptions(itemId, subscriptionIds)
    }
}

@Dao
interface IncomeOverrideDao {
    @Query("SELECT * FROM income_override") fun observeAll(): Flow<List<IncomeOverride>>
    @Upsert suspend fun upsert(o: IncomeOverride)
    @Query("DELETE FROM income_override WHERE sourceId = :sourceId AND month = :month") suspend fun delete(sourceId: Long, month: Int)
}
