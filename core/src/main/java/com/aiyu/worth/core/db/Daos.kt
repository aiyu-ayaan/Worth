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

    @Upsert suspend fun upsert(item: VaultItem): Long
    @Delete suspend fun delete(item: VaultItem)
}
