package com.vaultx.app.crypto

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** AES-GCM helpers for small blobs (keys, metadata). Output = IV(12) || ciphertext || tag(16). */
object Aes {
    const val KEY_BYTES = 32
    const val IV_BYTES = 12
    const val TAG_BITS = 128
    const val TAG_BYTES = TAG_BITS / 8
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private val random = SecureRandom()

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { random.nextBytes(it) }

    /** Fresh random IV per call. Keystore keys must let the keystore pick the IV itself. */
    fun seal(key: SecretKey, plain: ByteArray, aad: ByteArray? = null): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        if (key is SecretKeySpec) {
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, randomBytes(IV_BYTES)))
        } else {
            cipher.init(Cipher.ENCRYPT_MODE, key)
        }
        aad?.let(cipher::updateAAD)
        val iv = cipher.iv
        check(iv.size == IV_BYTES) { "Unexpected IV size" }
        return iv + cipher.doFinal(plain)
    }

    fun open(key: SecretKey, blob: ByteArray, aad: ByteArray? = null): ByteArray {
        require(blob.size >= IV_BYTES + TAG_BYTES) { "Blob too short" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, blob, 0, IV_BYTES))
        aad?.let(cipher::updateAAD)
        return cipher.doFinal(blob, IV_BYTES, blob.size - IV_BYTES)
    }
}
