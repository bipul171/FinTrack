package com.bipul.fintrack.data.remote.firestore.model

data class UserProfileDto(
    val firebaseUid: String = "",
    val fullName: String = "",
    val username: String = "",
    val email: String = "",
    val profileImagePath: String? = null,
    val updatedAt: Long = 0L
)
