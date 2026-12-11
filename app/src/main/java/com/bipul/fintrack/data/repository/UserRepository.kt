package com.bipul.fintrack.data.repository

import com.bipul.fintrack.data.local.dao.UserDao
import com.bipul.fintrack.data.local.entity.UserEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class UserRepository @Inject constructor(
    private val userDao: UserDao
) {

    suspend fun insertUser(user: UserEntity): Long =
        userDao.insertUser(user)

    suspend fun getUserByUsername(
        username: String
    ): UserEntity? =
        userDao.getUserByUsername(username)

    suspend fun getUserByEmail(
        email: String
    ): UserEntity? =
        userDao.getUserByEmail(email)

    suspend fun usernameExists(username: String): Boolean =
        userDao.usernameExists(username)

    suspend fun emailExists(email: String): Boolean =
        userDao.emailExists(email)

    suspend fun getUserById(userId: Long): UserEntity? =
        userDao.getUserById(userId)

    fun observeUserById(userId: Long): Flow<UserEntity?> =
        userDao.observeUserById(userId)

    suspend fun findUserByUsernameAndEmail(
        username: String,
        email: String
    ): UserEntity? =
        userDao.findUserByUsernameAndEmail(username, email)

    suspend fun updatePassword(
        userId: Long,
        passwordHash: String
    ) {
        userDao.updatePassword(userId, passwordHash)
    }

    suspend fun updateUser(user: UserEntity): Int =
        userDao.updateUser(user)

    suspend fun getUserByFirebaseUid(firebaseUid: String): UserEntity? =
        userDao.getUserByFirebaseUid(firebaseUid)

    suspend fun updateFirebaseUid(userId: Long, firebaseUid: String): Int =
        userDao.updateFirebaseUid(userId, firebaseUid)

    suspend fun updateProfilePhoto(
        userId: Long,
        path: String?,
        updatedAt: Long = System.currentTimeMillis()
    ): Int =
        userDao.updateProfilePhoto(userId, path, updatedAt)
}
