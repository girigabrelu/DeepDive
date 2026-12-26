package com.deep.dive.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.deep.dive.domain.model.AIProviderType
import com.deep.dive.domain.model.SpeechLanguage
import com.deep.dive.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "deep_dive_preferences"
)

/**
 * Manages non-secret persistent user preferences backed by Jetpack DataStore.
 * API keys are intentionally NOT stored here; use [com.deep.dive.ai.SecureKeyStore].
 * The display username is stored locally only and never sent to external services.
 */
class AppPreferences(private val context: Context) {

    private object Keys {
        val USERNAME = stringPreferencesKey("username")
        val ACTIVE_PROVIDER = stringPreferencesKey("active_provider")
        val GROQ_MODEL = stringPreferencesKey("groq_model")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val SPEECH_LANGUAGE = stringPreferencesKey("speech_language")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_VOLUME = floatPreferencesKey("speech_volume")
        val START_ON_LAUNCH = booleanPreferencesKey("start_on_launch")
        val VOICE_FEEDBACK_ENABLED = booleanPreferencesKey("voice_feedback_enabled")
        val FLOATING_OVERLAY_ENABLED = booleanPreferencesKey("floating_overlay_enabled")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val provider = prefs[Keys.ACTIVE_PROVIDER]
                ?.let { runCatching { AIProviderType.valueOf(it) }.getOrNull() }
                ?: AIProviderType.GROQ

            val language = prefs[Keys.SPEECH_LANGUAGE]
                ?.let { runCatching { SpeechLanguage.valueOf(it) }.getOrNull() }
                ?: SpeechLanguage.ENGLISH_INDIA

            UserSettings(
                username = prefs[Keys.USERNAME].orEmpty().trim().take(MAX_USERNAME_LENGTH),
                activeProvider = provider,
                groqModel = prefs[Keys.GROQ_MODEL]?.takeIf { it.isNotBlank() } ?: "openai/gpt-oss-120b",
                geminiModel = prefs[Keys.GEMINI_MODEL]?.takeIf { it.isNotBlank() } ?: "gemini-2.0-flash",
                speechLanguage = language,
                ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
                speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.5f, 2.0f),
                speechVolume = (prefs[Keys.SPEECH_VOLUME] ?: 1.0f).coerceIn(0.0f, 1.0f),
                startOnLaunch = prefs[Keys.START_ON_LAUNCH] ?: false,
                voiceFeedbackEnabled = prefs[Keys.VOICE_FEEDBACK_ENABLED] ?: true,
                floatingOverlayEnabled = prefs[Keys.FLOATING_OVERLAY_ENABLED] ?: true
            )
        }

    suspend fun setUsername(name: String) {
        val cleaned = name.trim().take(MAX_USERNAME_LENGTH)
        context.dataStore.edit { it[Keys.USERNAME] = cleaned }
    }

    suspend fun setActiveProvider(provider: AIProviderType) {
        context.dataStore.edit { it[Keys.ACTIVE_PROVIDER] = provider.name }
    }

    suspend fun setGroqModel(model: String) {
        context.dataStore.edit { it[Keys.GROQ_MODEL] = model.trim() }
    }

    suspend fun setGeminiModel(model: String) {
        context.dataStore.edit { it[Keys.GEMINI_MODEL] = model.trim() }
    }

    suspend fun setSpeechLanguage(language: SpeechLanguage) {
        context.dataStore.edit { it[Keys.SPEECH_LANGUAGE] = language.name }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.dataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setSpeechVolume(volume: Float) {
        context.dataStore.edit { it[Keys.SPEECH_VOLUME] = volume.coerceIn(0.0f, 1.0f) }
    }

    suspend fun setStartOnLaunch(enabled: Boolean) {
        context.dataStore.edit { it[Keys.START_ON_LAUNCH] = enabled }
    }

    suspend fun setVoiceFeedbackEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VOICE_FEEDBACK_ENABLED] = enabled }
    }

    suspend fun setFloatingOverlayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLOATING_OVERLAY_ENABLED] = enabled }
    }

    companion object {
        const val MAX_USERNAME_LENGTH = 30
    }
}
