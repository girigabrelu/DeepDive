package com.deep.dive.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.deep.dive.domain.model.AIProviderType
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore-backed AES-GCM storage for user-supplied AI provider API keys.
 *
 * Keys are never hardcoded, logged, or displayed in full. Note that client-side storage
 * on a mobile device cannot fully protect a key from a compromised/rooted device; it is
 * not a substitute for a production backend proxy.
 */
class SecureKeyStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun saveApiKey(provider: AIProviderType, rawKey: String) {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty()) {
            deleteApiKey(provider)
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(cleaned.toByteArray(Charsets.UTF_8))

        val ivEncoded = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctEncoded = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        prefs.edit().putString(keyName(provider), "$ivEncoded:$ctEncoded").apply()
    }

    fun getApiKey(provider: AIProviderType): String? {
        val stored = prefs.getString(keyName(provider), null) ?: return null
        val parts = stored.split(":")
        if (parts.size != 2) return null

        return try {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateSecretKey(),
                GCMParameterSpec(GCM_TAG_LENGTH, iv)
            )
            String(cipher.doFinal(ciphertext), Charsets.UTF_8).takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun hasApiKey(provider: AIProviderType): Boolean = !getApiKey(provider).isNullOrBlank()

    /**
     * Returns a masked preview (never the full key), e.g. "••••••••abcd".
     */
    fun getMaskedPreview(provider: AIProviderType): String {
        val key = getApiKey(provider) ?: return "Not configured"
        return if (key.length <= 4) {
            "••••"
        } else {
            "••••••••${key.takeLast(4)}"
        }
    }

    fun deleteApiKey(provider: AIProviderType) {
        prefs.edit().remove(keyName(provider)).apply()
    }

    private fun keyName(provider: AIProviderType): String = "api_key_${provider.name.lowercase()}"

    private fun getOrCreateSecretKey(): SecretKey {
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

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "deep_dive_api_keys_v1"
        private const val PREFS_NAME = "deep_dive_secure_keys"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH = 128
    }
}
