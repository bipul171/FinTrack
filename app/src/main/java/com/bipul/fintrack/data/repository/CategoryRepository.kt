package com.bipul.fintrack.data.repository

import android.content.Context
import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.sync.SyncWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class CategoryRepository @Inject constructor(
    private val categoryDao: CategoryDao,
    private val sessionManager: SessionManager,
    private val firebaseAuthRepository: FirebaseAuthRepository,
    @ApplicationContext private val appContext: Context
) {

    private fun triggerSync() {
        firebaseAuthRepository.currentFirebaseUid?.let { uid ->
            if (uid.isNotBlank()) {
                runCatching { SyncWorker.scheduleSync(appContext, uid) }
            }
        }
    }

    fun getAllCategories(): Flow<List<CategoryEntity>> {
        return sessionManager.userId.flatMapLatest { userId ->
            if (userId > 0L) {
                categoryDao.getAllCategories(userId)
            } else {
                categoryDao.getSystemCategoriesOnly()
            }
        }
    }

    fun getCategoriesByType(type: String): Flow<List<CategoryEntity>> {
        return sessionManager.userId.flatMapLatest { userId ->
            if (userId > 0L) {
                categoryDao.getCategoriesByType(type, userId)
            } else {
                categoryDao.getSystemCategoriesByType(type)
            }
        }
    }

    suspend fun insertCategory(category: CategoryEntity): Long {
        val activeUserId = sessionManager.getUserId()
        if (activeUserId <= 0L) {
            throw SecurityException("User session not found")
        }

        val customCategory = category.copy(
            systemCategoryKey = null,
            isSystem = false,
            userId = activeUserId,
            isDeleted = false,
            syncStatus = "PENDING",
            updatedAt = System.currentTimeMillis()
        )

        val id = categoryDao.insertCategory(customCategory)
        triggerSync()
        return id
    }

    suspend fun updateCategory(category: CategoryEntity): Int {
        val activeUserId = sessionManager.getUserId()
        if (activeUserId <= 0L) {
            throw SecurityException("User session not found")
        }

        if (category.systemCategoryKey != null) {
            throw SecurityException("System categories cannot be modified")
        }

        val rows = categoryDao.updateCustomCategory(
            categoryId = category.categoryId,
            userId = activeUserId,
            name = category.name,
            type = category.type,
            updateTime = System.currentTimeMillis()
        )
        triggerSync()
        return rows
    }

    suspend fun deleteCategory(category: CategoryEntity): Int {
        val activeUserId = sessionManager.getUserId()
        if (activeUserId <= 0L) {
            throw SecurityException("User session not found")
        }

        if (category.systemCategoryKey != null) {
            throw SecurityException("System categories cannot be deleted")
        }

        val rows = categoryDao.softDeleteCustomCategory(
            categoryId = category.categoryId,
            userId = activeUserId,
            updateTime = System.currentTimeMillis()
        )
        triggerSync()
        return rows
    }

    suspend fun getAllCategoriesOnce(): List<CategoryEntity> {
        val activeUserId = sessionManager.getUserId()
        return if (activeUserId > 0L) {
            categoryDao.getAllCategories(activeUserId).first()
        } else {
            categoryDao.getSystemCategoriesOnly().first()
        }
    }
}
