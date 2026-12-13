package com.bipul.fintrack.data.remote.firestore.model

data class CategoryDto(
    val firestoreId: String? = null,
    val name: String = "",
    val type: String = "",
    val isSystem: Boolean = true,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false
)
