package com.bipul.fintrack.util.backup

import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupEncryptor {

    const val PRODUCTION_ITERATIONS_V2 = 600_000
    const val TEST_ITERATIONS_V2 = 10_000

    // Version 1 (Legacy): FINTRACK_BACKUP1, 100_000 iterations
    private val HEADER_V1 = "FINTRACK_BACKUP1".toByteArray(Charsets.UTF_8) // 16 bytes
    private const val ITERATIONS_V1 = 100_000

    // Version 2 (Current Default): FINTRACK_BACKUP2, 600_000 iterations (OWASP Standard)
    private val HEADER_V2 = "FINTRACK_BACKUP2".toByteArray(Charsets.UTF_8) // 16 bytes
    private const val ITERATIONS_V2 = PRODUCTION_ITERATIONS_V2

    private const val SALT_LENGTH = 16
    private const val IV_LENGTH = 12
    private const val GCM_TAG_LENGTH = 128
    private const val KEY_LENGTH = 256

    private const val KEY_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val CIPHER_ALGORITHM = "AES/GCM/NoPadding"

    fun encrypt(jsonPayload: String, password: CharArray): ByteArray {
        return encryptInternal(jsonPayload, password, ITERATIONS_V2)
    }

    fun decrypt(encryptedBytes: ByteArray, password: CharArray): String {
        return decryptInternal(encryptedBytes, password, iterationsOverride = null)
    }

    // Isolated test helpers for verifying custom iteration counts in unit tests
    internal fun encryptForTest(
        jsonPayload: String,
        password: CharArray,
        iterations: Int
    ): ByteArray {
        return encryptInternal(jsonPayload, password, iterations)
    }

    internal fun decryptForTest(
        encryptedBytes: ByteArray,
        password: CharArray,
        iterations: Int
    ): String {
        return decryptInternal(encryptedBytes, password, iterationsOverride = iterations)
    }

    private fun encryptInternal(
        jsonPayload: String,
        password: CharArray,
        iterations: Int
    ): ByteArray {
        require(password.isNotEmpty()) { "Backup password cannot be empty" }
        require(jsonPayload.isNotEmpty()) { "Backup payload cannot be empty" }

        val random = SecureRandom()
        val salt = ByteArray(SALT_LENGTH)
        random.nextBytes(salt)

        val iv = ByteArray(IV_LENGTH)
        random.nextBytes(iv)

        val key = deriveKey(password, salt, iterations)

        val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
        cipher.init(Cipher.ENCRYPT_MODE, key, gcmSpec)
        cipher.updateAAD(HEADER_V2)

        val ciphertext = cipher.doFinal(jsonPayload.toByteArray(Charsets.UTF_8))

        val result = ByteArray(HEADER_V2.size + SALT_LENGTH + IV_LENGTH + ciphertext.size)
        System.arraycopy(HEADER_V2, 0, result, 0, HEADER_V2.size)
        System.arraycopy(salt, 0, result, HEADER_V2.size, SALT_LENGTH)
        System.arraycopy(iv, 0, result, HEADER_V2.size + SALT_LENGTH, IV_LENGTH)
        System.arraycopy(ciphertext, 0, result, HEADER_V2.size + SALT_LENGTH + IV_LENGTH, ciphertext.size)

        return result
    }

    private fun decryptInternal(
        encryptedBytes: ByteArray,
        password: CharArray,
        iterationsOverride: Int?
    ): String {
        require(password.isNotEmpty()) { "Backup password cannot be empty" }
        val headerSize = 16
        val minSize = headerSize + SALT_LENGTH + IV_LENGTH + 16
        if (encryptedBytes.size < minSize) {
            throw IllegalArgumentException("Invalid backup file: file size is too small")
        }

        // Determine Version & Parameters from Header Signature
        val (headerBytes, iterations) = when {
            matchHeader(encryptedBytes, HEADER_V2) -> HEADER_V2 to (iterationsOverride ?: ITERATIONS_V2)
            matchHeader(encryptedBytes, HEADER_V1) -> HEADER_V1 to (iterationsOverride ?: ITERATIONS_V1)
            else -> throw IllegalArgumentException("Invalid backup file: header signature mismatch or unsupported format")
        }

        val saltOffset = headerSize
        val salt = ByteArray(SALT_LENGTH)
        System.arraycopy(encryptedBytes, saltOffset, salt, 0, SALT_LENGTH)

        val ivOffset = saltOffset + SALT_LENGTH
        val iv = ByteArray(IV_LENGTH)
        System.arraycopy(encryptedBytes, ivOffset, iv, 0, IV_LENGTH)

        val cipherOffset = ivOffset + IV_LENGTH
        val cipherLength = encryptedBytes.size - cipherOffset
        val ciphertext = ByteArray(cipherLength)
        System.arraycopy(encryptedBytes, cipherOffset, ciphertext, 0, cipherLength)

        val key = deriveKey(password, salt, iterations)

        try {
            val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
            val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
            cipher.init(Cipher.DECRYPT_MODE, key, gcmSpec)
            cipher.updateAAD(headerBytes)

            val decryptedBytes = cipher.doFinal(ciphertext)
            return String(decryptedBytes, Charsets.UTF_8)
        } catch (e: GeneralSecurityException) {
            throw SecurityException("Decryption failed: Invalid backup password or corrupted file", e)
        }
    }

    // Helper method to create legacy FINTRACK_BACKUP1 files for testing compatibility
    internal fun encryptLegacyV1(jsonPayload: String, password: CharArray): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT_LENGTH)
        random.nextBytes(salt)
        val iv = ByteArray(IV_LENGTH)
        random.nextBytes(iv)

        val key = deriveKey(password, salt, ITERATIONS_V1)

        val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
        cipher.init(Cipher.ENCRYPT_MODE, key, gcmSpec)
        cipher.updateAAD(HEADER_V1)

        val ciphertext = cipher.doFinal(jsonPayload.toByteArray(Charsets.UTF_8))

        val result = ByteArray(HEADER_V1.size + SALT_LENGTH + IV_LENGTH + ciphertext.size)
        System.arraycopy(HEADER_V1, 0, result, 0, HEADER_V1.size)
        System.arraycopy(salt, 0, result, HEADER_V1.size, SALT_LENGTH)
        System.arraycopy(iv, 0, result, HEADER_V1.size + SALT_LENGTH, IV_LENGTH)
        System.arraycopy(ciphertext, 0, result, HEADER_V1.size + SALT_LENGTH + IV_LENGTH, ciphertext.size)

        return result
    }

    private fun matchHeader(data: ByteArray, header: ByteArray): Boolean {
        if (data.size < header.size) return false
        for (i in header.indices) {
            if (data[i] != header[i]) return false
        }
        return true
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        require(iterations in 10_000..2_000_000) { "Invalid PBKDF2 iteration count: $iterations" }
        val passwordCopy = password.clone()
        val spec = PBEKeySpec(passwordCopy, salt, iterations, KEY_LENGTH)
        try {
            val factory = SecretKeyFactory.getInstance(KEY_ALGORITHM)
            val keyBytes = factory.generateSecret(spec).encoded
            return SecretKeySpec(keyBytes, "AES")
        } finally {
            spec.clearPassword()
            passwordCopy.fill('\u0000')
        }
    }
}
