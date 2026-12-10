package com.vaultx.app.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Random

class StreamCryptoTest {
    private val key = Aes.randomBytes(32)
    private val chunk = StreamCrypto.CHUNK_SIZE

    private fun data(size: Int) = ByteArray(size).also { Random(size.toLong()).nextBytes(it) }

    private fun encrypt(plain: ByteArray, k: ByteArray = key) =
        ByteArrayOutputStream().also { StreamCrypto.encrypt(k, ByteArrayInputStream(plain), it) }.toByteArray()

    private fun decrypt(blob: ByteArray, k: ByteArray = key) =
        ByteArrayOutputStream().also { StreamCrypto.decrypt(k, ByteArrayInputStream(blob), it) }.toByteArray()

    private fun fails(block: () -> Unit): Boolean = try { block(); false } catch (e: Exception) { true }

    @Test
    fun roundTripAcrossChunkBoundaries() {
        for (size in listOf(0, 1, 1000, chunk - 1, chunk, chunk + 1, 3 * chunk + 5)) {
            val plain = data(size)
            assertArrayEquals("size $size", plain, decrypt(encrypt(plain)))
        }
    }

    @Test
    fun ciphertextDoesNotContainPlaintext() {
        val plain = ByteArray(4096) { 'A'.code.toByte() }
        val blob = encrypt(plain)
        assertFalse(String(blob, Charsets.ISO_8859_1).contains("AAAAAAAAAAAAAAAA"))
    }

    @Test
    fun sameInputEncryptsDifferently() {
        val plain = data(500)
        assertFalse(encrypt(plain).contentEquals(encrypt(plain)))
    }

    @Test
    fun tamperedByteIsRejected() {
        val blob = encrypt(data(2 * chunk + 10))
        for (pos in listOf(5, 20, chunk + 30, blob.size - 1)) {
            val bad = blob.copyOf().also { it[pos] = (it[pos].toInt() xor 1).toByte() }
            assertTrue("pos $pos", fails { decrypt(bad) })
        }
    }

    @Test
    fun truncationAtChunkBoundaryIsRejected() {
        val blob = encrypt(data(2 * chunk + 10))
        val oneChunk = 12 + chunk + 16
        assertTrue(fails { decrypt(blob.copyOf(oneChunk)) })
        assertTrue(fails { decrypt(blob.copyOf(blob.size - 1)) })
        assertTrue(fails { decrypt(blob.copyOf(12)) })
    }

    @Test
    fun wrongKeyIsRejected() {
        val blob = encrypt(data(100))
        assertTrue(fails { decrypt(blob, Aes.randomBytes(32)) })
    }
}
