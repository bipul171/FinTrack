package com.bipul.fintrack.data.repository

import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.dao.UserDao
import com.bipul.fintrack.data.local.database.FinTrackDatabase
import com.bipul.fintrack.data.local.entity.BudgetEntity
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.util.backup.BackupEncryptor
import com.bipul.fintrack.util.backup.BackupPayload
import com.bipul.fintrack.util.backup.UserMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito

class BackupRepositoryTest {

    private lateinit var repository: BackupRepository
    private lateinit var mockSessionManager: SessionManager

    @Before
    fun setUp() {
        val database = Mockito.mock(FinTrackDatabase::class.java)
        val userDao = Mockito.mock(UserDao::class.java)
        val transactionDao = Mockito.mock(TransactionDao::class.java)
        val budgetDao = Mockito.mock(BudgetDao::class.java)
        val categoryDao = Mockito.mock(CategoryDao::class.java)
        mockSessionManager = Mockito.mock(SessionManager::class.java)

        Mockito.doReturn(5L).`when`(mockSessionManager).getUserId()

        repository = BackupRepository(database, userDao, transactionDao, budgetDao, categoryDao, mockSessionManager)
    }

    @Test
    fun serializeAndDeserialize_preservesPayloadIntegrity() {
        val samplePayload = BackupPayload(
            backupVersion = 1,
            appVersion = "1.0",
            createdAtMillis = 1700000000000L,
            userMetadata = UserMetadata(
                fullName = "John Doe",
                username = "johndoe",
                email = "john@example.com"
            ),
            categories = listOf(
                CategoryEntity(categoryId = 1, name = "Food", type = "Expense", systemCategoryKey = "SYSTEM_FOOD"),
                CategoryEntity(categoryId = 2, name = "Salary", type = "Income")
            ),
            transactions = listOf(
                TransactionEntity(
                    transactionId = 100,
                    amount = 250.75,
                    transactionType = "Expense",
                    date = 1700000500000L,
                    note = "Dinner",
                    categoryId = 1,
                    userId = 5
                )
            ),
            budgets = listOf(
                BudgetEntity(
                    budgetId = 50,
                    categoryId = 1,
                    amount = 500.0,
                    month = "November 2026",
                    userId = 5
                )
            )
        )

        val json = repository.serializePayload(samplePayload)
        val deserialized = repository.deserializePayload(json)

        assertEquals(samplePayload.backupVersion, deserialized.backupVersion)
        assertEquals(samplePayload.userMetadata.fullName, deserialized.userMetadata.fullName)
        assertEquals(samplePayload.categories.size, deserialized.categories.size)
        assertEquals("SYSTEM_FOOD", deserialized.categories[0].systemCategoryKey)
        assertEquals(samplePayload.transactions.size, deserialized.transactions.size)
        assertEquals(samplePayload.transactions[0].amount, deserialized.transactions[0].amount, 0.001)
        assertEquals(samplePayload.budgets.size, deserialized.budgets.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun deserializePayload_unsupportedVersion_throwsIllegalArgumentException() {
        val futurePayloadJson = """
            {
                "backupVersion": 99,
                "appVersion": "99.0",
                "createdAtMillis": 1700000000000,
                "userMetadata": {"fullName":"Future User","username":"future","email":"future@example.com"},
                "categories": [],
                "transactions": [],
                "budgets": []
            }
        """.trimIndent()

        repository.deserializePayload(futurePayloadJson)
    }

    @Test
    fun encryptedPayload_streamRoundTrip_restoresDataCorrectly() {
        val samplePayload = BackupPayload(
            backupVersion = 1,
            appVersion = "1.0",
            createdAtMillis = 1700000000000L,
            userMetadata = UserMetadata("Drive User", "driveuser", "drive@example.com"),
            categories = emptyList(),
            transactions = emptyList(),
            budgets = emptyList()
        )

        val json = repository.serializePayload(samplePayload)
        val encryptedBytes = BackupEncryptor.encrypt(json, "MyDriveBackupPassword123!".toCharArray())

        val decryptedJson = BackupEncryptor.decrypt(encryptedBytes, "MyDriveBackupPassword123!".toCharArray())
        val restoredPayload = repository.deserializePayload(decryptedJson)

        assertEquals("Drive User", restoredPayload.userMetadata.fullName)
        assertEquals("drive@example.com", restoredPayload.userMetadata.email)
    }

    @Test
    fun inspectAndRestore_reusingPasswordCharArray_succeedsWithoutAEADBadTagException() {
        val sharedPassword = "ReusedPasswordCharBuffer123!".toCharArray()
        val samplePayload = BackupPayload(
            backupVersion = 1,
            appVersion = "1.0",
            createdAtMillis = 1700000000000L,
            userMetadata = UserMetadata("Multi Pass User", "multipass", "multi@example.com"),
            categories = emptyList(),
            transactions = emptyList(),
            budgets = emptyList()
        )

        val json = repository.serializePayload(samplePayload)
        val encryptedBytes = BackupEncryptor.encrypt(json, sharedPassword)

        // First pass: inspect backup (previously zeroed sharedPassword)
        val decryptedJson1 = BackupEncryptor.decrypt(encryptedBytes, sharedPassword)
        assertNotNull(decryptedJson1)

        // Second pass: restore backup reusing sharedPassword
        val decryptedJson2 = BackupEncryptor.decrypt(encryptedBytes, sharedPassword)
        assertNotNull(decryptedJson2)

        val restoredPayload = repository.deserializePayload(decryptedJson2)
        assertEquals("Multi Pass User", restoredPayload.userMetadata.fullName)
    }

    @Test
    fun largeBackupPayload_encryptsAndDecryptsSuccessfully() {
        val largeTxList = (1..5000).map { i ->
            TransactionEntity(
                transactionId = i.toLong(),
                amount = i * 12.5,
                transactionType = if (i % 2 == 0) "Expense" else "Income",
                date = System.currentTimeMillis() - i * 100000,
                note = "Transaction Note $i for large dataset testing",
                categoryId = (i % 10).toLong() + 1,
                userId = 1
            )
        }

        val largePayload = BackupPayload(
            backupVersion = 1,
            appVersion = "1.0",
            createdAtMillis = System.currentTimeMillis(),
            userMetadata = UserMetadata("Large User", "largeuser", "large@example.com"),
            categories = emptyList(),
            transactions = largeTxList,
            budgets = emptyList()
        )

        val password = "LargeDatasetPassword123!".toCharArray()
        val json = repository.serializePayload(largePayload)
        val encryptedBytes = BackupEncryptor.encrypt(json, password)

        val decryptedJson = BackupEncryptor.decrypt(encryptedBytes, password)
        val restoredPayload = repository.deserializePayload(decryptedJson)

        assertEquals(5000, restoredPayload.transactions.size)
        assertEquals(largeTxList[4999].note, restoredPayload.transactions[4999].note)
    }
}
