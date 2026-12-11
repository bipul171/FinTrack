package com.bipul.fintrack.screens.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.database.FinTrackDatabase
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.repository.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CategoryViewModel @Inject constructor(
    private val repository: CategoryRepository,
    private val budgetDao: BudgetDao,
    private val sessionManager: SessionManager,
    private val database: FinTrackDatabase
) : ViewModel() {

    val categories: Flow<List<CategoryEntity>> =
        repository.getAllCategories()

    fun addCategory(
        name: String,
        type: String,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val normalizedName = name.trim()
            if (normalizedName.isEmpty()) {
                onResult?.invoke(false, "Category name cannot be empty")
                return@launch
            }

            val activeUserId = sessionManager.getUserId()
            if (activeUserId <= 0L) {
                onResult?.invoke(false, "User session not found")
                return@launch
            }

            // Case-insensitive duplicate check for active user's custom categories
            val existingCategories = repository.getAllCategoriesOnce()
            val isDuplicate = existingCategories.any {
                it.systemCategoryKey == null &&
                        it.userId == activeUserId &&
                        it.name.equals(normalizedName, ignoreCase = true) &&
                        it.type.equals(type, ignoreCase = true)
            }

            if (isDuplicate) {
                onResult?.invoke(false, "A category named '$normalizedName' already exists")
                return@launch
            }

            val category = CategoryEntity(
                name = normalizedName,
                type = type
            )

            runCatching {
                repository.insertCategory(category)
            }.onSuccess {
                onResult?.invoke(true, "Category added successfully")
            }.onFailure { e ->
                onResult?.invoke(false, e.localizedMessage ?: "Failed to add category")
            }
        }
    }

    fun deleteCategory(
        category: CategoryEntity,
        onBlockedByBudget: (() -> Unit)? = null,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            val activeUserId = sessionManager.getUserId()
            if (activeUserId <= 0L) return@launch

            // Reject system categories
            if (category.systemCategoryKey != null) return@launch

            var deleted = false
            database.withTransaction {
                val hasActiveBudget = budgetDao.getAllBudgetsOnce(activeUserId)
                    .any { it.categoryId == category.categoryId }

                if (hasActiveBudget) {
                    onBlockedByBudget?.invoke()
                    return@withTransaction
                }

                val affectedRows = repository.deleteCategory(category)
                if (affectedRows > 0) {
                    deleted = true
                }
            }

            if (deleted) {
                onSuccess?.invoke()
            }
        }
    }

    fun findOrCreateCategory(
        name: String,
        type: String,
        onResult: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val normalizedName = name.trim()
            if (normalizedName.isEmpty()) return@launch

            val activeUserId = sessionManager.getUserId()
            if (activeUserId <= 0L) return@launch

            val existingCategory = repository
                .getAllCategoriesOnce()
                .firstOrNull {
                    it.name.equals(normalizedName, ignoreCase = true) &&
                            it.type.equals(type, ignoreCase = true)
                }

            val categoryId = if (existingCategory != null) {
                existingCategory.categoryId
            } else {
                repository.insertCategory(
                    CategoryEntity(
                        name = normalizedName,
                        type = type
                    )
                )
            }

            onResult(categoryId)
        }
    }
}
