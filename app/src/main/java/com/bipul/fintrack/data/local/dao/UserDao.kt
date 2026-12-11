package com.bipul.fintrack.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.bipul.fintrack.data.local.entity.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {

    @Insert
    suspend fun insertUser(user: UserEntity): Long

    @Update
    suspend fun updateUser(user: UserEntity): Int

    // Get user by username
    @Query("""
        SELECT * FROM users
        WHERE username = :username
        LIMIT 1
    """)
    suspend fun getUserByUsername(
        username: String
    ): UserEntity?

    // Get user by email
    @Query("""
        SELECT * FROM users
        WHERE email = :email
        LIMIT 1
    """)
    suspend fun getUserByEmail(
        email: String
    ): UserEntity?

    // Check username availability
    @Query("""
        SELECT EXISTS(
            SELECT 1 FROM users
            WHERE username = :username
        )
    """)
    suspend fun usernameExists(username: String): Boolean

    // Check email availability
    @Query("""
        SELECT EXISTS(
            SELECT 1 FROM users
            WHERE email = :email
        )
    """)
    suspend fun emailExists(email: String): Boolean

    // Get user by ID
    @Query("""
        SELECT * FROM users
        WHERE userId = :userId
        LIMIT 1
    """)
    suspend fun getUserById(userId: Long): UserEntity?

    // Observe user by ID reactively
    @Query("""
        SELECT * FROM users
        WHERE userId = :userId
        LIMIT 1
    """)
    fun observeUserById(userId: Long): Flow<UserEntity?>

    // Verify username and email belong to the same account
    @Query("""
        SELECT * FROM users
        WHERE username = :username
        AND email = :email
        LIMIT 1
    """)
    suspend fun findUserByUsernameAndEmail(
        username: String,
        email: String
    ): UserEntity?

    // Update password
    @Query("""
        UPDATE users
        SET passwordHash = :passwordHash
        WHERE userId = :userId
    """)
    suspend fun updatePassword(
        userId: Long,
        passwordHash: String
    )

    // Get user by Firebase UID
    @Query("""
        SELECT * FROM users
        WHERE firebaseUid = :firebaseUid
        LIMIT 1
    """)
    suspend fun getUserByFirebaseUid(
        firebaseUid: String
    ): UserEntity?

    // Update Firebase UID
    @Query("""
        UPDATE users
        SET firebaseUid = :firebaseUid
        WHERE userId = :userId
    """)
    suspend fun updateFirebaseUid(
        userId: Long,
        firebaseUid: String
    ): Int

    // Update profile photo path
    @Query("""
        UPDATE users
        SET profileImagePath = :path,
            updatedAt = :updatedAt
        WHERE userId = :userId
    """)
    suspend fun updateProfilePhoto(
        userId: Long,
        path: String?,
        updatedAt: Long = System.currentTimeMillis()
    ): Int
}
