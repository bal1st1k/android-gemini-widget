package com.bal1st1k.geminiwidget.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.bal1st1k.geminiwidget.config.AiProvider
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts and stores per-provider API keys using an AES-256-GCM key backed by AndroidKeyStore.
 * Preserves the legacy Gemini preference key so existing installs keep their stored key seamlessly.
 */
class SecureKeyStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveApiKey(apiKey: String) = saveApiKey(AiProvider.GEMINI, apiKey)

    fun saveApiKey(provider: AiProvider, apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            clearApiKey(provider)
            return
        }
        synchronized(keyLock) {
            val cipher = try {
                Cipher.getInstance(TRANSFORMATION).apply {
                    init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
                }
            } catch (_: GeneralSecurityException) {
                // KeyStore entry may be invalidated/corrupted (e.g. after device security state change).
                Cipher.getInstance(TRANSFORMATION).apply {
                    init(Cipher.ENCRYPT_MODE, regenerateSecretKey())
                }
            }
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))

            val combined = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)

            val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
            prefs.edit().putString(prefKeyFor(provider), encoded).apply()
        }
    }

    fun getApiKey(): String? = getApiKey(AiProvider.GEMINI)

    fun getApiKey(provider: AiProvider): String? {
        val encoded = prefs.getString(prefKeyFor(provider), null) ?: return null
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH_BYTES) return null

            val iv = combined.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH_BYTES, combined.size)

            synchronized(keyLock) {
                val secretKey = getExistingSecretKey() ?: return null
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                String(cipher.doFinal(ciphertext), Charsets.UTF_8).takeIf { it.isNotBlank() }
            }
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun clearApiKey() = clearApiKey(AiProvider.GEMINI)

    fun clearApiKey(provider: AiProvider) {
        prefs.edit().remove(prefKeyFor(provider)).apply()
    }

    fun hasApiKey(): Boolean = hasApiKey(AiProvider.GEMINI)

    fun hasApiKey(provider: AiProvider): Boolean = getApiKey(provider) != null

    private fun prefKeyFor(provider: AiProvider): String =
        if (provider == AiProvider.GEMINI) KEY_API_KEY_BLOB else "$KEY_PROVIDER_PREFIX${provider.name}"

    private fun getExistingSecretKey(): SecretKey? = synchronized(keyLock) {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        } catch (_: GeneralSecurityException) {
            null
        }
    }

    private fun getOrCreateSecretKey(): SecretKey = synchronized(keyLock) {
        getExistingSecretKey()?.let { return@synchronized it }
        generateFreshSecretKeyLocked()
    }

    private fun regenerateSecretKey(): SecretKey = synchronized(keyLock) {
        generateFreshSecretKeyLocked()
    }

    private fun generateFreshSecretKeyLocked(): SecretKey {
        try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
        } catch (_: GeneralSecurityException) {
            // Proceed to generate a fresh key below.
        }
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private val keyLock = Any()
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "gemini_widget_api_key"
        private const val PREFS_NAME = "gemini_widget_secure_prefs"
        private const val KEY_API_KEY_BLOB = "encrypted_gemini_api_key"
        private const val KEY_PROVIDER_PREFIX = "encrypted_api_key_"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
    }
}
