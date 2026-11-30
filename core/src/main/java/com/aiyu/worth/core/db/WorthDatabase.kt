package com.aiyu.worth.core.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [IncomeSource::class, IncomeEntry::class, Loan::class, EmiPayment::class, Category::class, Expense::class, Budget::class],
    version = 1,
    exportSchema = true,
)
abstract class WorthDatabase : RoomDatabase() {
    abstract fun incomeDao(): IncomeDao
    abstract fun loanDao(): LoanDao
    abstract fun expenseDao(): ExpenseDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): WorthDatabase =
        Room.databaseBuilder(context, WorthDatabase::class.java, "worth.db").build()

    @Provides fun incomeDao(db: WorthDatabase) = db.incomeDao()
    @Provides fun loanDao(db: WorthDatabase) = db.loanDao()
    @Provides fun expenseDao(db: WorthDatabase) = db.expenseDao()
}
