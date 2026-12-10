package com.vaultx.app.crypto

import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Wraps the vault data key (DEK) with a key derived from the user's PIN/password.
 * The password itself is never stored: a wrong password simply fails GCM authentication.
 */
object CredentialCrypto {
    const val DEFAULT_ITERATIONS = 150_000
    const val SALT_BYTES = 16
    private val AAD = "vaultx:dek:v1".toByteArray()

    class Wrapped(val salt: ByteArray, val iterations: Int, val blob: ByteArray)

    fun deriveKey(secret: CharArray, salt: ByteArray, iterations: Int): SecretKey {
        val spec = PBEKeySpec(secret, salt, iterations, Aes.KEY_BYTES * 8)
        try {
            val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            try {
                return SecretKeySpec(raw.copyOf(), "AES")
            } finally {
                raw.fill(0)
            }
        } finally {
            spec.clearPassword()
        }
    }

    fun wrap(dek: ByteArray, secret: CharArray, iterations: Int = DEFAULT_ITERATIONS): Wrapped {
        val salt = Aes.randomBytes(SALT_BYTES)
        val kek = deriveKey(secret, salt, iterations)
        return Wrapped(salt, iterations, Aes.seal(kek, dek, AAD))
    }

    /** @throws javax.crypto.AEADBadTagException when the secret is wrong. */
    fun unwrap(wrapped: Wrapped, secret: CharArray): ByteArray {
        val kek = deriveKey(secret, wrapped.salt, wrapped.iterations)
        return Aes.open(kek, wrapped.blob, AAD)
    }
}
