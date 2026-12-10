package com.bipul.fintrack.data.local.database

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class FinTrackDatabaseMigrationTest {

    private val testDbName = "migration-test-db"

    @Test
    @Throws(IOException::class)
    fun testMigration7To8_preservesDataAndAddsSyncMetadata() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(testDbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(testDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("""
                        CREATE TABLE users (
                            userId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            fullName TEXT NOT NULL,
                            username TEXT NOT NULL,
                            email TEXT NOT NULL,
                            passwordHash TEXT NOT NULL,
                            biometricEnabled INTEGER NOT NULL,
                            firebaseUid TEXT
                        )
                    """.trimIndent())
                    db.execSQL("CREATE UNIQUE INDEX index_users_firebaseUid ON users(firebaseUid)")

                    db.execSQL("""
                        CREATE TABLE transactions (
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
                        CREATE TABLE budgets (
                            budgetId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            categoryId INTEGER NOT NULL,
                            amount REAL NOT NULL,
                            month TEXT NOT NULL,
                            userId INTEGER NOT NULL
                        )
                    """.trimIndent())

                    db.execSQL("""
                        CREATE TABLE categories (
                            categoryId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            name TEXT NOT NULL,
                            type TEXT NOT NULL
                        )
                    """.trimIndent())
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase

        // Insert test records in Version 7 database
        db.execSQL(
            """
            INSERT INTO users (userId, fullName, username, email, passwordHash, biometricEnabled, firebaseUid)
            VALUES (1, 'Alice', 'alice', 'alice@example.com', 'hash1', 0, 'uid-alice')
            """.trimIndent()
        )

        db.execSQL(
            """
            INSERT INTO transactions (transactionId, amount, transactionType, date, note, categoryId, userId)
            VALUES (100, 250.50, 'Expense', 1700000000000, 'Grocery', 1, 1)
            """.trimIndent()
        )

        db.execSQL(
            """
            INSERT INTO budgets (budgetId, categoryId, amount, month, userId)
            VALUES (50, 1, 500.0, 'November 2026', 1)
            """.trimIndent()
        )

        db.execSQL(
            """
            INSERT INTO categories (categoryId, name, type)
            VALUES (1, 'Food', 'Expense')
            """.trimIndent()
        )

        // Execute MIGRATION_7_8
        MIGRATION_7_8.migrate(db)

        // Verify Users table migration
        val userCursor = db.query("SELECT userId, fullName, email, firebaseUid, updatedAt FROM users WHERE userId = 1")
        assert(userCursor.moveToFirst())
        assert(userCursor.getLong(0) == 1L)
        assert(userCursor.getString(1) == "Alice")
        assert(userCursor.getString(2) == "alice@example.com")
        assert(userCursor.getString(3) == "uid-alice")
        assert(userCursor.getLong(4) > 0L)
        userCursor.close()

        // Verify Transactions table migration
        val txCursor = db.query("SELECT transactionId, amount, date, firestoreId, syncStatus, isDeleted, createdAt, updatedAt FROM transactions WHERE transactionId = 100")
        assert(txCursor.moveToFirst())
        assert(txCursor.getLong(0) == 100L)
        assert(txCursor.getDouble(1) == 250.50)
        assert(txCursor.getLong(2) == 1700000000000L)
        assert(txCursor.getString(3).startsWith("tx_100_"))
        assert(txCursor.getString(4) == "PENDING")
        assert(txCursor.getInt(5) == 0)
        assert(txCursor.getLong(6) == 1700000000000L)
        assert(txCursor.getLong(7) == 1700000000000L)
        txCursor.close()

        // Verify Budgets table migration
        val bdgCursor = db.query("SELECT budgetId, categoryId, amount, month, firestoreId, syncStatus, isDeleted FROM budgets WHERE budgetId = 50")
        assert(bdgCursor.moveToFirst())
        assert(bdgCursor.getLong(0) == 50L)
        assert(bdgCursor.getLong(1) == 1L)
        assert(bdgCursor.getDouble(2) == 500.0)
        assert(bdgCursor.getString(3) == "November 2026")
        assert(bdgCursor.getString(4).startsWith("bdg_50_"))
        assert(bdgCursor.getString(5) == "PENDING")
        assert(bdgCursor.getInt(6) == 0)
        bdgCursor.close()

        // Verify Categories table migration
        val catCursor = db.query("SELECT categoryId, name, type, isSystem, firestoreId, userId, updatedAt FROM categories WHERE categoryId = 1")
        assert(catCursor.moveToFirst())
        assert(catCursor.getLong(0) == 1L)
        assert(catCursor.getString(1) == "Food")
        assert(catCursor.getString(2) == "Expense")
        assert(catCursor.getInt(3) == 1)
        assert(catCursor.isNull(4))
        assert(catCursor.isNull(5))
        assert(catCursor.getLong(6) > 0L)
        catCursor.close()

        db.close()
    }

    @Test
    @Throws(IOException::class)
    fun testMigration8To9_preservesDataAndAddsProfileImagePath() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(testDbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(testDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(8) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("""
                        CREATE TABLE users (
                            userId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            fullName TEXT NOT NULL,
                            username TEXT NOT NULL,
                            email TEXT NOT NULL,
                            passwordHash TEXT NOT NULL,
                            biometricEnabled INTEGER NOT NULL,
                            firebaseUid TEXT,
                            updatedAt INTEGER NOT NULL DEFAULT 0
                        )
                    """.trimIndent())
                    db.execSQL("CREATE UNIQUE INDEX index_users_firebaseUid ON users(firebaseUid)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase

        db.execSQL(
            """
            INSERT INTO users (userId, fullName, username, email, passwordHash, biometricEnabled, firebaseUid, updatedAt)
            VALUES (1, 'Alice', 'alice', 'alice@example.com', 'hash1', 0, 'uid-alice', 1700000000000)
            """.trimIndent()
        )

        MIGRATION_8_9.migrate(db)

        val userCursor = db.query("SELECT userId, fullName, profileImagePath FROM users WHERE userId = 1")
        assert(userCursor.moveToFirst())
        assert(userCursor.getLong(0) == 1L)
        assert(userCursor.getString(1) == "Alice")
        assert(userCursor.isNull(2))
        userCursor.close()

        db.close()
    }

    @Test
    @Throws(IOException::class)
    fun testMigration9To10_preservesDataAndAddsAlertFlags() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(testDbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(testDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(9) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("""
                        CREATE TABLE budgets (
                            budgetId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            categoryId INTEGER NOT NULL,
                            amount REAL NOT NULL,
                            month TEXT NOT NULL,
                            userId INTEGER NOT NULL,
                            firestoreId TEXT NOT NULL,
                            createdAt INTEGER NOT NULL,
                            updatedAt INTEGER NOT NULL,
                            isDeleted INTEGER NOT NULL,
                            syncStatus TEXT NOT NULL
                        )
                    """.trimIndent())
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase

        db.execSQL(
            """
            INSERT INTO budgets (budgetId, categoryId, amount, month, userId, firestoreId, createdAt, updatedAt, isDeleted, syncStatus)
            VALUES (1, 5, 1000.0, 'December 2026', 1, 'bdg_1_abc', 1700000000000, 1700000000000, 0, 'SYNCED')
            """.trimIndent()
        )

        MIGRATION_9_10.migrate(db)

        val cursor = db.query("SELECT budgetId, amount, is80PercentAlertSent, is100PercentAlertSent FROM budgets WHERE budgetId = 1")
        assert(cursor.moveToFirst())
        assert(cursor.getLong(0) == 1L)
        assert(cursor.getDouble(1) == 1000.0)
        assert(cursor.getInt(2) == 0) // Default false (0)
        assert(cursor.getInt(3) == 0) // Default false (0)
        cursor.close()

        db.close()
    }

    @Test
    @Throws(IOException::class)
    fun testMigration10To11_createsRecurringBillsTable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(testDbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(testDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(10) {
                override fun onCreate(db: SupportSQLiteDatabase) {}
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase

        MIGRATION_10_11.migrate(db)

        db.execSQL(
            """
            INSERT INTO recurring_bills (id, userId, title, amount, categoryName, dueDayOfMonth, note, isActive, firestoreId, createdAt, updatedAt, isDeleted, syncStatus)
            VALUES (1, 1, 'Internet Bill', 60.0, 'Utilities', 5, 'Fiber', 1, 'bill_1_abc', 1700000000000, 1700000000000, 0, 'PENDING')
            """.trimIndent()
        )

        val cursor = db.query("SELECT id, title, amount, categoryName, dueDayOfMonth FROM recurring_bills WHERE id = 1")
        assert(cursor.moveToFirst())
        assert(cursor.getLong(0) == 1L)
        assert(cursor.getString(1) == "Internet Bill")
        assert(cursor.getDouble(2) == 60.0)
        assert(cursor.getString(3) == "Utilities")
        assert(cursor.getInt(4) == 5)
        cursor.close()

        db.close()
    }
}
