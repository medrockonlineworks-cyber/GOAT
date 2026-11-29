package com.example.auth

import android.util.Base64
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordSecurity {
    private const val PRIMARY_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val FALLBACK_ALGORITHM = "PBKDF2WithHmacSHA1"
    private const val ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val MIN_PASSWORD_LENGTH = 6
    private const val MAX_PASSWORD_LENGTH = 128

    /**
     * Normalizes a phone number by retaining only digits and an optional leading '+'
     * so formatting differences (spaces, dashes, parentheses) match consistently.
     */
    fun normalizePhone(rawPhone: String): String {
        val trimmed = rawPhone.trim()
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        return if (hasPlus && digits.isNotEmpty()) "+$digits" else digits
    }

    /**
     * Canonical digit-only form used when comparing login vs registered phone numbers,
     * allowing users to omit/include spaces or leading '+' seamlessly.
     */
    fun phoneMatchKey(rawPhone: String): String {
        return rawPhone.filter { it.isDigit() }
    }

    fun isValidPhone(rawPhone: String): Boolean {
        val digits = rawPhone.filter { it.isDigit() }
        return digits.length in 9..15
    }

    fun isValidPassword(rawPassword: String): Boolean {
        return rawPassword.length in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH
    }

    fun hashPassword(password: String): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val (algorithm, derived) = deriveKey(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS, null)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(derived, Base64.NO_WRAP)
        return "$algorithm:$ITERATIONS:$saltB64:$hashB64"
    }

    fun verifyPassword(password: String, storedRecord: String): Boolean {
        val parts = storedRecord.split(":")
        if (parts.size != 4) return false
        val algorithm = parts[0]
        val iterations = parts[1].toIntOrNull() ?: return false
        if (iterations < 10_000 || iterations > 500_000) return false
        val salt = runCatching { Base64.decode(parts[2], Base64.NO_WRAP) }.getOrNull() ?: return false
        val expectedHash = runCatching { Base64.decode(parts[3], Base64.NO_WRAP) }.getOrNull() ?: return false

        val (_, candidateHash) = deriveKey(
            passwordChars = password.toCharArray(),
            salt = salt,
            iterations = iterations,
            keyLengthBits = expectedHash.size * 8,
            preferredAlgorithm = algorithm,
        )
        return MessageDigest.isEqual(candidateHash, expectedHash)
    }

    private fun deriveKey(
        passwordChars: CharArray,
        salt: ByteArray,
        iterations: Int,
        keyLengthBits: Int,
        preferredAlgorithm: String?,
    ): Pair<String, ByteArray> {
        val spec = PBEKeySpec(passwordChars, salt, iterations, keyLengthBits)
        return try {
            val algo = preferredAlgorithm ?: PRIMARY_ALGORITHM
            val factory = try {
                SecretKeyFactory.getInstance(algo)
            } catch (_: NoSuchAlgorithmException) {
                SecretKeyFactory.getInstance(FALLBACK_ALGORITHM)
            }
            val effectiveAlgo = factory.algorithm
            effectiveAlgo to factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            passwordChars.fill('\u0000')
        }
    }
}
