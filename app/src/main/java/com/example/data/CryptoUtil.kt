package com.example.data

import java.security.MessageDigest
import java.security.SecureRandom

object CryptoUtil {
    private val rng = SecureRandom()

    fun randomSaltHex(bytes: Int = 16): String {
        val buffer = ByteArray(bytes)
        rng.nextBytes(buffer)
        return buffer.joinToString("") { "%02x".format(it) }
    }

    fun hashPassword(salt: String, password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$password".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(salt: String, password: String, expectedHash: String): Boolean {
        val actual = hashPassword(salt, password)
        return MessageDigest.isEqual(actual.toByteArray(), expectedHash.toByteArray())
    }
}
