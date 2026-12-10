package com.vaultx.app.vault

import android.content.Context
import android.util.Base64
import androidx.core.content.edit

enum class CredentialType { PIN, PASSWORD }

/** Non-secret metadata only. Keys are stored wrapped; passwords are never stored. */
class VaultPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("vault_meta", Context.MODE_PRIVATE)

    val isSetUp: Boolean get() = prefs.contains(K_DEK)

    val credentialType: CredentialType
        get() = runCatching { CredentialType.valueOf(prefs.getString(K_TYPE, null)!!) }.getOrDefault(CredentialType.PIN)

    val salt: ByteArray get() = bytes(K_SALT)!!
    val iterations: Int get() = prefs.getInt(K_ITER, 0)
    val deviceWrappedDek: ByteArray get() = bytes(K_DEK)!!

    fun saveCredential(type: CredentialType, salt: ByteArray, iterations: Int, deviceWrappedDek: ByteArray) {
        prefs.edit(commit = true) {
            putString(K_TYPE, type.name)
            putString(K_SALT, encode(salt))
            putInt(K_ITER, iterations)
            putString(K_DEK, encode(deviceWrappedDek))
        }
    }

    var biometricBlob: ByteArray?
        get() = bytes(K_BIO)
        set(value) = prefs.edit(commit = true) { if (value == null) remove(K_BIO) else putString(K_BIO, encode(value)) }

    var autoLockSeconds: Int
        get() = prefs.getInt(K_AUTOLOCK, 0)
        set(value) = prefs.edit { putInt(K_AUTOLOCK, value) }

    val failureCount: Int get() = prefs.getInt(K_FAILS, 0)
    val lockoutUntil: Long get() = prefs.getLong(K_LOCKOUT, 0)

    fun recordFailure(at: Long, count: Int, lockoutUntil: Long) {
        val log = (listOf(at) + failureLog).take(MAX_LOG)
        prefs.edit(commit = true) {
            putInt(K_FAILS, count)
            putLong(K_LOCKOUT, lockoutUntil)
            putString(K_LOG, log.joinToString(","))
        }
    }

    fun resetFailures() = prefs.edit(commit = true) { putInt(K_FAILS, 0); putLong(K_LOCKOUT, 0) }

    /** Newest first. */
    val failureLog: List<Long>
        get() = prefs.getString(K_LOG, "").orEmpty().split(",").mapNotNull { it.toLongOrNull() }

    fun clearFailureLog() = prefs.edit { remove(K_LOG) }

    private fun bytes(key: String): ByteArray? = prefs.getString(key, null)?.let { Base64.decode(it, Base64.NO_WRAP) }
    private fun encode(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)

    private companion object {
        const val K_TYPE = "cred_type"
        const val K_SALT = "salt"
        const val K_ITER = "iterations"
        const val K_DEK = "dek"
        const val K_BIO = "bio_dek"
        const val K_AUTOLOCK = "autolock_s"
        const val K_FAILS = "fail_count"
        const val K_LOCKOUT = "lockout_until"
        const val K_LOG = "fail_log"
        const val MAX_LOG = 50
    }
}
