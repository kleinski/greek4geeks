package de.kleinski.greek4geeks.core.audio

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class TtsAvailability {
    INITIALIZING,
    READY,
    GREEK_VOICE_MISSING,
    UNAVAILABLE
}

class GreekSpeechPlayer(context: Context) : TextToSpeech.OnInitListener {

    private val _availability = MutableStateFlow(TtsAvailability.INITIALIZING)
    val availability: StateFlow<TtsAvailability> = _availability.asStateFlow()

    private var tts: TextToSpeech? = null
    private var speechRate: Float = 0.92f

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            _availability.value = TtsAvailability.UNAVAILABLE
            return
        }
        val greek = Locale("el", "GR")
        val langResult = tts?.setLanguage(greek) ?: TextToSpeech.LANG_NOT_SUPPORTED
        _availability.value = when (langResult) {
            TextToSpeech.LANG_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE -> {
                tts?.setSpeechRate(speechRate)
                TtsAvailability.READY
            }
            TextToSpeech.LANG_MISSING_DATA -> TtsAvailability.GREEK_VOICE_MISSING
            else -> TtsAvailability.GREEK_VOICE_MISSING
        }
    }

    fun setSpeechRate(rate: Float) {
        speechRate = rate.coerceIn(0.6f, 1.3f)
        tts?.setSpeechRate(speechRate)
    }

    /**
     * Speaks Modern Greek text via Android TTS (el-GR).
     * audioRef is reserved for future bundled/remote .ogg recordings.
     */
    fun speak(greekText: String, @Suppress("UNUSED_PARAMETER") audioRef: String? = null) {
        val clean = greekText.replace("___", "").trim()
        if (clean.isEmpty()) return
        if (_availability.value == TtsAvailability.READY) {
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "g4g_${System.currentTimeMillis()}")
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}

class SfxPlayer {
    private var toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, 40)
    }.getOrNull()

    fun playCorrect(enabled: Boolean) {
        if (!enabled) return
        runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 90) }
    }

    fun playWrong(enabled: Boolean) {
        if (!enabled) return
        runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_NACK, 130) }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }
}
