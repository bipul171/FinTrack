package com.bipul.fintrack.util.security

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {

    @org.junit.Before
    fun setUp() {
        PasswordHasher.resetToProductionDefaults()
    }

    @org.junit.After
    fun tearDown() {
        PasswordHasher.resetToProductionDefaults()
    }

    @Test
    fun hashAndVerify_correctPassword_returnsTrue() = runBlocking {
        val password = "MySecurePassword123!"
        val hash = PasswordHasher.hash(password)

        assertTrue(hash.startsWith("pbkdf2:600000:"))
        assertTrue(PasswordHasher.verify(password, hash))
    }

    @Test
    fun hash_customTestIterations_encodesIterationInFormatAndVerifies() = runBlocking {
        val password = "MySecurePassword123!"
        val hash = PasswordHasher.hash(password, iterations = PasswordHasher.TEST_ITERATIONS)

        assertTrue(hash.startsWith("pbkdf2:10000:"))
        assertTrue(PasswordHasher.verify(password, hash))
    }

    @Test
    fun hashAndVerify_wrongPassword_returnsFalse() = runBlocking {
        val password = "MySecurePassword123!"
        val hash = PasswordHasher.hash(password)

        assertFalse(PasswordHasher.verify("WrongPassword456!", hash))
    }

    @Test
    fun hash_uniqueSalts_generatesDifferentHashesForSamePassword() = runBlocking {
        val password = "SamePassword123!"
        val hash1 = PasswordHasher.hash(password)
        val hash2 = PasswordHasher.hash(password)

        assertNotEquals(hash1, hash2)
        assertTrue(PasswordHasher.verify(password, hash1))
        assertTrue(PasswordHasher.verify(password, hash2))
    }

    @Test
    fun needsUpgrade_legacyHash_returnsTrue() {
        val legacySha256Hash = "5e884898da28047151d0e56f8dc6292773603d0d6aabbdd62a11ef721d1542d8"
        assertTrue(PasswordHasher.needsUpgrade(legacySha256Hash))
    }
}
