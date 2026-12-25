package com.quitsmook.app.data

import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupCryptoException(message: String) : Exception(message)

/**
 * Default encrypted backup format for QingXi 2.1.
 *
 * Container (then Base64 + the QINGXI-ENC-V1 header line):
 *   "QINGXI01" | iterations:int32 | saltLen:u8 | salt | ivLen:u8 | iv | ciphertext+GCM tag
 *
 * The whole header is GCM additional authenticated data. Changing the KDF
 * parameters, salt, IV or ciphertext therefore fails authentication.
 * Pure JVM code: no Android dependency and no network; suitable for tests.
 */
object BackupCrypto {
    const val PREFIX = "QINGXI-ENC-V1"
    const val MIN_PASSWORD_LENGTH = 12
    const val ITERATIONS = 210_000
    private const val MAGIC = "QINGXI01"
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val MAX_ENVELOPE_CHARS = 180_000_000
    private const val MIN_ITERATIONS = 100_000
    private const val MAX_ITERATIONS = 1_000_000

    fun isEncrypted(raw: String): Boolean = raw.startsWith("$PREFIX\n")

    fun encrypt(plaintext: String, password: String): String {
        if (password.length < MIN_PASSWORD_LENGTH) {
            throw BackupCryptoException("口令至少需要 $MIN_PASSWORD_LENGTH 位。")
        }
        return try {
            val salt = ByteArray(SALT_LEN).also { SecureRandom().nextBytes(it) }
            val iv = ByteArray(IV_LEN).also { SecureRandom().nextBytes(it) }
            val header = ByteArrayOutputStream()
            header.write(MAGIC.toByteArray(Charsets.US_ASCII))
            writeInt(header, ITERATIONS)
            header.write(SALT_LEN)
            header.write(salt)
            header.write(IV_LEN)
            header.write(iv)
            val headerBytes = header.toByteArray()

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val key = SecretKeySpec(deriveKey(password, salt, ITERATIONS), "AES")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            cipher.updateAAD(headerBytes)
            val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

            val envelope = ByteArrayOutputStream()
            envelope.write(headerBytes)
            envelope.write(ciphertext)
            PREFIX + "\n" + Base64.getEncoder().encodeToString(envelope.toByteArray())
        } catch (e: BackupCryptoException) {
            throw e
        } catch (e: Exception) {
            throw BackupCryptoException("无法生成加密备份。原始数据没有改动。")
        }
    }

    @Throws(BackupCryptoException::class)
    fun decrypt(envelope: String, password: String): String {
        if (!isEncrypted(envelope)) throw BackupCryptoException("这不是QuitSmoke的加密备份。")
        if (envelope.length > MAX_ENVELOPE_CHARS) throw BackupCryptoException("备份文件过大，已拒绝导入。")
        val body = envelope.substringAfter('\n').trim()
        val bytes = try {
            Base64.getDecoder().decode(body)
        } catch (_: IllegalArgumentException) {
            throw BackupCryptoException("备份文件不完整或格式不正确，原始数据未改动。")
        }
        try {
            val magicLen = MAGIC.length
            if (bytes.size < magicLen + 4 + 1 + SALT_LEN + 1 + IV_LEN + 16) {
                throw BackupCryptoException("备份文件被截断，原始数据未改动。")
            }
            if (String(bytes, 0, magicLen, Charsets.US_ASCII) != MAGIC) {
                throw BackupCryptoException("不支持的备份版本，原始数据未改动。")
            }
            var pos = magicLen
            val iterations = readInt(bytes, pos); pos += 4
            if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
                throw BackupCryptoException("备份的安全参数异常，已拒绝导入。原始数据未改动。")
            }
            val saltLen = bytes[pos++].toInt() and 0xFF
            if (saltLen != SALT_LEN || pos + saltLen + 1 + IV_LEN + 16 > bytes.size) {
                throw BackupCryptoException("备份文件格式不正确，原始数据未改动。")
            }
            val salt = bytes.copyOfRange(pos, pos + saltLen); pos += saltLen
            val ivLen = bytes[pos++].toInt() and 0xFF
            if (ivLen != IV_LEN || pos + ivLen + 16 > bytes.size) {
                throw BackupCryptoException("备份文件格式不正确，原始数据未改动。")
            }
            val iv = bytes.copyOfRange(pos, pos + ivLen); pos += ivLen
            val header = bytes.copyOfRange(0, pos)
            val ciphertext = bytes.copyOfRange(pos, bytes.size)
            val key = SecretKeySpec(deriveKey(password, salt, iterations), "AES")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            cipher.updateAAD(header)
            val plain = cipher.doFinal(ciphertext)
            return String(plain, Charsets.UTF_8)
        } catch (e: BackupCryptoException) {
            throw e
        } catch (_: AEADBadTagException) {
            throw BackupCryptoException("口令不正确，或备份已损坏、被修改。原始数据没有改动。")
        } catch (_: Exception) {
            throw BackupCryptoException("无法解密这个备份，原始数据没有改动。")
        }
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun writeInt(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 24) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun readInt(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
}
