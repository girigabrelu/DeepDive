package com.deep.dive.domain.voice

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Events emitted by any speech recognition backend (Android SpeechRecognizer in V1.0,
 * or offline STT engines such as Whisper/Vosk in future versions).
 */
sealed interface SpeechEvent {
    data object ReadyForSpeech : SpeechEvent
    data object BeginningOfSpeech : SpeechEvent
    data object EndOfSpeech : SpeechEvent
    data class PartialResult(val text: String) : SpeechEvent
    data class FinalResult(val text: String) : SpeechEvent
    data class Error(
        val code: Int,
        val message: String,
        val isRecoverable: Boolean
    ) : SpeechEvent
}

/**
 * Clean STT abstraction so V1.0 Android SpeechRecognizer can be swapped or complemented
 * with an offline recognition engine in future versions without modifying the agent layer.
 */
interface SpeechRecognizerEngine {
    val events: SharedFlow<SpeechEvent>
    val isAvailable: StateFlow<Boolean>

    fun checkAvailability(): Boolean
    fun setLanguage(languageTag: String)
    fun startListening()
    fun stopListening()
    fun cancel()
    fun release()
}
