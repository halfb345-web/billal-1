package com.vaultx.app.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** Hardware-backed keys in Android Keystore. Key material never leaves the secure hardware. */
object KeystoreKeys {
    private const val PROVIDER = "AndroidKeyStore"
    private const val DEVICE_ALIAS = "vaultx_device_v1"
    private const val BIO_ALIAS = "vaultx_bio_v1"

    private fun store(): KeyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }

    /** Binds wrapped keys to this device, so copied app data cannot be brute-forced elsewhere. */
    fun deviceKey(): SecretKey =
        store().getKey(DEVICE_ALIAS, null) as SecretKey? ?: generate(DEVICE_ALIAS, requireBiometric = false)

    fun newBiometricKey(): SecretKey {
        deleteBiometricKey()
        return generate(BIO_ALIAS, requireBiometric = true)
    }

    fun biometricKey(): SecretKey? = store().getKey(BIO_ALIAS, null) as SecretKey?

    fun deleteBiometricKey() {
        val ks = store()
        if (ks.containsAlias(BIO_ALIAS)) ks.deleteEntry(BIO_ALIAS)
    }

    fun deleteAll() {
        val ks = store()
        listOf(DEVICE_ALIAS, BIO_ALIAS).filter(ks::containsAlias).forEach(ks::deleteEntry)
    }

    private fun generate(alias: String, requireBiometric: Boolean): SecretKey {
        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
        if (requireBiometric) {
            builder.setUserAuthenticationRequired(true)
            builder.setInvalidatedByBiometricEnrollment(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
            }
        }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
            .apply { init(builder.build()) }
            .generateKey()
    }
}
