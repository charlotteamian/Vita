package com.vita.healthtracker.data.backup

import java.io.IOException
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable

/**
 * Encrypted JSON wrapper for passphrase-protected Vita backups (`format = "vita-encrypted-v1"`).
 */
@Serializable
data class EncryptedBackupEnvelope(
    val format: String = BackupCrypto.FORMAT_V1,
    val kdf: String = BackupCrypto.KDF_PBKDF2_SHA256,
    val iterations: Int = BackupCrypto.DEFAULT_ITERATIONS,
    val salt: String,
    val iv: String,
    val ciphertext: String,
)

/**
 * Pure-JVM passphrase-based AES-256-GCM encryption/decryption for Vita backups using
 * PBKDF2WithHmacSHA256 with a fresh random 16-byte salt and 12-byte GCM IV per export.
 */
object BackupCrypto {
    const val FORMAT_V1 = "vita-encrypted-v1"
    const val KDF_PBKDF2_SHA256 = "PBKDF2WithHmacSHA256"
    const val DEFAULT_ITERATIONS = 210_000

    private const val MIN_ITERATIONS = 10_000
    private const val MAX_ITERATIONS = 2_000_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private val ENCRYPTED_FORMAT_MARKER = Regex(""""format"\s*:\s*"vita-encrypted-v1"""")

    class WrongPassphraseException(cause: Throwable? = null) :
        GeneralSecurityException("Incorrect backup passphrase or tampered ciphertext", cause)

    class InvalidBackupFormatException(message: String, cause: Throwable? = null) :
        IOException(message, cause)

    fun encrypt(
        plaintext: ByteArray,
        passphrase: String,
        iterations: Int = DEFAULT_ITERATIONS,
    ): EncryptedBackupEnvelope {
        require(passphrase.isNotEmpty()) { "Backup passphrase must not be empty" }
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "Unsupported KDF iteration count" }

        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val keyBytes = deriveKey(passphrase, salt, iterations)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, iv),
            )
            cipher.updateAAD(FORMAT_V1.toByteArray(Charsets.UTF_8))
            val ciphertext = cipher.doFinal(plaintext)
            val encoder = Base64.getEncoder()
            EncryptedBackupEnvelope(
                format = FORMAT_V1,
                kdf = KDF_PBKDF2_SHA256,
                iterations = iterations,
                salt = encoder.encodeToString(salt),
                iv = encoder.encodeToString(iv),
                ciphertext = encoder.encodeToString(ciphertext),
            )
        } finally {
            keyBytes.fill(0)
        }
    }

    fun decrypt(
        envelope: EncryptedBackupEnvelope,
        passphrase: String,
    ): ByteArray {
        if (envelope.format != FORMAT_V1) {
            throw InvalidBackupFormatException("Unsupported encrypted backup format: ${envelope.format}")
        }
        if (envelope.kdf != KDF_PBKDF2_SHA256) {
            throw InvalidBackupFormatException("Unsupported backup KDF: ${envelope.kdf}")
        }
        if (envelope.iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            throw InvalidBackupFormatException("Unsupported KDF iteration count: ${envelope.iterations}")
        }
        if (passphrase.isEmpty()) {
            throw WrongPassphraseException()
        }

        val decoder = Base64.getDecoder()
        val salt = runCatching { decoder.decode(envelope.salt) }.getOrElse {
            throw InvalidBackupFormatException("Invalid backup salt encoding", it)
        }
        val iv = runCatching { decoder.decode(envelope.iv) }.getOrElse {
            throw InvalidBackupFormatException("Invalid backup IV encoding", it)
        }
        val ciphertext = runCatching { decoder.decode(envelope.ciphertext) }.getOrElse {
            throw InvalidBackupFormatException("Invalid backup ciphertext encoding", it)
        }
        if (salt.size < 8 || iv.size != IV_BYTES || ciphertext.size < (GCM_TAG_BITS / 8)) {
            throw InvalidBackupFormatException("Malformed encrypted backup parameters")
        }

        val keyBytes = deriveKey(passphrase, salt, envelope.iterations)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, iv),
            )
            cipher.updateAAD(FORMAT_V1.toByteArray(Charsets.UTF_8))
            cipher.doFinal(ciphertext)
        } catch (e: AEADBadTagException) {
            throw WrongPassphraseException(e)
        } catch (e: GeneralSecurityException) {
            throw WrongPassphraseException(e)
        } finally {
            keyBytes.fill(0)
        }
    }

    /** Fast header check on the leading bytes of a backup file to detect encrypted envelopes. */
    fun looksEncrypted(prefixBytes: ByteArray): Boolean {
        if (prefixBytes.isEmpty()) return false
        val text = String(prefixBytes, Charsets.UTF_8)
            .removePrefix("\uFEFF")
            .trimStart()
        if (!text.startsWith("{")) return false
        return ENCRYPTED_FORMAT_MARKER.containsMatchIn(text)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(KDF_PBKDF2_SHA256).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
