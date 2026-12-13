package com.bipul.fintrack.data.local.database

import android.database.sqlite.SQLiteConstraintException
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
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

        try {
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
            db.query("SELECT userId, fullName, email, firebaseUid, updatedAt FROM users WHERE userId = 1").use { userCursor ->
                assertTrue(userCursor.moveToFirst())
                assertEquals(1L, userCursor.getLong(0))
                assertEquals("Alice", userCursor.getString(1))
                assertEquals("alice@example.com", userCursor.getString(2))
                assertEquals("uid-alice", userCursor.getString(3))
                assertTrue(userCursor.getLong(4) > 0L)
            }

            // Verify Transactions table migration
            db.query("SELECT transactionId, amount, date, firestoreId, syncStatus, isDeleted, createdAt, updatedAt FROM transactions WHERE transactionId = 100").use { txCursor ->
                assertTrue(txCursor.moveToFirst())
                assertEquals(100L, txCursor.getLong(0))
                assertEquals(250.50, txCursor.getDouble(1), 0.001)
                assertEquals(1700000000000L, txCursor.getLong(2))
                assertTrue(txCursor.getString(3).startsWith("tx_100_"))
                assertEquals("PENDING", txCursor.getString(4))
                assertEquals(0, txCursor.getInt(5))
                assertEquals(1700000000000L, txCursor.getLong(6))
                assertEquals(1700000000000L, txCursor.getLong(7))
            }

            // Verify Budgets table migration
            db.query("SELECT budgetId, categoryId, amount, month, firestoreId, syncStatus, isDeleted FROM budgets WHERE budgetId = 50").use { bdgCursor ->
                assertTrue(bdgCursor.moveToFirst())
                assertEquals(50L, bdgCursor.getLong(0))
                assertEquals(1L, bdgCursor.getLong(1))
                assertEquals(500.0, bdgCursor.getDouble(2), 0.001)
                assertEquals("November 2026", bdgCursor.getString(3))
                assertTrue(bdgCursor.getString(4).startsWith("bdg_50_"))
                assertEquals("PENDING", bdgCursor.getString(5))
                assertEquals(0, bdgCursor.getInt(6))
            }

            // Verify Categories table migration
            db.query("SELECT categoryId, name, type, isSystem, firestoreId, userId, updatedAt FROM categories WHERE categoryId = 1").use { catCursor ->
                assertTrue(catCursor.moveToFirst())
                assertEquals(1L, catCursor.getLong(0))
                assertEquals("Food", catCursor.getString(1))
                assertEquals("Expense", catCursor.getString(2))
                assertEquals(1, catCursor.getInt(3))
                assertTrue(catCursor.isNull(4))
                assertTrue(catCursor.isNull(5))
                assertTrue(catCursor.getLong(6) > 0L)
            }
        } finally {
            db.close()
        }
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

        try {
            db.execSQL(
                """
                INSERT INTO users (userId, fullName, username, email, passwordHash, biometricEnabled, firebaseUid, updatedAt)
                VALUES (1, 'Alice', 'alice', 'alice@example.com', 'hash1', 0, 'uid-alice', 1700000000000)
                """.trimIndent()
            )

            MIGRATION_8_9.migrate(db)

            db.query("SELECT userId, fullName, profileImagePath FROM users WHERE userId = 1").use { userCursor ->
                assertTrue(userCursor.moveToFirst())
                assertEquals(1L, userCursor.getLong(0))
                assertEquals("Alice", userCursor.getString(1))
                assertTrue(userCursor.isNull(2))
            }
        } finally {
            db.close()
        }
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

        try {
            db.execSQL(
                """
                INSERT INTO budgets (budgetId, categoryId, amount, month, userId, firestoreId, createdAt, updatedAt, isDeleted, syncStatus)
                VALUES (1, 5, 1000.0, 'December 2026', 1, 'bdg_1_abc', 1700000000000, 1700000000000, 0, 'SYNCED')
                """.trimIndent()
            )

            MIGRATION_9_10.migrate(db)

            db.query("SELECT budgetId, amount, is80PercentAlertSent, is100PercentAlertSent FROM budgets WHERE budgetId = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(0))
                assertEquals(1000.0, cursor.getDouble(1), 0.001)
                assertEquals(0, cursor.getInt(2))
                assertEquals(0, cursor.getInt(3))
            }
        } finally {
            db.close()
        }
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

        try {
            MIGRATION_10_11.migrate(db)

            db.execSQL(
                """
                INSERT INTO recurring_bills (id, userId, title, amount, categoryName, dueDayOfMonth, note, isActive, firestoreId, createdAt, updatedAt, isDeleted, syncStatus)
                VALUES (1, 1, 'Internet Bill', 60.0, 'Utilities', 5, 'Fiber', 1, 'bill_1_abc', 1700000000000, 1700000000000, 0, 'PENDING')
                """.trimIndent()
            )

            db.query("SELECT id, title, amount, categoryName, dueDayOfMonth FROM recurring_bills WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(0))
                assertEquals("Internet Bill", cursor.getString(1))
                assertEquals(60.0, cursor.getDouble(2), 0.001)
                assertEquals("Utilities", cursor.getString(3))
                assertEquals(5, cursor.getInt(4))
            }
        } finally {
            db.close()
        }
    }

    @Test
    @Throws(IOException::class)
    fun testMigration11To12_addsSystemCategoryKeyAndIndex_andEnforcesUniqueness() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(testDbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(testDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(11) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("""
                        CREATE TABLE categories (
                            categoryId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            name TEXT NOT NULL,
                            type TEXT NOT NULL,
                            firestoreId TEXT,
                            isSystem INTEGER NOT NULL,
                            userId INTEGER,
                            updatedAt INTEGER NOT NULL
                        )
                    """.trimIndent())

                    db.execSQL("""
                        CREATE TABLE transactions (
                            transactionId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            amount REAL NOT NULL,
                            transactionType TEXT NOT NULL,
                            date INTEGER NOT NULL,
                            note TEXT NOT NULL,
                            categoryId INTEGER,
                            userId INTEGER NOT NULL,
                            firestoreId TEXT NOT NULL,
                            createdAt INTEGER NOT NULL,
                            updatedAt INTEGER NOT NULL,
                            isDeleted INTEGER NOT NULL,
                            syncStatus TEXT NOT NULL
                        )
                    """.trimIndent())

                    db.execSQL("""
                        CREATE TABLE budgets (
                            budgetId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            categoryId INTEGER NOT NULL,
                            amount REAL NOT NULL,
                            month TEXT NOT NULL,
                            userId INTEGER NOT NULL,
                            is80PercentAlertSent INTEGER NOT NULL,
                            is100PercentAlertSent INTEGER NOT NULL,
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

        try {
            // Insert System Category (Record 1) and Custom Category (Record 2) in Version 11 schema
            db.execSQL(
                """
                INSERT INTO categories (categoryId, name, type, firestoreId, isSystem, userId, updatedAt)
                VALUES (1, 'Food', 'Expense', 'cat_1_fs', 1, NULL, 1700000000000)
                """.trimIndent()
            )

            db.execSQL(
                """
                INSERT INTO categories (categoryId, name, type, firestoreId, isSystem, userId, updatedAt)
                VALUES (10, 'Gym', 'Expense', 'cat_10_fs', 0, 5, 1700000500000)
                """.trimIndent()
            )

            // Insert Transactions and Budgets referencing categoryId = 1
            db.execSQL(
                """
                INSERT INTO transactions (transactionId, amount, transactionType, date, note, categoryId, userId, firestoreId, createdAt, updatedAt, isDeleted, syncStatus)
                VALUES (101, 45.0, 'Expense', 1700000100000, 'Lunch', 1, 5, 'tx_101', 1700000100000, 1700000100000, 0, 'SYNCED')
                """.trimIndent()
            )

            db.execSQL(
                """
                INSERT INTO budgets (budgetId, categoryId, amount, month, userId, is80PercentAlertSent, is100PercentAlertSent, firestoreId, createdAt, updatedAt, isDeleted, syncStatus)
                VALUES (201, 1, 500.0, 'December 2026', 5, 0, 0, 'bdg_201', 1700000100000, 1700000100000, 0, 'SYNCED')
                """.trimIndent()
            )

            // Execute MIGRATION_11_12
            MIGRATION_11_12.migrate(db)

            // 1. Verify existing category fields and systemCategoryKey = NULL
            db.query("SELECT categoryId, name, type, firestoreId, isSystem, userId, updatedAt, systemCategoryKey FROM categories WHERE categoryId = 1").use { catCursor ->
                assertTrue(catCursor.moveToFirst())
                assertEquals(1L, catCursor.getLong(0))
                assertEquals("Food", catCursor.getString(1))
                assertEquals("Expense", catCursor.getString(2))
                assertEquals("cat_1_fs", catCursor.getString(3))
                assertEquals(1, catCursor.getInt(4))
                assertTrue(catCursor.isNull(5))
                assertEquals(1700000000000L, catCursor.getLong(6))
                assertTrue(catCursor.isNull(7))
            }

            db.query("SELECT categoryId, name, type, firestoreId, isSystem, userId, updatedAt, systemCategoryKey FROM categories WHERE categoryId = 10").use { catCursor ->
                assertTrue(catCursor.moveToFirst())
                assertEquals(10L, catCursor.getLong(0))
                assertEquals("Gym", catCursor.getString(1))
                assertEquals("Expense", catCursor.getString(2))
                assertEquals("cat_10_fs", catCursor.getString(3))
                assertEquals(0, catCursor.getInt(4))
                assertEquals(5L, catCursor.getLong(5))
                assertEquals(1700000500000L, catCursor.getLong(6))
                assertTrue(catCursor.isNull(7))
            }

            // 2. Verify Transaction and Budget foreign category references remain valid
            db.query("SELECT transactionId, categoryId FROM transactions WHERE transactionId = 101").use { txCursor ->
                assertTrue(txCursor.moveToFirst())
                assertEquals(101L, txCursor.getLong(0))
                assertEquals(1L, txCursor.getLong(1))
            }

            db.query("SELECT budgetId, categoryId FROM budgets WHERE budgetId = 201").use { bdgCursor ->
                assertTrue(bdgCursor.moveToFirst())
                assertEquals(201L, bdgCursor.getLong(0))
                assertEquals(1L, bdgCursor.getLong(1))
            }

            // 3. Verify PRAGMA metadata confirms index_categories_systemCategoryKey exists and is UNIQUE
            var indexFound = false
            var isUnique = false
            db.query("PRAGMA index_list('categories')").use { pragmaCursor ->
                while (pragmaCursor.moveToNext()) {
                    val indexName = pragmaCursor.getString(pragmaCursor.getColumnIndexOrThrow("name"))
                    if (indexName == "index_categories_systemCategoryKey") {
                        indexFound = true
                        isUnique = pragmaCursor.getInt(pragmaCursor.getColumnIndexOrThrow("unique")) == 1
                        break
                    }
                }
            }
            assertTrue("Unique index index_categories_systemCategoryKey must exist in SQLite metadata", indexFound)
            assertTrue("Index index_categories_systemCategoryKey must be UNIQUE", isUnique)

            // 4. Verify multiple NULL systemCategoryKey values are accepted
            db.execSQL(
                """
                INSERT INTO categories (name, type, firestoreId, isSystem, userId, updatedAt, systemCategoryKey)
                VALUES ('Movies', 'Expense', 'cat_11_fs', 0, 5, 1700000900000, NULL)
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO categories (name, type, firestoreId, isSystem, userId, updatedAt, systemCategoryKey)
                VALUES ('Books', 'Expense', 'cat_12_fs', 0, 5, 1700000950000, NULL)
                """.trimIndent()
            )

            // 5. Verify duplicate non-NULL systemCategoryKey values are REJECTED by unique index
            db.execSQL(
                """
                INSERT INTO categories (name, type, firestoreId, isSystem, userId, updatedAt, systemCategoryKey)
                VALUES ('Food System', 'Expense', 'cat_13_fs', 1, NULL, 1700001000000, 'SYSTEM_FOOD')
                """.trimIndent()
            )

            try {
                db.execSQL(
                    """
                    INSERT INTO categories (name, type, firestoreId, isSystem, userId, updatedAt, systemCategoryKey)
                    VALUES ('Food Duplicate', 'Expense', 'cat_14_fs', 1, NULL, 1700001050000, 'SYSTEM_FOOD')
                    """.trimIndent()
                )
                fail("Inserting duplicate non-NULL systemCategoryKey 'SYSTEM_FOOD' must fail with SQLiteConstraintException")
            } catch (e: SQLiteConstraintException) {
                // Expected behaviour: Unique index constraint rejects duplicate non-null key
                assertNotNull(e.message)
            }
        } finally {
            db.close()
        }
    }

    @Test
    @Throws(IOException::class)
    fun testMigration12To13_addsIsDeletedAndSyncStatus_andPreservesData() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(testDbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(testDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(12) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("""
                        CREATE TABLE categories (
                            categoryId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            name TEXT NOT NULL,
                            type TEXT NOT NULL,
                            systemCategoryKey TEXT,
                            firestoreId TEXT,
                            isSystem INTEGER NOT NULL,
                            userId INTEGER,
                            updatedAt INTEGER NOT NULL
                        )
                    """.trimIndent())

                    db.execSQL("""
                        CREATE UNIQUE INDEX IF NOT EXISTS index_categories_systemCategoryKey
                        ON categories(systemCategoryKey)
                    """.trimIndent())
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase

        try {
            db.execSQL(
                """
                INSERT INTO categories (categoryId, name, type, systemCategoryKey, firestoreId, isSystem, userId, updatedAt)
                VALUES (1, 'Food', 'Expense', 'SYSTEM_FOOD', 'cat_1_fs', 1, NULL, 1700000000000)
                """.trimIndent()
            )

            db.execSQL(
                """
                INSERT INTO categories (categoryId, name, type, systemCategoryKey, firestoreId, isSystem, userId, updatedAt)
                VALUES (10, 'Gym', 'Expense', NULL, 'cat_10_fs', 0, 5, 1700000500000)
                """.trimIndent()
            )

            MIGRATION_12_13.migrate(db)

            db.query("SELECT categoryId, name, type, isDeleted, syncStatus FROM categories WHERE categoryId = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(0))
                assertEquals("Food", cursor.getString(1))
                assertEquals("Expense", cursor.getString(2))
                assertEquals(0, cursor.getInt(3))
                assertEquals("SYNCED", cursor.getString(4))
            }

            db.query("SELECT categoryId, name, type, isDeleted, syncStatus FROM categories WHERE categoryId = 10").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(10L, cursor.getLong(0))
                assertEquals("Gym", cursor.getString(1))
                assertEquals("Expense", cursor.getString(2))
                assertEquals(0, cursor.getInt(3))
                assertEquals("SYNCED", cursor.getString(4))
            }

            // Verify PRAGMA metadata confirms isDeleted & syncStatus exist with NOT NULL & DEFAULT values
            var isDeletedFound = false
            var syncStatusFound = false

            db.query("PRAGMA table_info('categories')").use { pragmaCursor ->
                val nameIndex = pragmaCursor.getColumnIndexOrThrow("name")
                val notNullIndex = pragmaCursor.getColumnIndexOrThrow("notnull")
                val dfltValueIndex = pragmaCursor.getColumnIndexOrThrow("dflt_value")

                while (pragmaCursor.moveToNext()) {
                    val colName = pragmaCursor.getString(nameIndex)
                    if (colName == "isDeleted") {
                        isDeletedFound = true
                        assertEquals(1, pragmaCursor.getInt(notNullIndex))
                        assertEquals("0", pragmaCursor.getString(dfltValueIndex))
                    }
                    if (colName == "syncStatus") {
                        syncStatusFound = true
                        assertEquals(1, pragmaCursor.getInt(notNullIndex))
                        assertEquals("'SYNCED'", pragmaCursor.getString(dfltValueIndex))
                    }
                }
            }

            assertTrue("isDeleted column must exist in SQLite metadata", isDeletedFound)
            assertTrue("syncStatus column must exist in SQLite metadata", syncStatusFound)
        } finally {
            db.close()
        }
    }
}
