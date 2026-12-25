package com.quitsmook.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class BackupCryptoTest {
    private val password = "qingxi-backup-pass-2026"

    @Test
    fun encryptedBackupRoundTripsUnicodeAndLargeText() {
        val plain = """{"app":"QuitSmook","note":"今天很好，明天也要慢慢来。","n":42}""" + "\n" + "记".repeat(20_000)
        val envelope = BackupCrypto.encrypt(plain, password)
        assertTrue(BackupCrypto.isEncrypted(envelope))
        assertFalse(envelope.contains("QuitSmook"))
        assertEquals(plain, BackupCrypto.decrypt(envelope, password))
    }

    @Test
    fun wrongPasswordIsRejectedWithoutPlaintext() {
        val envelope = BackupCrypto.encrypt("sensitive diary", password)
        val error = runCatching { BackupCrypto.decrypt(envelope, "wrong-password-123") }.exceptionOrNull()
        assertTrue(error is BackupCryptoException)
        assertEquals("口令不正确，或备份已损坏、被修改。原始数据没有改动。", error?.message)
    }

    @Test
    fun tamperedCiphertextAndHeaderAreRejected() {
        val envelope = BackupCrypto.encrypt("sensitive diary", password)
        val body = envelope.substringAfter('\n')
        val bytes = Base64.getDecoder().decode(body)
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 0x01).toByte()
        val tampered = BackupCrypto.PREFIX + "\n" + Base64.getEncoder().encodeToString(bytes)
        val cipherError = runCatching { BackupCrypto.decrypt(tampered, password) }.exceptionOrNull()
        assertTrue(cipherError is BackupCryptoException)

        val headerBytes = Base64.getDecoder().decode(body)
        // iterations follow the 8-byte magic; changing them must not silently work
        headerBytes[10] = (headerBytes[10].toInt() xor 0x01).toByte()
        val headerTampered = BackupCrypto.PREFIX + "\n" + Base64.getEncoder().encodeToString(headerBytes)
        val headerError = runCatching { BackupCrypto.decrypt(headerTampered, password) }.exceptionOrNull()
        assertTrue(headerError is BackupCryptoException)
    }

    @Test
    fun shortPasswordAndGarbageAreRejected() {
        val short = runCatching { BackupCrypto.encrypt("data", "12345678901") }.exceptionOrNull()
        assertTrue(short is BackupCryptoException)
        val garbage = runCatching { BackupCrypto.decrypt("QINGXI-ENC-V1\nnot base64", password) }.exceptionOrNull()
        assertTrue(garbage is BackupCryptoException)
        val plain = runCatching { BackupCrypto.decrypt("{\"app\":\"QuitSmook\"}", password) }.exceptionOrNull()
        assertTrue(plain is BackupCryptoException)
    }
}
