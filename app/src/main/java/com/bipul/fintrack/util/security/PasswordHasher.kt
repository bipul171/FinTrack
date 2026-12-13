package com.bipul.fintrack.util.security

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordHasher {

    const val PRODUCTION_ITERATIONS = 600_000
    const val TEST_ITERATIONS = 10_000

    @Volatile
    var defaultIterations: Int = PRODUCTION_ITERATIONS

    @Volatile
    var dispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default

    fun resetToProductionDefaults() {
        defaultIterations = PRODUCTION_ITERATIONS
        dispatcher = Dispatchers.Default
    }

    private const val KEY_LENGTH = 256
    private const val SALT_LENGTH = 16

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val FORMAT = "pbkdf2"

    suspend fun hash(
        password: String,
        iterations: Int = defaultIterations
    ): String = withContext(dispatcher) {
        require(password.isNotEmpty()) {
            "Password cannot be empty"
        }

        val salt = ByteArray(SALT_LENGTH)
        SecureRandom().nextBytes(salt)

        val hash = deriveHash(password, salt, iterations)

        listOf(
            FORMAT,
            iterations.toString(),
            Base64.getEncoder().encodeToString(salt),
            Base64.getEncoder().encodeToString(hash)
        ).joinToString(":")
    }

    suspend fun verify(password: String, storedHash: String): Boolean = withContext(dispatcher) {
        try {
            if (storedHash.startsWith("$FORMAT:")) {
                verifyPbkdf2(password, storedHash)
            } else {
                verifyLegacySha256(password, storedHash)
            }
        } catch (e: Exception) {
            false
        }
    }

    fun needsUpgrade(storedHash: String): Boolean {
        return !storedHash.startsWith("$FORMAT:")
    }

    private fun verifyPbkdf2(
        password: String,
        storedHash: String
    ): Boolean {
        val parts = storedHash.split(":")

        if (parts.size != 4 || parts[0] != FORMAT) {
            return false
        }

        val iterations = parts[1].toInt()
        if (iterations !in 1..2_000_000) return false

        val salt = Base64.getDecoder().decode(parts[2])
        val expectedHash = Base64.getDecoder().decode(parts[3])

        if (salt.size != SALT_LENGTH ||
            expectedHash.size != KEY_LENGTH / 8
        ) return false

        val actualHash = deriveHash(password, salt, iterations)

        return MessageDigest.isEqual(expectedHash, actualHash)
    }

    private fun verifyLegacySha256(
        password: String,
        storedHash: String
    ): Boolean {
        val bytes = MessageDigest
            .getInstance("SHA-256")
            .digest(password.toByteArray(Charsets.UTF_8))

        val legacyHash = bytes.joinToString("") {
            "%02x".format(it)
        }

        return MessageDigest.isEqual(
            legacyHash.toByteArray(Charsets.UTF_8),
            storedHash.toByteArray(Charsets.UTF_8)
        )
    }

    private fun deriveHash(
        password: String,
        salt: ByteArray,
        iterations: Int = defaultIterations
    ): ByteArray {
        val spec = PBEKeySpec(
            password.toCharArray(),
            salt,
            iterations,
            KEY_LENGTH
        )

        return try {
            SecretKeyFactory
                .getInstance(ALGORITHM)
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }
}
