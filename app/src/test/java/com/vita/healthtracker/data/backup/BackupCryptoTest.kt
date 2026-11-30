package com.vita.healthtracker.data.backup

import java.util.Base64
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    @Test
    fun `aes-256-gcm passphrase round trip restores exact payload`() {
        val original = """{"version":1,"appVersion":"0.2.0","daily":[{"date":"2026-05-24","steps":8421}]}"""
            .toByteArray(Charsets.UTF_8)
        val passphrase = "correct horse battery staple"

        val encrypted = BackupCrypto.encrypt(original, passphrase, iterations = 20_000)
        assertEquals(BackupCrypto.FORMAT_V1, encrypted.format)
        assertEquals(BackupCrypto.KDF_PBKDF2_SHA256, encrypted.kdf)
        assertFalse(encrypted.ciphertext.contains("8421"))

        val serialized = json.encodeToString(EncryptedBackupEnvelope.serializer(), encrypted)
        assertTrue(BackupCrypto.looksEncrypted(serialized.toByteArray(Charsets.UTF_8)))
        assertFalse(BackupCrypto.looksEncrypted(original))

        val decoded = json.decodeFromString(EncryptedBackupEnvelope.serializer(), serialized)
        val decrypted = BackupCrypto.decrypt(decoded, passphrase)
        assertArrayEquals(original, decrypted)
    }

    @Test
    fun `encrypt generates unique salt and iv for identical inputs`() {
        val payload = "vita health backup".toByteArray(Charsets.UTF_8)
        val first = BackupCrypto.encrypt(payload, "secret-pass", iterations = 20_000)
        val second = BackupCrypto.encrypt(payload, "secret-pass", iterations = 20_000)

        assertNotEquals(first.salt, second.salt)
        assertNotEquals(first.iv, second.iv)
        assertNotEquals(first.ciphertext, second.ciphertext)
    }

    @Test
    fun `wrong passphrase and tampered ciphertext fail authentication`() {
        val payload = """{"daily":[{"date":"2026-05-24","steps":1200}]}""".toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(payload, "right-passphrase", iterations = 20_000)

        assertThrows(BackupCrypto.WrongPassphraseException::class.java) {
            BackupCrypto.decrypt(encrypted, "wrong-passphrase")
        }

        val rawCipher = Base64.getDecoder().decode(encrypted.ciphertext)
        rawCipher[0] = (rawCipher[0].toInt() xor 0xFF).toByte()
        val tampered = encrypted.copy(ciphertext = Base64.getEncoder().encodeToString(rawCipher))
        assertThrows(BackupCrypto.WrongPassphraseException::class.java) {
            BackupCrypto.decrypt(tampered, "right-passphrase")
        }
    }
}
