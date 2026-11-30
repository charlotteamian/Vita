package com.vita.healthtracker.data.prefs

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores sensitive user secrets (such as per-provider AI API keys) encrypted with an
 * Android Keystore AES-256-GCM key.
 *
 * Ciphertext blobs are stored in a private SharedPreferences file excluded from Android
 * auto-backup and device-transfer. If a Keystore entry or ciphertext blob is corrupted
 * (for example after an OS upgrade or key invalidation), the unreadable entry is cleared
 * safely and an empty string is returned rather than crashing the app.
 */
class SecureSecretStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    fun getSecret(key: String): String = synchronized(lock) {
        val encoded = prefs.getString(key, null) ?: return ""
        if (encoded.isBlank()) return ""
        try {
            val payload = Base64.getDecoder().decode(encoded)
            if (payload.size < 1 + MIN_IV_BYTES + GCM_TAG_BYTES) {
                prefs.edit().remove(key).apply()
                return ""
            }
            val ivLength = payload[0].toInt() and 0xFF
            if (ivLength !in MIN_IV_BYTES..MAX_IV_BYTES || payload.size < 1 + ivLength + GCM_TAG_BYTES) {
                prefs.edit().remove(key).apply()
                return ""
            }
            val iv = payload.copyOfRange(1, 1 + ivLength)
            val ciphertext = payload.copyOfRange(1 + ivLength, payload.size)
            val secretKey = getExistingKey() ?: run {
                // Keystore entry disappeared; stored ciphertext can never be decrypted.
                prefs.edit().remove(key).apply()
                return ""
            }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            // Corruption or key invalidation: drop the unreadable slot and recover cleanly.
            prefs.edit().remove(key).apply()
            ""
        }
    }

    fun putSecret(key: String, value: String) {
        synchronized(lock) {
            if (value.isBlank()) {
                prefs.edit().remove(key).apply()
                return
            }
            if (encryptAndStore(key, value)) return
            // Keystore alias may be corrupted/invalidated: recreate key, drop stale ciphertexts, retry once.
            resetKeystoreAndCiphertexts()
            encryptAndStore(key, value)
        }
    }

    fun removeSecret(key: String) = synchronized(lock) {
        prefs.edit().remove(key).apply()
    }

    fun removeByPrefix(prefix: String) = synchronized(lock) {
        val matching = prefs.all.keys.filter { it.startsWith(prefix) }
        if (matching.isEmpty()) return
        val editor = prefs.edit()
        matching.forEach { editor.remove(it) }
        editor.apply()
    }

    fun clearAll() = synchronized(lock) {
        prefs.edit().clear().apply()
    }

    private fun encryptAndStore(key: String, value: String): Boolean = try {
        val secretKey = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val packed = ByteArray(1 + iv.size + ciphertext.size)
        packed[0] = iv.size.toByte()
        System.arraycopy(iv, 0, packed, 1, iv.size)
        System.arraycopy(ciphertext, 0, packed, 1 + iv.size, ciphertext.size)
        val encoded = Base64.getEncoder().encodeToString(packed)
        prefs.edit().putString(key, encoded).apply()
        true
    } catch (_: GeneralSecurityException) {
        false
    } catch (_: RuntimeException) {
        false
    }

    private fun getExistingKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(AES_KEY_BITS)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun resetKeystoreAndCiphertexts() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
        }
        prefs.edit().clear().apply()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "vita_secret_aes256_gcm_v1"
        private const val PREFS_NAME = "vita_secure_secrets"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val AES_KEY_BITS = 256
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = 16
        private const val MIN_IV_BYTES = 12
        private const val MAX_IV_BYTES = 16
    }
}
