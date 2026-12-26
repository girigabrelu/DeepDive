package com.deep.dive.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.deep.dive.domain.voice.SpeechEvent
import com.deep.dive.domain.voice.SpeechRecognizerEngine
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Android [SpeechRecognizer] implementation of [SpeechRecognizerEngine].
 *
 * All platform SpeechRecognizer calls are marshalled onto the main thread as required
 * by Android's SpeechRecognizer API contract.
 */
class SpeechRecognizerManager(
    context: Context
) : SpeechRecognizerEngine {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var speechRecognizer: SpeechRecognizer? = null

    private val _events = MutableSharedFlow<SpeechEvent>(extraBufferCapacity = 32)
    override val events: SharedFlow<SpeechEvent> = _events.asSharedFlow()

    private val _isAvailable = MutableStateFlow(SpeechRecognizer.isRecognitionAvailable(appContext))
    override val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    @Volatile
    private var languageTag: String = Locale.getDefault().toLanguageTag()

    override fun setLanguage(languageTag: String) {
        this.languageTag = languageTag.trim().ifEmpty { Locale.getDefault().toLanguageTag() }
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _events.tryEmit(SpeechEvent.ReadyForSpeech)
        }

        override fun onBeginningOfSpeech() {
            _events.tryEmit(SpeechEvent.BeginningOfSpeech)
        }

        override fun onRmsChanged(rmsdB: Float) = Unit

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _events.tryEmit(SpeechEvent.EndOfSpeech)
        }

        override fun onError(error: Int) {
            val (message, recoverable) = mapError(error)
            _events.tryEmit(
                SpeechEvent.Error(
                    code = error,
                    message = message,
                    isRecoverable = recoverable
                )
            )
        }

        override fun onResults(results: Bundle?) {
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            _events.tryEmit(SpeechEvent.FinalResult(text))
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isNotEmpty()) {
                _events.tryEmit(SpeechEvent.PartialResult(text))
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    override fun checkAvailability(): Boolean {
        val available = SpeechRecognizer.isRecognitionAvailable(appContext)
        _isAvailable.value = available
        return available
    }

    override fun startListening() {
        runOnMain {
            if (!checkAvailability()) {
                _events.tryEmit(
                    SpeechEvent.Error(
                        code = -1,
                        message = "Speech recognition service is not available on this device.",
                        isRecoverable = false
                    )
                )
                return@runOnMain
            }

            try {
                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                        setRecognitionListener(recognitionListener)
                    }
                } else {
                    speechRecognizer?.cancel()
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                }

                speechRecognizer?.startListening(intent)
            } catch (e: SecurityException) {
                _events.tryEmit(
                    SpeechEvent.Error(
                        code = SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
                        message = "Microphone permission is required for speech recognition.",
                        isRecoverable = false
                    )
                )
            } catch (e: Exception) {
                _events.tryEmit(
                    SpeechEvent.Error(
                        code = -2,
                        message = "Could not start speech recognition: ${e.message ?: "Unknown error"}",
                        isRecoverable = false
                    )
                )
            }
        }
    }

    override fun stopListening() {
        runOnMain {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
                // Ignore platform teardown races
            }
        }
    }

    override fun cancel() {
        runOnMain {
            try {
                speechRecognizer?.cancel()
            } catch (_: Exception) {
                // Ignore platform teardown races
            }
        }
    }

    override fun release() {
        runOnMain {
            try {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            } catch (_: Exception) {
                // Ignore platform teardown races
            } finally {
                speechRecognizer = null
            }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun mapError(error: Int): Pair<String, Boolean> = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH ->
            "No speech detected. Please try speaking again." to true

        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "Listening timed out with no speech input." to true

        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
            "Speech recognizer is busy. Retrying shortly." to true

        SpeechRecognizer.ERROR_AUDIO ->
            "Audio recording error. Check microphone availability." to false

        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            "Microphone permission denied or revoked." to false

        SpeechRecognizer.ERROR_NETWORK ->
            "Network error. Speech recognition may require an internet connection." to false

        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Network timeout during speech recognition." to false

        SpeechRecognizer.ERROR_SERVER ->
            "Speech recognition service returned a server error." to false

        SpeechRecognizer.ERROR_CLIENT ->
            "Recognition session was interrupted." to false

        else ->
            "Speech recognition error (code $error)." to false
    }
}
