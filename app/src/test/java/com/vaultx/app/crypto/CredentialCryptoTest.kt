package com.vaultx.app.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import javax.crypto.AEADBadTagException

class CredentialCryptoTest {
    @Test
    fun correctSecretUnwrapsKey() {
        val dek = Aes.randomBytes(32)
        val wrapped = CredentialCrypto.wrap(dek, "4821".toCharArray(), iterations = 1000)
        assertArrayEquals(dek, CredentialCrypto.unwrap(wrapped, "4821".toCharArray()))
    }

    @Test(expected = AEADBadTagException::class)
    fun wrongSecretFails() {
        val wrapped = CredentialCrypto.wrap(Aes.randomBytes(32), "4821".toCharArray(), iterations = 1000)
        CredentialCrypto.unwrap(wrapped, "4822".toCharArray())
    }

    @Test
    fun wrappedBlobDoesNotContainKeyOrSecret() {
        val dek = Aes.randomBytes(32)
        val wrapped = CredentialCrypto.wrap(dek, "secret-pass".toCharArray(), iterations = 1000)
        val text = String(wrapped.blob, Charsets.ISO_8859_1)
        assertFalse(text.contains("secret-pass"))
        assertFalse(String(wrapped.blob, Charsets.ISO_8859_1).contains(String(dek, Charsets.ISO_8859_1)))
    }

    @Test
    fun saltsAreUnique() {
        val a = CredentialCrypto.wrap(Aes.randomBytes(32), "1111".toCharArray(), iterations = 1000)
        val b = CredentialCrypto.wrap(Aes.randomBytes(32), "1111".toCharArray(), iterations = 1000)
        assertFalse(a.salt.contentEquals(b.salt))
    }
}
