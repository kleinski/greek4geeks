package de.kleinski.greek4geeks.core.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SpeechListenState {
    data object Idle : SpeechListenState
    data object Listening : SpeechListenState
    data class Recognized(val text: String) : SpeechListenState
    data class Error(val message: String) : SpeechListenState
}

/**
 * Lightweight wrapper around Android's built-in SpeechRecognizer configured for Modern Greek (el-GR).
 * Must be created/started on the main thread (Compose UI).
 */
class GreekSpeechRecognizer(private val context: Context) {

    private val _state = MutableStateFlow<SpeechListenState>(SpeechListenState.Idle)
    val state: StateFlow<SpeechListenState> = _state.asStateFlow()

    private var recognizer: SpeechRecognizer? = null

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening() {
        if (!isAvailable()) {
            _state.value = SpeechListenState.Error("Spracherkennung ist auf diesem Gerät nicht verfügbar.")
            return
        }
        destroy()
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.value = SpeechListenState.Listening
            }

            override fun onBeginningOfSpeech() {
                _state.value = SpeechListenState.Listening
            }

            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Mikrofon-Fehler."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon-Berechtigung fehlt."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Netzwerk-Zeitüberschreitung (oder Offline-Sprachpaket fehlt)."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Nichts verstanden – bitte deutlich auf Griechisch nachsprechen."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Keine Sprache erkannt – bitte nochmal tippen."
                    else -> "Spracherkennung konnte nicht abgeschlossen werden (Code $error)."
                }
                _state.value = SpeechListenState.Error(msg)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull()?.trim()
                if (!best.isNullOrEmpty()) {
                    _state.value = SpeechListenState.Recognized(best)
                } else {
                    _state.value = SpeechListenState.Error("Nichts verstanden – bitte nochmal versuchen.")
                }
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "el-GR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "el-GR")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, "el-GR")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        _state.value = SpeechListenState.Listening
        sr.startListening(intent)
    }

    fun stop() {
        runCatching { recognizer?.stopListening() }
    }

    fun reset() {
        _state.value = SpeechListenState.Idle
    }

    fun destroy() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }
}
