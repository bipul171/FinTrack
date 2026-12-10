package com.bipul.fintrack.data.local.database

import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.entity.CategoryEntity
import javax.inject.Inject

class CategorySeeder @Inject constructor(
    private val categoryDao: CategoryDao
) {

    suspend fun seedDefaultCategories() {
        for ((key, nameAndType) in CategoryEntity.CANONICAL_SYSTEM_CATEGORIES) {
            val existingCategory = categoryDao.getCategoryBySystemKey(key)
            if (existingCategory == null) {
                val defaultCat = CategoryEntity(
                    name = nameAndType.first,
                    type = nameAndType.second,
                    systemCategoryKey = key,
                    isSystem = true,
                    userId = null
                )
                categoryDao.insertCategoryIgnore(defaultCat)
            }
        }
    }
}
