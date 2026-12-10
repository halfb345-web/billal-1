package com.vaultx.app.crypto

import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Chunked AES-256-GCM for large files with constant memory use.
 *
 * Format: "VXF1" || noncePrefix(8) || chunk*
 * Each chunk holds up to [CHUNK_SIZE] plaintext bytes plus a 16-byte tag.
 * IV = noncePrefix || chunkIndex(4). AAD = header || chunkIndex(4) || isFinal(1),
 * so reordering, dropping or truncating chunks is detected.
 */
object StreamCrypto {
    const val CHUNK_SIZE = 64 * 1024
    private val MAGIC = byteArrayOf('V'.code.toByte(), 'X'.code.toByte(), 'F'.code.toByte(), '1'.code.toByte())
    private const val PREFIX_BYTES = 8
    private const val HEADER_BYTES = 4 + PREFIX_BYTES

    fun encrypt(dek: ByteArray, input: InputStream, output: OutputStream) {
        val key = SecretKeySpec(dek, "AES")
        val prefix = Aes.randomBytes(PREFIX_BYTES)
        val header = MAGIC + prefix
        output.write(header)
        val source = PushbackInputStream(input, 1)
        val buffer = ByteArray(CHUNK_SIZE)
        var index = 0
        while (true) {
            val read = readFully(source, buffer, buffer.size)
            val isFinal = read < buffer.size || atEnd(source)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(Aes.TAG_BITS, iv(prefix, index)))
            cipher.updateAAD(aad(header, index, isFinal))
            output.write(cipher.doFinal(buffer, 0, read))
            if (isFinal) break
            index = Math.addExact(index, 1)
        }
        buffer.fill(0)
        output.flush()
    }

    /** Writes only authenticated plaintext; throws on any tampering or truncation. */
    fun decrypt(dek: ByteArray, input: InputStream, output: OutputStream) {
        val key = SecretKeySpec(dek, "AES")
        val source = PushbackInputStream(input, 1)
        val header = ByteArray(HEADER_BYTES)
        if (readFully(source, header, HEADER_BYTES) != HEADER_BYTES) throw EOFException("Missing header")
        if (!header.copyOfRange(0, 4).contentEquals(MAGIC)) throw IOException("Not a VAULT X file")
        val prefix = header.copyOfRange(4, HEADER_BYTES)
        val buffer = ByteArray(CHUNK_SIZE + Aes.TAG_BYTES)
        var index = 0
        while (true) {
            val read = readFully(source, buffer, buffer.size)
            if (read < Aes.TAG_BYTES) throw EOFException("Truncated file")
            val isFinal = read < buffer.size || atEnd(source)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(Aes.TAG_BITS, iv(prefix, index)))
            cipher.updateAAD(aad(header, index, isFinal))
            val plain = cipher.doFinal(buffer, 0, read)
            output.write(plain)
            plain.fill(0)
            if (isFinal) break
            index = Math.addExact(index, 1)
        }
        output.flush()
    }

    private fun iv(prefix: ByteArray, index: Int): ByteArray =
        ByteBuffer.allocate(Aes.IV_BYTES).put(prefix).putInt(index).array()

    private fun aad(header: ByteArray, index: Int, isFinal: Boolean): ByteArray =
        ByteBuffer.allocate(header.size + 5).put(header).putInt(index).put(if (isFinal) 1 else 0).array()

    private fun readFully(input: InputStream, buffer: ByteArray, length: Int): Int {
        var total = 0
        while (total < length) {
            val n = input.read(buffer, total, length - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun atEnd(input: PushbackInputStream): Boolean {
        val next = input.read()
        if (next < 0) return true
        input.unread(next)
        return false
    }
}
