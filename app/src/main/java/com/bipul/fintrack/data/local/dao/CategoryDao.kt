package com.bipul.fintrack.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bipul.fintrack.data.local.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategoryIgnore(category: CategoryEntity): Long

    @Query("""
        UPDATE categories
        SET name = :name,
            type = :type,
            updatedAt = :updateTime
        WHERE categoryId = :categoryId
          AND systemCategoryKey IS NULL
          AND userId = :userId
          AND :userId > 0
    """)
    suspend fun updateCustomCategory(
        categoryId: Long,
        userId: Long,
        name: String,
        type: String,
        updateTime: Long = System.currentTimeMillis()
    ): Int

    @Query("""
        DELETE FROM categories
        WHERE categoryId = :categoryId
          AND systemCategoryKey IS NULL
          AND userId = :userId
          AND :userId > 0
    """)
    suspend fun deleteCustomCategory(
        categoryId: Long,
        userId: Long
    ): Int

    @Query("""
        SELECT * FROM categories
        WHERE (systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS'))
           OR (systemCategoryKey IS NULL AND userId = :userId AND :userId > 0)
        ORDER BY name ASC
    """)
    fun getAllCategories(userId: Long): Flow<List<CategoryEntity>>

    @Query("""
        SELECT * FROM categories
        WHERE (systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS'))
           OR (systemCategoryKey IS NULL AND userId = :userId AND :userId > 0)
        ORDER BY name ASC
    """)
    suspend fun getAllCategoriesOnce(userId: Long): List<CategoryEntity>

    @Query("""
        SELECT * FROM categories
        WHERE type = :type
          AND ((systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS'))
           OR  (systemCategoryKey IS NULL AND userId = :userId AND :userId > 0))
        ORDER BY name ASC
    """)
    fun getCategoriesByType(type: String, userId: Long): Flow<List<CategoryEntity>>

    @Query("""
        SELECT * FROM categories
        WHERE systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS')
        ORDER BY name ASC
    """)
    fun getSystemCategoriesOnly(): Flow<List<CategoryEntity>>

    @Query("""
        SELECT * FROM categories
        WHERE type = :type
          AND systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS')
        ORDER BY name ASC
    """)
    fun getSystemCategoriesByType(type: String): Flow<List<CategoryEntity>>

    @Query("""
        SELECT * FROM categories
        WHERE name = :name AND type = :type
          AND ((systemCategoryKey IS NULL AND userId = :userId AND :userId > 0)
           OR  (systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS')))
        ORDER BY (CASE WHEN (systemCategoryKey IS NULL AND userId = :userId AND :userId > 0) THEN 0 ELSE 1 END) ASC, categoryId ASC
        LIMIT 1
    """)
    suspend fun getCategoryByNameAndType(name: String, type: String, userId: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE systemCategoryKey = :systemCategoryKey LIMIT 1")
    suspend fun getCategoryBySystemKey(systemCategoryKey: String): CategoryEntity?

    @Query("SELECT * FROM categories WHERE firestoreId = :firestoreId LIMIT 1")
    suspend fun getCategoryByFirestoreId(firestoreId: String): CategoryEntity?

    @Query("""
        SELECT * FROM categories
        WHERE categoryId = :categoryId
          AND ((systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS'))
           OR  (systemCategoryKey IS NULL AND userId = :userId AND :userId > 0))
        LIMIT 1
    """)
    suspend fun getCategoryById(categoryId: Long, userId: Long): CategoryEntity?
}
