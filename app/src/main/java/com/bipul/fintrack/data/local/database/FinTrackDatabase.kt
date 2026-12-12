package com.bipul.fintrack.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.dao.RecurringBillDao
import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.dao.UserDao
import com.bipul.fintrack.data.local.entity.BudgetEntity
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.RecurringBillEntity
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.local.entity.UserEntity

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE budgets ADD COLUMN userId INTEGER")
        db.execSQL("UPDATE budgets SET userId = 1 WHERE userId IS NULL")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {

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
                transactionId, amount, transactionType,
                date, note, categoryId, userId
            )
            SELECT
                transactionId, amount, transactionType,
                date, note, categoryId, userId
            FROM transactions
        """.trimIndent())

        db.execSQL("DROP TABLE transactions")
        db.execSQL("ALTER TABLE transactions_new RENAME TO transactions")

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
                budgetId, categoryId, amount, month, userId
            )
            SELECT
                budgetId, categoryId, amount, month, userId
            FROM budgets
        """.trimIndent())

        db.execSQL("DROP TABLE budgets")
        db.execSQL("ALTER TABLE budgets_new RENAME TO budgets")
    }
}

// Version 6 -> 7: Add Firebase UID to local users.
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE users ADD COLUMN firebaseUid TEXT"
        )

        db.execSQL("""
            CREATE UNIQUE INDEX IF NOT EXISTS
            index_users_firebaseUid
            ON users(firebaseUid)
        """.trimIndent())
    }
}

// Version 7 -> 8: Add Cloud Synchronization Metadata (firestoreId, createdAt, updatedAt, isDeleted, syncStatus)
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Transactions
        db.execSQL("ALTER TABLE transactions ADD COLUMN firestoreId TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE transactions SET firestoreId = 'tx_' || transactionId || '_' || lower(hex(randomblob(8))) WHERE firestoreId = ''")
        db.execSQL("ALTER TABLE transactions ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE transactions SET createdAt = date WHERE createdAt = 0")
        db.execSQL("ALTER TABLE transactions ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE transactions SET updatedAt = date WHERE updatedAt = 0")
        db.execSQL("ALTER TABLE transactions ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE transactions ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING'")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_userId ON transactions(userId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_categoryId ON transactions(categoryId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_transactions_firestoreId ON transactions(firestoreId)")

        // Budgets
        db.execSQL("ALTER TABLE budgets ADD COLUMN firestoreId TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE budgets SET firestoreId = 'bdg_' || budgetId || '_' || lower(hex(randomblob(8))) WHERE firestoreId = ''")
        db.execSQL("ALTER TABLE budgets ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE budgets SET createdAt = strftime('%s', 'now') * 1000 WHERE createdAt = 0")
        db.execSQL("ALTER TABLE budgets ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE budgets SET updatedAt = strftime('%s', 'now') * 1000 WHERE updatedAt = 0")
        db.execSQL("ALTER TABLE budgets ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE budgets ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING'")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_budgets_userId ON budgets(userId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_budgets_categoryId ON budgets(categoryId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_budgets_firestoreId ON budgets(firestoreId)")

        // Users
        db.execSQL("ALTER TABLE users ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE users SET updatedAt = strftime('%s', 'now') * 1000 WHERE updatedAt = 0")

        // Categories
        db.execSQL("ALTER TABLE categories ADD COLUMN firestoreId TEXT")
        db.execSQL("ALTER TABLE categories ADD COLUMN isSystem INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE categories ADD COLUMN userId INTEGER")
        db.execSQL("ALTER TABLE categories ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE categories SET updatedAt = strftime('%s', 'now') * 1000 WHERE updatedAt = 0")
    }
}

// Version 8 -> 9: Add profileImagePath to users.
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE users ADD COLUMN profileImagePath TEXT")
    }
}

// Version 9 -> 10: Add budget notification tracking flags.
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE budgets ADD COLUMN is80PercentAlertSent INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE budgets ADD COLUMN is100PercentAlertSent INTEGER NOT NULL DEFAULT 0")
    }
}

// Version 10 -> 11: Add recurring_bills table and indexes.
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS recurring_bills (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                userId INTEGER NOT NULL,
                title TEXT NOT NULL,
                amount REAL NOT NULL,
                categoryName TEXT NOT NULL,
                dueDayOfMonth INTEGER NOT NULL DEFAULT 1,
                note TEXT NOT NULL DEFAULT '',
                isActive INTEGER NOT NULL DEFAULT 1,
                lastPaidMonth TEXT,
                lastTransactionId INTEGER,
                firestoreId TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL,
                isDeleted INTEGER NOT NULL DEFAULT 0,
                syncStatus TEXT NOT NULL DEFAULT 'PENDING'
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_bills_userId ON recurring_bills(userId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_recurring_bills_firestoreId ON recurring_bills(firestoreId)")
    }
}

// Version 11 -> 12: Add systemCategoryKey column and unique index to categories.
val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE categories ADD COLUMN systemCategoryKey TEXT")
        db.execSQL("""
            CREATE UNIQUE INDEX IF NOT EXISTS
            index_categories_systemCategoryKey
            ON categories(systemCategoryKey)
        """.trimIndent())
    }
}

// Version 12 -> 13: Add isDeleted and syncStatus columns to categories.
val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE categories ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE categories ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'SYNCED'")
    }
}

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        BudgetEntity::class,
        UserEntity::class,
        RecurringBillEntity::class
    ],
    version = 13,
    exportSchema = true
)
abstract class FinTrackDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao

    abstract fun categoryDao(): CategoryDao

    abstract fun budgetDao(): BudgetDao

    abstract fun userDao(): UserDao

    abstract fun recurringBillDao(): RecurringBillDao
}
