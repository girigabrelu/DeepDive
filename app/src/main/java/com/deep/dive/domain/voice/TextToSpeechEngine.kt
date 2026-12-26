package com.deep.dive.domain.voice

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Events emitted by the text-to-speech backend.
 */
sealed interface TtsEvent {
    data object Ready : TtsEvent
    data class SpeechStarted(val utteranceId: String) : TtsEvent
    data class SpeechDone(val utteranceId: String) : TtsEvent
    data class Error(val message: String) : TtsEvent
}

/**
 * Clean TTS abstraction so speech output remains decoupled from the session manager.
 */
interface TextToSpeechEngine {
    val events: SharedFlow<TtsEvent>
    val isInitialized: StateFlow<Boolean>

    fun initialize()
    fun updateConfig(rate: Float, volume: Float)
    fun speak(text: String): String?
    fun stop()
    fun release()
}
