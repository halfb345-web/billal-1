package com.vaultx.app.vault

import android.os.SystemClock
import android.security.keystore.KeyPermanentlyInvalidatedException
import com.vaultx.app.crypto.Aes
import com.vaultx.app.crypto.CredentialCrypto
import com.vaultx.app.crypto.KeystoreKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

sealed interface VaultState {
    data object NotSetUp : VaultState
    data object Locked : VaultState
    data object Unlocked : VaultState
}

sealed interface UnlockResult {
    data object Success : UnlockResult
    data class Wrong(val attemptsLeft: Int) : UnlockResult
    data class LockedOut(val untilMillis: Long) : UnlockResult
    /** The device key in Keystore is gone (e.g. app data restored on another phone). */
    data object KeyLost : UnlockResult
}

/**
 * Owns the vault data key (DEK). The DEK exists in memory only while unlocked and is
 * wiped on lock. On disk it is stored as: DeviceKey( PasswordKey( DEK ) ), and optionally
 * BiometricKey( DEK ).
 */
class VaultManager(private val prefs: VaultPrefs) {
    private val _state = MutableStateFlow<VaultState>(if (prefs.isSetUp) VaultState.Locked else VaultState.NotSetUp)
    val state: StateFlow<VaultState> = _state.asStateFlow()

    private var dek: ByteArray? = null
    private var backgroundedAt = 0L

    val credentialType get() = prefs.credentialType
    val isBiometricEnabled get() = prefs.biometricBlob != null
    var autoLockSeconds: Int
        get() = prefs.autoLockSeconds
        set(value) { prefs.autoLockSeconds = value }
    val failureLog get() = prefs.failureLog
    fun clearFailureLog() = prefs.clearFailureLog()

    suspend fun setUp(secret: CharArray, type: CredentialType) = withContext(Dispatchers.Default) {
        check(!prefs.isSetUp) { "Vault already set up" }
        val newDek = Aes.randomBytes(Aes.KEY_BYTES)
        store(newDek, secret, type)
        open(newDek)
    }

    suspend fun unlock(secret: CharArray): UnlockResult = withContext(Dispatchers.Default) {
        val now = System.currentTimeMillis()
        val until = prefs.lockoutUntil
        if (now < until) return@withContext UnlockResult.LockedOut(until)

        val passwordWrapped = try {
            Aes.open(KeystoreKeys.deviceKey(), prefs.deviceWrappedDek)
        } catch (e: GeneralSecurityException) {
            return@withContext UnlockResult.KeyLost
        }
        try {
            val key = CredentialCrypto.unwrap(CredentialCrypto.Wrapped(prefs.salt, prefs.iterations, passwordWrapped), secret)
            prefs.resetFailures()
            open(key)
            UnlockResult.Success
        } catch (e: AEADBadTagException) {
            val fails = prefs.failureCount + 1
            val lockMs = LockoutPolicy.lockoutMillis(fails)
            prefs.recordFailure(now, fails, if (lockMs > 0) now + lockMs else 0)
            if (lockMs > 0) UnlockResult.LockedOut(now + lockMs) else UnlockResult.Wrong(LockoutPolicy.attemptsLeft(fails))
        }
    }

    /** Re-wraps the same DEK, so no file needs re-encryption. Returns false if [old] is wrong. */
    suspend fun changeCredential(old: CharArray, new: CharArray, type: CredentialType): Boolean =
        withContext(Dispatchers.Default) {
            val passwordWrapped = Aes.open(KeystoreKeys.deviceKey(), prefs.deviceWrappedDek)
            val key = try {
                CredentialCrypto.unwrap(CredentialCrypto.Wrapped(prefs.salt, prefs.iterations, passwordWrapped), old)
            } catch (e: AEADBadTagException) {
                return@withContext false
            }
            store(key, new, type)
            key.fill(0)
            true
        }

    private fun store(key: ByteArray, secret: CharArray, type: CredentialType) {
        val wrapped = CredentialCrypto.wrap(key, secret)
        prefs.saveCredential(type, wrapped.salt, wrapped.iterations, Aes.seal(KeystoreKeys.deviceKey(), wrapped.blob))
    }

    // --- Biometrics -------------------------------------------------------------------

    /** Cipher to pass to BiometricPrompt when turning fingerprint unlock on. */
    fun biometricEnrollCipher(): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, KeystoreKeys.newBiometricKey()) }

    fun completeBiometricEnroll(authenticated: Cipher) {
        val key = checkNotNull(dek) { "Vault is locked" }
        prefs.biometricBlob = authenticated.iv + authenticated.doFinal(key)
    }

    /** Null when biometrics are off or were invalidated (new fingerprint added); then they are switched off. */
    fun biometricUnlockCipher(): Cipher? {
        val blob = prefs.biometricBlob ?: return null
        return try {
            val key = KeystoreKeys.biometricKey() ?: run { disableBiometric(); return null }
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(Aes.TAG_BITS, blob, 0, Aes.IV_BYTES))
            }
        } catch (e: KeyPermanentlyInvalidatedException) {
            disableBiometric()
            null
        }
    }

    fun completeBiometricUnlock(authenticated: Cipher): Boolean {
        val blob = prefs.biometricBlob ?: return false
        return try {
            val key = authenticated.doFinal(blob, Aes.IV_BYTES, blob.size - Aes.IV_BYTES)
            prefs.resetFailures()
            open(key)
            true
        } catch (e: GeneralSecurityException) {
            false
        }
    }

    fun disableBiometric() {
        prefs.biometricBlob = null
        runCatching { KeystoreKeys.deleteBiometricKey() }
    }

    // --- Session ----------------------------------------------------------------------

    private fun open(key: ByteArray) {
        dek?.fill(0)
        dek = key
        _state.value = VaultState.Unlocked
    }

    fun lock() {
        dek?.fill(0)
        dek = null
        if (prefs.isSetUp) _state.value = VaultState.Locked
    }

    fun onAppBackground() {
        backgroundedAt = SystemClock.elapsedRealtime()
        if (prefs.autoLockSeconds == 0) lock()
    }

    fun onAppForeground() {
        if (_state.value != VaultState.Unlocked) return
        val away = SystemClock.elapsedRealtime() - backgroundedAt
        if (away >= prefs.autoLockSeconds * 1000L) lock()
    }
}
