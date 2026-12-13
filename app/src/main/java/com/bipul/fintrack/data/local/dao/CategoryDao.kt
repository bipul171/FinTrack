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
            syncStatus = 'PENDING',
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
        UPDATE categories
        SET isDeleted = 1,
            syncStatus = 'PENDING',
            updatedAt = :updateTime
        WHERE categoryId = :categoryId
          AND systemCategoryKey IS NULL
          AND isSystem = 0
          AND userId = :userId
          AND :userId > 0
    """)
    suspend fun softDeleteCustomCategory(
        categoryId: Long,
        userId: Long,
        updateTime: Long = System.currentTimeMillis()
    ): Int

    @Query("""
        UPDATE categories
        SET isDeleted = 1,
            syncStatus = 'SYNCED',
            updatedAt = :remoteUpdatedAt,
            firestoreId = CASE WHEN firestoreId IS NULL OR firestoreId = '' THEN :remoteFirestoreId ELSE firestoreId END
        WHERE categoryId = :categoryId
          AND userId = :userId
          AND :userId > 0
          AND systemCategoryKey IS NULL
          AND updatedAt < :remoteUpdatedAt
    """)
    suspend fun applyRemoteCategoryTombstone(
        categoryId: Long,
        userId: Long,
        remoteFirestoreId: String,
        remoteUpdatedAt: Long
    ): Int

    @Query("""
        UPDATE categories
        SET name = :name,
            type = :type,
            isDeleted = 0,
            syncStatus = 'SYNCED',
            updatedAt = :remoteUpdatedAt,
            firestoreId = CASE WHEN firestoreId IS NULL OR firestoreId = '' THEN :remoteFirestoreId ELSE firestoreId END
        WHERE categoryId = :categoryId
          AND userId = :userId
          AND :userId > 0
          AND systemCategoryKey IS NULL
          AND updatedAt < :remoteUpdatedAt
    """)
    suspend fun applyRemoteActiveCategoryUpdate(
        categoryId: Long,
        userId: Long,
        name: String,
        type: String,
        remoteFirestoreId: String,
        remoteUpdatedAt: Long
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
        WHERE (isDeleted = 0 OR isDeleted IS NULL)
          AND ((systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS'))
           OR  (systemCategoryKey IS NULL AND userId = :userId AND :userId > 0))
        ORDER BY name ASC
    """)
    fun getAllCategories(userId: Long): Flow<List<CategoryEntity>>

    @Query("""
        SELECT * FROM categories
        WHERE (isDeleted = 0 OR isDeleted IS NULL)
          AND ((systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS'))
           OR  (systemCategoryKey IS NULL AND userId = :userId AND :userId > 0))
        ORDER BY name ASC
    """)
    suspend fun getAllCategoriesOnce(userId: Long): List<CategoryEntity>

    @Query("""
        SELECT * FROM categories
        WHERE type = :type
          AND (isDeleted = 0 OR isDeleted IS NULL)
          AND ((systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS'))
           OR  (systemCategoryKey IS NULL AND userId = :userId AND :userId > 0))
        ORDER BY name ASC
    """)
    fun getCategoriesByType(type: String, userId: Long): Flow<List<CategoryEntity>>

    @Query("""
        SELECT * FROM categories
        WHERE systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS')
          AND (isDeleted = 0 OR isDeleted IS NULL)
        ORDER BY name ASC
    """)
    fun getSystemCategoriesOnly(): Flow<List<CategoryEntity>>

    @Query("""
        SELECT * FROM categories
        WHERE type = :type
          AND systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS')
          AND (isDeleted = 0 OR isDeleted IS NULL)
        ORDER BY name ASC
    """)
    fun getSystemCategoriesByType(type: String): Flow<List<CategoryEntity>>

    @Query("""
        SELECT * FROM categories
        WHERE name = :name AND type = :type
          AND (isDeleted = 0 OR isDeleted IS NULL)
          AND ((systemCategoryKey IS NULL AND userId = :userId AND :userId > 0)
           OR  (systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS')))
        ORDER BY (CASE WHEN (systemCategoryKey IS NULL AND userId = :userId AND :userId > 0) THEN 0 ELSE 1 END) ASC, categoryId ASC
        LIMIT 1
    """)
    suspend fun getCategoryByNameAndType(name: String, type: String, userId: Long): CategoryEntity?

    @Query("""
        SELECT * FROM categories
        WHERE name = :name
          AND type = :type
          AND userId = :userId
          AND :userId > 0
          AND systemCategoryKey IS NULL
          AND (isDeleted = 0 OR isDeleted IS NULL)
          AND (firestoreId IS NULL OR firestoreId = '' OR firestoreId = :remoteFirestoreId)
    """)
    suspend fun getCustomCategoriesByNameAndType(
        name: String,
        type: String,
        userId: Long,
        remoteFirestoreId: String
    ): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE systemCategoryKey = :systemCategoryKey LIMIT 1")
    suspend fun getCategoryBySystemKey(systemCategoryKey: String): CategoryEntity?

    @Query("""
        SELECT * FROM categories
        WHERE firestoreId = :firestoreId
          AND ((systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS'))
           OR  (systemCategoryKey IS NULL AND userId = :userId AND :userId > 0))
        LIMIT 1
    """)
    suspend fun getCategoryByFirestoreId(firestoreId: String, userId: Long): CategoryEntity?

    @Query("""
        SELECT * FROM categories
        WHERE categoryId = :categoryId
          AND ((systemCategoryKey IN ('SYSTEM_FOOD', 'SYSTEM_TRANSPORT', 'SYSTEM_ENTERTAINMENT', 'SYSTEM_SHOPPING', 'SYSTEM_BILLS', 'SYSTEM_OTHERS'))
           OR  (systemCategoryKey IS NULL AND userId = :userId AND :userId > 0))
        LIMIT 1
    """)
    suspend fun getCategoryById(categoryId: Long, userId: Long): CategoryEntity?

    // Cloud Synchronization Queries
    @Query("""
        SELECT * FROM categories
        WHERE userId = :userId
          AND systemCategoryKey IS NULL
          AND isSystem = 0
          AND (syncStatus = 'PENDING' OR firestoreId = '' OR firestoreId IS NULL)
    """)
    suspend fun getPendingCategories(userId: Long): List<CategoryEntity>

    @Query("""
        UPDATE categories
        SET syncStatus = 'SYNCED',
            firestoreId = :firestoreId
        WHERE categoryId = :categoryId
          AND updatedAt = :syncTime
    """)
    suspend fun markCategorySynced(categoryId: Long, firestoreId: String, syncTime: Long): Int

    @Query("UPDATE categories SET syncStatus = :syncStatus WHERE categoryId = :categoryId")
    suspend fun updateCategorySyncStatus(categoryId: Long, syncStatus: String)

    @Query("UPDATE categories SET firestoreId = :firestoreId WHERE categoryId = :categoryId AND (firestoreId = '' OR firestoreId IS NULL)")
    suspend fun updateFirestoreIdIfBlank(categoryId: Long, firestoreId: String): Int
}
