package com.deep.dive.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.deep.dive.domain.voice.TextToSpeechEngine
import com.deep.dive.domain.voice.TtsEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/**
 * Android [TextToSpeech] implementation of [TextToSpeechEngine].
 */
class TextToSpeechManager(
    context: Context
) : TextToSpeechEngine {

    private val appContext = context.applicationContext

    private var tts: TextToSpeech? = null
    private var speechRate: Float = 1.0f
    private var speechVolume: Float = 1.0f

    private val _events = MutableSharedFlow<TtsEvent>(extraBufferCapacity = 32)
    override val events: SharedFlow<TtsEvent> = _events.asSharedFlow()

    private val _isInitialized = MutableStateFlow(false)
    override val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    @Volatile
    private var isInitializing = false

    override fun initialize() {
        if (_isInitialized.value || isInitializing) return
        isInitializing = true

        try {
            tts = TextToSpeech(appContext) { status ->
                isInitializing = false
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts
                    if (engine != null) {
                        val langResult = engine.setLanguage(Locale.getDefault())
                        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                            langResult == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            engine.setLanguage(Locale.US)
                        }
                        engine.setSpeechRate(speechRate)
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                utteranceId?.let { _events.tryEmit(TtsEvent.SpeechStarted(it)) }
                            }

                            override fun onDone(utteranceId: String?) {
                                utteranceId?.let { _events.tryEmit(TtsEvent.SpeechDone(it)) }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                _events.tryEmit(TtsEvent.Error("Text-to-speech playback failed."))
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                _events.tryEmit(
                                    TtsEvent.Error("Text-to-speech error (code $errorCode).")
                                )
                            }

                            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                                utteranceId?.let { _events.tryEmit(TtsEvent.SpeechDone(it)) }
                            }
                        })
                        _isInitialized.value = true
                        _events.tryEmit(TtsEvent.Ready)
                    }
                } else {
                    _isInitialized.value = false
                    _events.tryEmit(TtsEvent.Error("Text-to-speech initialization failed."))
                }
            }
        } catch (e: Exception) {
            isInitializing = false
            _isInitialized.value = false
            _events.tryEmit(
                TtsEvent.Error("Text-to-speech unavailable: ${e.message ?: "Unknown error"}")
            )
        }
    }

    override fun updateConfig(rate: Float, volume: Float) {
        speechRate = rate.coerceIn(0.5f, 2.0f)
        speechVolume = volume.coerceIn(0.0f, 1.0f)
        try {
            tts?.setSpeechRate(speechRate)
        } catch (_: Exception) {
            // Engine may not be ready yet
        }
    }

    override fun speak(text: String): String? {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return null
        val engine = tts
        if (engine == null || !_isInitialized.value) {
            _events.tryEmit(TtsEvent.Error("Text-to-speech engine is not initialized."))
            return null
        }

        val utteranceId = UUID.randomUUID().toString()
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, speechVolume)
        }

        val result = try {
            engine.setSpeechRate(speechRate)
            engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        } catch (e: Exception) {
            _events.tryEmit(
                TtsEvent.Error("Failed to speak response: ${e.message ?: "Unknown error"}")
            )
            return null
        }

        return if (result == TextToSpeech.SUCCESS) {
            utteranceId
        } else {
            _events.tryEmit(TtsEvent.Error("Could not queue text-to-speech output."))
            null
        }
    }

    override fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
            // Ignore shutdown races
        }
    }

    override fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
            // Ignore shutdown races
        } finally {
            tts = null
            _isInitialized.value = false
            isInitializing = false
        }
    }
}
