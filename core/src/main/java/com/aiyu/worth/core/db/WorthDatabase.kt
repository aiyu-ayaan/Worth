package com.aiyu.worth.core.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [IncomeSource::class, IncomeEntry::class, Loan::class, EmiPayment::class, Category::class, Expense::class, Budget::class, VaultItem::class, VaultValue::class, IncomeOverride::class, Subscription::class],
    version = 6,
    // Additive changes only; never fallbackToDestructiveMigration (records are the user's money history).
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3, spec = Migration2To3::class), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6)],
    exportSchema = true,
)
abstract class WorthDatabase : RoomDatabase() {
    abstract fun incomeDao(): IncomeDao
    abstract fun loanDao(): LoanDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun vaultDao(): VaultDao
    abstract fun incomeOverrideDao(): IncomeOverrideDao
    abstract fun subscriptionDao(): SubscriptionDao
}

/** v3 adds vault value history: start every existing holding's log with its current value, so no chart starts empty. */
class Migration2To3 : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL("INSERT OR IGNORE INTO vault_value (itemId, epochDay, amountMinor) SELECT id, updatedAt / 86400000, amountMinor FROM vault_item")
    }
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
    @Provides fun vaultDao(db: WorthDatabase) = db.vaultDao()
    @Provides fun incomeOverrideDao(db: WorthDatabase) = db.incomeOverrideDao()
    @Provides fun subscriptionDao(db: WorthDatabase) = db.subscriptionDao()
}
