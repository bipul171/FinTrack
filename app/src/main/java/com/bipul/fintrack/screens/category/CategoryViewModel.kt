package com.bipul.fintrack.screens.category

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.dao.TransactionDao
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
    private val transactionDao: TransactionDao,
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

    fun updateCategory(
        category: CategoryEntity,
        newName: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val normalizedName = newName.trim()
            if (normalizedName.isEmpty()) {
                onResult(false, "Category name cannot be empty")
                return@launch
            }

            val activeUserId = sessionManager.getUserId()
            if (activeUserId <= 0L) {
                onResult(false, "User session not found")
                return@launch
            }

            if (category.systemCategoryKey != null || category.isSystem) {
                onResult(false, "System categories cannot be edited")
                return@launch
            }

            // Preserve original category type (type changes are disallowed)
            val preservedType = category.type

            // Case-insensitive duplicate check excluding current category
            val existingCategories = repository.getAllCategoriesOnce()
            val isDuplicate = existingCategories.any {
                it.categoryId != category.categoryId &&
                        it.systemCategoryKey == null &&
                        it.userId == activeUserId &&
                        it.name.equals(normalizedName, ignoreCase = true) &&
                        it.type.equals(preservedType, ignoreCase = true)
            }

            if (isDuplicate) {
                onResult(false, "A category named '$normalizedName' already exists")
                return@launch
            }

            val updatedCategory = category.copy(
                name = normalizedName,
                type = preservedType
            )

            runCatching {
                repository.updateCategory(updatedCategory)
            }.onSuccess { rows ->
                if (rows > 0) {
                    onResult(true, "Category updated successfully")
                } else {
                    onResult(false, "Failed to update category")
                }
            }.onFailure { e ->
                onResult(false, e.localizedMessage ?: "Failed to update category")
            }
        }
    }

    fun deleteCategory(
        category: CategoryEntity,
        onBlockedByBudget: (() -> Unit)? = null,
        onBlockedByTransactions: (() -> Unit)? = null,
        onError: ((String) -> Unit)? = null,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            val activeUserId = sessionManager.getUserId()
            if (activeUserId <= 0L) {
                onError?.invoke("User session not found")
                return@launch
            }

            // Reject system categories
            if (category.systemCategoryKey != null || category.isSystem) {
                onError?.invoke("System categories cannot be deleted")
                return@launch
            }

            var isBlockedByTx = false
            var isBlockedByBudget = false
            var deleted = false
            var errorMessage: String? = null

            runCatching {
                database.withTransaction {
                    val hasActiveTransactions = transactionDao.hasActiveTransactionsForCategory(category.categoryId, activeUserId)
                    if (hasActiveTransactions) {
                        isBlockedByTx = true
                        return@withTransaction
                    }

                    val hasActiveBudget = budgetDao.getAllBudgetsOnce(activeUserId)
                        .any { it.categoryId == category.categoryId && !it.isDeleted && it.amount > 0.0 }

                    if (hasActiveBudget) {
                        isBlockedByBudget = true
                        return@withTransaction
                    }

                    val affectedRows = repository.deleteCategory(category)
                    if (affectedRows > 0) {
                        deleted = true
                    } else {
                        errorMessage = "Category could not be deleted"
                    }
                }
            }.onFailure { e ->
                Log.e("CategoryViewModel", "Failed to delete category '${category.name}'", e)
                errorMessage = e.localizedMessage ?: "Failed to delete category"
            }

            if (errorMessage != null) {
                onError?.invoke(errorMessage)
            } else if (isBlockedByTx) {
                onBlockedByTransactions?.invoke() ?: onError?.invoke("Cannot delete category with active transactions")
            } else if (isBlockedByBudget) {
                onBlockedByBudget?.invoke()
            } else if (deleted) {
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
