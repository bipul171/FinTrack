package com.bipul.fintrack.data.repository

import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.session.SessionManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
open class CategoryRepository @Inject constructor(
    private val categoryDao: CategoryDao,
    private val sessionManager: SessionManager
) {

    open fun getAllCategories(): Flow<List<CategoryEntity>> {
        return sessionManager.userId.flatMapLatest { userId ->
            if (userId > 0L) {
                categoryDao.getAllCategories(userId)
            } else {
                categoryDao.getSystemCategoriesOnly()
            }
        }
    }

    open fun getCategoriesByType(type: String): Flow<List<CategoryEntity>> {
        return sessionManager.userId.flatMapLatest { userId ->
            if (userId > 0L) {
                categoryDao.getCategoriesByType(type, userId)
            } else {
                categoryDao.getSystemCategoriesByType(type)
            }
        }
    }

    open suspend fun insertCategory(category: CategoryEntity): Long {
        val activeUserId = sessionManager.getUserId()
        if (activeUserId <= 0L) {
            throw SecurityException("User session not found")
        }

        val customCategory = category.copy(
            systemCategoryKey = null,
            isSystem = false,
            userId = activeUserId
        )

        return categoryDao.insertCategory(customCategory)
    }

    open suspend fun updateCategory(category: CategoryEntity): Int {
        val activeUserId = sessionManager.getUserId()
        if (activeUserId <= 0L) {
            throw SecurityException("User session not found")
        }

        if (category.systemCategoryKey != null) {
            throw SecurityException("System categories cannot be modified")
        }

        return categoryDao.updateCustomCategory(
            categoryId = category.categoryId,
            userId = activeUserId,
            name = category.name,
            type = category.type
        )
    }

    open suspend fun deleteCategory(category: CategoryEntity): Int {
        val activeUserId = sessionManager.getUserId()
        if (activeUserId <= 0L) {
            throw SecurityException("User session not found")
        }

        if (category.systemCategoryKey != null || category.isSystem) {
            throw SecurityException("System categories cannot be deleted")
        }

        return categoryDao.softDeleteCustomCategory(category.categoryId, activeUserId)
    }

    open suspend fun getAllCategoriesOnce(): List<CategoryEntity> {
        val activeUserId = sessionManager.getUserId()
        return if (activeUserId > 0L) {
            categoryDao.getAllCategories(activeUserId).first()
        } else {
            categoryDao.getSystemCategoriesOnly().first()
        }
    }
}
