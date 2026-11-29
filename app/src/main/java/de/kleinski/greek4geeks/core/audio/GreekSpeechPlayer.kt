package de.kleinski.greek4geeks.core.audio

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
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
    private var greekVoices: List<Voice> = emptyList()
    private var dialogueQueue: ArrayDeque<Pair<Int, String>> = ArrayDeque()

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
                discoverGreekVoices()
                setupUtteranceListener()
                TtsAvailability.READY
            }
            else -> TtsAvailability.GREEK_VOICE_MISSING
        }
    }

    private fun discoverGreekVoices() {
        val all = runCatching { tts?.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val elOffline = all.filter { it.locale.language == "el" && !it.isNetworkConnectionRequired }
        val elAny = all.filter { it.locale.language == "el" }
        greekVoices = (if (elOffline.size >= 2) elOffline else elAny)
            .sortedBy { it.name }
    }

    private fun setupUtteranceListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                if (utteranceId?.startsWith("dlg_") == true) {
                    playNextDialogueLine()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                dialogueQueue.clear()
            }
        })
    }

    fun setSpeechRate(rate: Float) {
        speechRate = rate.coerceIn(0.6f, 1.3f)
        tts?.setSpeechRate(speechRate)
    }

    fun stop() {
        dialogueQueue.clear()
        tts?.stop()
    }

    /**
     * Speaks Modern Greek text via Android TTS (el-GR).
     * speakerIndex = 0 (Speaker A) or 1 (Speaker B) selects distinct voices or pitch.
     */
    fun speak(
        greekText: String,
        @Suppress("UNUSED_PARAMETER") audioRef: String? = null,
        speakerIndex: Int = 0
    ) {
        dialogueQueue.clear()
        val clean = greekText.replace("___", "").trim()
        if (clean.isEmpty() || _availability.value != TtsAvailability.READY) return
        applySpeakerStyle(speakerIndex)
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "g4g_${System.currentTimeMillis()}")
    }

    /**
     * Speaks a multi-speaker dialogue sequentially with distinct voices/pitches.
     */
    fun speakDialogue(lines: List<Pair<Int, String>>) {
        if (_availability.value != TtsAvailability.READY || lines.isEmpty()) return
        dialogueQueue.clear()
        lines.forEach { (idx, text) ->
            val clean = text.trim()
            if (clean.isNotEmpty()) dialogueQueue.addLast(idx to clean)
        }
        playNextDialogueLine()
    }

    private fun playNextDialogueLine() {
        val next = dialogueQueue.removeFirstOrNull() ?: return
        val (speakerIdx, text) = next
        applySpeakerStyle(speakerIdx)
        tts?.playSilentUtterance(220L, TextToSpeech.QUEUE_FLUSH, "pause_${System.currentTimeMillis()}")
        tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "dlg_${System.currentTimeMillis()}")
    }

    private fun applySpeakerStyle(speakerIndex: Int) {
        val engine = tts ?: return
        if (greekVoices.size >= 2) {
            engine.voice = greekVoices[speakerIndex % greekVoices.size]
            engine.setPitch(1.0f)
        } else {
            // Subtle pitch differentiation when only 1 offline Greek voice is installed
            engine.setPitch(if (speakerIndex % 2 == 0) 0.94f else 1.12f)
        }
        engine.setSpeechRate(speechRate)
    }

    fun shutdown() {
        dialogueQueue.clear()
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
