package com.bipul.fintrack.util.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class BackupEncryptorTest {

    private fun getPassword() = "MySecretBackupPassword123!".toCharArray()
    private fun getWrongPassword() = "WrongBackupPassword456!".toCharArray()

    private val sampleJson = """
        {
            "backupVersion": 1,
            "appVersion": "1.0",
            "userMetadata": {"fullName":"Test User","username":"testuser","email":"test@example.com"},
            "categories": [],
            "transactions": [{"transactionId":1,"amount":150.0,"transactionType":"Expense","date":1700000000000,"note":"Grocery","categoryId":2,"userId":1}],
            "budgets": []
        }
    """.trimIndent()

    @Test
    fun benchmarkPbkdf2Iterations() {
        val password = "BenchmarkPassword123!".toCharArray()
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)

        val iterationsList = listOf(10_000, 50_000, 100_000)
        println("=== PBKDF2 Iteration Count Benchmark ===")
        for (iterations in iterationsList) {
            val start = System.currentTimeMillis()
            val spec = PBEKeySpec(password, salt, iterations, 256)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
            spec.clearPassword()
            val elapsed = System.currentTimeMillis() - start
            println("PBKDF2 $iterations iterations: $elapsed ms")
            assertTrue("Derivation took finite time", elapsed >= 0)
        }
    }

    @Test
    fun encryptAndDecrypt_productionV2Format_succeedsWith600kIterations() {
        val encrypted = BackupEncryptor.encrypt(sampleJson, getPassword())
        assertNotNull(encrypted)
        assertTrue(encrypted.size > 44)

        val decrypted = BackupEncryptor.decrypt(encrypted, getPassword())
        assertEquals(sampleJson, decrypted)
    }

    @Test
    fun encryptAndDecrypt_testIterationsOverride_succeeds() {
        val testIterations = BackupEncryptor.TEST_ITERATIONS_V2
        val encrypted = BackupEncryptor.encryptForTest(sampleJson, getPassword(), iterations = testIterations)
        assertNotNull(encrypted)

        val decrypted = BackupEncryptor.decryptForTest(encrypted, getPassword(), iterations = testIterations)
        assertEquals(sampleJson, decrypted)
    }

    @Test
    fun decrypt_legacyVersion1_backwardCompatibilityPreserved() {
        val legacyEncrypted = BackupEncryptor.encryptLegacyV1(sampleJson, getPassword())
        assertNotNull(legacyEncrypted)

        val decrypted = BackupEncryptor.decrypt(legacyEncrypted, getPassword())
        assertEquals(sampleJson, decrypted)
    }

    @Test(expected = SecurityException::class)
    fun decrypt_wrongPassword_throwsSecurityException() {
        val encrypted = BackupEncryptor.encrypt(sampleJson, getPassword())
        BackupEncryptor.decrypt(encrypted, getWrongPassword())
    }

    @Test(expected = IllegalArgumentException::class)
    fun decrypt_corruptedHeader_throwsIllegalArgumentException() {
        val encrypted = BackupEncryptor.encrypt(sampleJson, getPassword())
        encrypted[0] = (encrypted[0] + 1).toByte()
        BackupEncryptor.decrypt(encrypted, getPassword())
    }

    @Test(expected = SecurityException::class)
    fun decrypt_corruptedCiphertext_throwsSecurityException() {
        val encrypted = BackupEncryptor.encrypt(sampleJson, getPassword())
        encrypted[encrypted.size - 1] = (encrypted[encrypted.size - 1] + 1).toByte()
        BackupEncryptor.decrypt(encrypted, getPassword())
    }

    @Test(expected = IllegalArgumentException::class)
    fun decrypt_fileTooSmall_throwsIllegalArgumentException() {
        val smallBytes = ByteArray(10)
        BackupEncryptor.decrypt(smallBytes, getPassword())
    }
}
