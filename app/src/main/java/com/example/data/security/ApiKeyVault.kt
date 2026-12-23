package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.ai.MultiProviderAiClient
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed AES-256-GCM credential vault using AndroidKeyStore.
 * Plaintext API keys are never persisted to disk, logs, Room, or SharedPreferences.
 */
class ApiKeyVault(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun saveKey(providerId: String, apiKey: String) {
        val cleaned = MultiProviderAiClient.sanitizeApiKey(apiKey)
        if (cleaned.isEmpty()) {
            clearKey(providerId)
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(cleaned.toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        prefs.edit().putString(prefKey(providerId), encoded).apply()
    }

    fun getKey(providerId: String): String? {
        val stored = prefs.getString(prefKey(providerId), null) ?: return null
        return runCatching {
            val parts = stored.split(":")
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            MultiProviderAiClient.sanitizeApiKey(String(cipher.doFinal(ciphertext), Charsets.UTF_8))
                .ifEmpty { null }
        }.getOrNull()
    }

    fun hasKey(providerId: String): Boolean = !prefs.getString(prefKey(providerId), null).isNullOrBlank()

    fun getMaskedPreview(providerId: String): String? {
        val raw = getKey(providerId) ?: return null
        if (raw.length <= 8) return "••••••••"
        return "${raw.take(4)}••••••${raw.takeLast(4)}"
    }

    fun clearKey(providerId: String) {
        prefs.edit().remove(prefKey(providerId)).apply()
    }

    fun clearAllKeys() {
        prefs.edit().clear().apply()
    }

    fun storedKeyCount(): Int = prefs.all.keys.count { it.startsWith(KEY_PREFIX) }

    fun verifyKeystoreOperational(): Boolean = runCatching {
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val probe = cipher.doFinal("ok".toByteArray(Charsets.UTF_8))
        val dec = Cipher.getInstance(TRANSFORMATION)
        dec.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, cipher.iv))
        String(dec.doFinal(probe), Charsets.UTF_8) == "ok"
    }.getOrDefault(false)

    private fun prefKey(providerId: String) = "$KEY_PREFIX$providerId"

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "flipaclip_ai_master_key_v1"
        private const val PREFS_NAME = "flipaclip_encrypted_vault"
        private const val KEY_PREFIX = "key_"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
