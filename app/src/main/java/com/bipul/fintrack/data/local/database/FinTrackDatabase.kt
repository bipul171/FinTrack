
package com.bipul.fintrack.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.dao.UserDao
import com.bipul.fintrack.data.local.entity.BudgetEntity
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.local.entity.UserEntity

/**
 * Migration from database version 4 to 5.
 * Adds userId to budgets and assigns existing budgets to User 1.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE budgets ADD COLUMN userId INTEGER"
        )

        db.execSQL(
            "UPDATE budgets SET userId = 1 WHERE userId IS NULL"
        )
    }
}

/**
 * Migration from database version 5 to 6.
 *
 * Makes transactions.userId and budgets.userId NOT NULL.
 * Preserves all existing records and primary keys.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {

    override fun migrate(db: SupportSQLiteDatabase) {

        // Rebuild transactions table
        db.execSQL("""
            CREATE TABLE transactions_new (
                transactionId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                amount REAL NOT NULL,
                transactionType TEXT NOT NULL,
                date INTEGER NOT NULL,
                note TEXT NOT NULL,
                categoryId INTEGER,
                userId INTEGER NOT NULL
            )
        """.trimIndent())

        db.execSQL("""
            INSERT INTO transactions_new (
                transactionId,
                amount,
                transactionType,
                date,
                note,
                categoryId,
                userId
            )
            SELECT
                transactionId,
                amount,
                transactionType,
                date,
                note,
                categoryId,
                userId
            FROM transactions
        """.trimIndent())

        db.execSQL("DROP TABLE transactions")

        db.execSQL(
            "ALTER TABLE transactions_new RENAME TO transactions"
        )

        // Rebuild budgets table
        db.execSQL("""
            CREATE TABLE budgets_new (
                budgetId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                categoryId INTEGER NOT NULL,
                amount REAL NOT NULL,
                month TEXT NOT NULL,
                userId INTEGER NOT NULL
            )
        """.trimIndent())

        db.execSQL("""
            INSERT INTO budgets_new (
                budgetId,
                categoryId,
                amount,
                month,
                userId
            )
            SELECT
                budgetId,
                categoryId,
                amount,
                month,
                userId
            FROM budgets
        """.trimIndent())

        db.execSQL("DROP TABLE budgets")

        db.execSQL(
            "ALTER TABLE budgets_new RENAME TO budgets"
        )
    }
}

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        BudgetEntity::class,
        UserEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class FinTrackDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao

    abstract fun categoryDao(): CategoryDao

    abstract fun budgetDao(): BudgetDao

    abstract fun userDao(): UserDao
}
