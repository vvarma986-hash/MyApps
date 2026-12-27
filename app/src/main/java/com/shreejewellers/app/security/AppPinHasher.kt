package com.shreejewellers.app.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal data class AppPinCredential(
    val salt: ByteArray,
    val hash: ByteArray,
)

internal object AppPinHasher {
    private const val PIN_LENGTH = 6
    private const val SALT_BYTES = 16
    private const val HASH_BITS = 256
    private const val ITERATIONS = 310_000

    fun create(pin: CharArray): AppPinCredential {
        require(pin.size == PIN_LENGTH && pin.all(Char::isDigit)) {
            "App PIN must contain exactly six digits."
        }
        val salt = ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes)
        return AppPinCredential(salt, derive(pin, salt))
    }

    fun verify(pin: CharArray, salt: ByteArray, expectedHash: ByteArray): Boolean {
        if (pin.size != PIN_LENGTH || !pin.all(Char::isDigit)) return false
        val actualHash = derive(pin, salt)
        return try {
            MessageDigest.isEqual(expectedHash, actualHash)
        } finally {
            actualHash.fill(0)
        }
    }

    private fun derive(pin: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin, salt, ITERATIONS, HASH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
