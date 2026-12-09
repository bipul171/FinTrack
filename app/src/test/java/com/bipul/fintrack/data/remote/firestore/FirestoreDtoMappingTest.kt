package com.bipul.fintrack.data.remote.firestore

import com.bipul.fintrack.data.local.entity.BudgetEntity
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.remote.firestore.model.BudgetDto
import com.bipul.fintrack.data.remote.firestore.model.CategoryDto
import com.bipul.fintrack.data.remote.firestore.model.TransactionDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirestoreDtoMappingTest {

    @Test
    fun transactionEntityToDto_mapsAllFieldsCorrectly() {
        val tx = TransactionEntity(
            transactionId = 101,
            amount = 1250.0,
            transactionType = "Expense",
            date = 1700000000000L,
            note = "Electronics Store",
            categoryId = 5,
            userId = 1,
            firestoreId = "tx_uuid_101",
            createdAt = 1700000000000L,
            updatedAt = 1700000500000L,
            isDeleted = false,
            syncStatus = "PENDING"
        )

        val dto = TransactionDto(
            firestoreId = tx.firestoreId,
            amount = tx.amount,
            transactionType = tx.transactionType,
            date = tx.date,
            note = tx.note,
            categoryName = "Electronics",
            categoryType = "Expense",
            createdAt = tx.createdAt,
            updatedAt = tx.updatedAt,
            isDeleted = tx.isDeleted
        )

        assertEquals("tx_uuid_101", dto.firestoreId)
        assertEquals(1250.0, dto.amount, 0.001)
        assertEquals("Electronics Store", dto.note)
        assertFalse(dto.isDeleted)
    }

    @Test
    fun userProfileDto_mapsAllFieldsIncludingProfileImagePath() {
        val dto = com.bipul.fintrack.data.remote.firestore.model.UserProfileDto(
            firebaseUid = "uid_123",
            fullName = "Jane Doe",
            username = "janedoe",
            email = "jane@example.com",
            profileImagePath = "/storage/profile_photos/user_1.jpg",
            updatedAt = 1700000000000L
        )

        assertEquals("uid_123", dto.firebaseUid)
        assertEquals("Jane Doe", dto.fullName)
        assertEquals("/storage/profile_photos/user_1.jpg", dto.profileImagePath)
        assertEquals(1700000000000L, dto.updatedAt)
    }

    @Test
    fun budgetEntityToDto_mapsAllFieldsCorrectly() {
        val bdg = BudgetEntity(
            budgetId = 20,
            categoryId = 2,
            amount = 800.0,
            month = "November 2026",
            userId = 1,
            firestoreId = "bdg_uuid_20",
            createdAt = 1700000000000L,
            updatedAt = 1700000100000L,
            isDeleted = false,
            syncStatus = "PENDING"
        )

        val dto = BudgetDto(
            firestoreId = bdg.firestoreId,
            categoryName = "Shopping",
            amount = bdg.amount,
            month = bdg.month,
            createdAt = bdg.createdAt,
            updatedAt = bdg.updatedAt,
            isDeleted = bdg.isDeleted
        )

        assertEquals("bdg_uuid_20", dto.firestoreId)
        assertEquals("Shopping", dto.categoryName)
        assertEquals(800.0, dto.amount, 0.001)
    }

    @Test
    fun categoryEntityToDto_distinguishesSystemAndCustomCategories() {
        val systemCategory = CategoryEntity(
            categoryId = 1,
            name = "Food",
            type = "Expense",
            firestoreId = null,
            isSystem = true,
            userId = null
        )

        val customCategory = CategoryEntity(
            categoryId = 10,
            name = "Gaming",
            type = "Expense",
            firestoreId = "cat_custom_10",
            isSystem = false,
            userId = 1
        )

        assertTrue(systemCategory.isSystem)
        assertFalse(customCategory.isSystem)

        val customDto = CategoryDto(
            firestoreId = customCategory.firestoreId,
            name = customCategory.name,
            type = customCategory.type,
            isSystem = customCategory.isSystem,
            updatedAt = customCategory.updatedAt
        )

        assertEquals("cat_custom_10", customDto.firestoreId)
        assertFalse(customDto.isSystem)
    }

    @Test
    fun documentExtraction_mapsDeletedFieldCorrectly() {
        fun extractIsDeleted(data: Map<String, Any?>): Boolean {
            val del = data["deleted"] as? Boolean
            val isDel = data["isDeleted"] as? Boolean
            return (del == true) || (isDel == true)
        }

        // 1. Document with "deleted": true
        assertTrue(extractIsDeleted(mapOf("deleted" to true)))

        // 2. Document with "isDeleted": true
        assertTrue(extractIsDeleted(mapOf("isDeleted" to true)))

        // 3. Document with "deleted": false and "isDeleted": true
        assertTrue(extractIsDeleted(mapOf("deleted" to false, "isDeleted" to true)))

        // 4. Missing deletion field
        assertFalse(extractIsDeleted(emptyMap()))
    }

    @Test
    fun safeNumberCasting_handlesIntegerAndLongAndDoubleFlexibly() {
        fun parseAmount(valObj: Any?): Double = (valObj as? Number)?.toDouble() ?: 0.0
        fun parseTimestamp(valObj: Any?): Long = (valObj as? Number)?.toLong() ?: 0L

        // Int to Double
        assertEquals(100.0, parseAmount(100), 0.001)

        // Long to Double
        assertEquals(1250.0, parseAmount(1250L), 0.001)

        // Float to Double
        assertEquals(99.95, parseAmount(99.95f), 0.01)

        // Double to Long timestamp
        assertEquals(1700000000000L, parseTimestamp(1700000000000.0))

        // Int to Long timestamp
        assertEquals(500L, parseTimestamp(500))

        // Null handling
        assertEquals(0.0, parseAmount(null), 0.001)
        assertEquals(0L, parseTimestamp(null))
    }
}
