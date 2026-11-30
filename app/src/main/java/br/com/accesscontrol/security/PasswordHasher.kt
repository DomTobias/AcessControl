package br.com.accesscontrol.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Senha local do app (ex.: "Rh"): guardada só como hash PBKDF2-HMAC-SHA256 com sal. */
object PasswordHasher {
    const val DEFAULT_ITERATIONS = 120_000

    data class Hash(val salt: ByteArray, val hash: ByteArray, val iterations: Int)

    fun hash(password: CharArray, iterations: Int = DEFAULT_ITERATIONS): Hash {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return Hash(salt, derive(password, salt, iterations), iterations)
    }

    fun verify(password: CharArray, stored: Hash): Boolean =
        MessageDigest.isEqual(derive(password, stored.salt, stored.iterations), stored.hash)

    private fun derive(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
