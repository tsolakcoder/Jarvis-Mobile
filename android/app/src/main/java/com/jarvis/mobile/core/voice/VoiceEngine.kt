package com.jarvis.mobile.core.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class VoiceState(
    val listening: Boolean = false,
    val speaking: Boolean = false,
    val partialTranscript: String = "",
    val audioLevelRms: Float = 0f,
    val lastError: String? = null,
    val ttsReady: Boolean = false,
    val selectedVoiceName: String = "System default"
)

/**
 * Native Android SpeechRecognizer + TextToSpeech engine.
 * Supports English (en-US, prefers American English male voice if installed) and Greek (el-GR).
 * Push-to-talk only — never records continuously in the background.
 */
class VoiceEngine(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit
) : TextToSpeech.OnInitListener {

    private val _state = MutableStateFlow(VoiceState())
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = runCatching { TextToSpeech(context, this) }.getOrNull()

    var speechRate: Float = 1.0f
    var speechPitch: Float = 1.0f

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            _state.value = _state.value.copy(ttsReady = false, lastError = "TextToSpeech initialization failed.")
            return
        }
        val engine = tts ?: return
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _state.value = _state.value.copy(speaking = true)
            }

            override fun onDone(utteranceId: String?) {
                _state.value = _state.value.copy(speaking = false)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _state.value = _state.value.copy(speaking = false)
            }
        })
        configurePreferredVoice("en-US")
        _state.value = _state.value.copy(ttsReady = true)
    }

    fun configurePreferredVoice(languageTag: String) {
        val engine = tts ?: return
        val locale = Locale.forLanguageTag(languageTag)
        engine.language = locale
        val voices = engine.voices.orEmpty().filter { it.locale.language == locale.language }
        val preferred = if (locale.language == "en") {
            voices.firstOrNull {
                it.locale.country == "US" &&
                    (it.name.contains("male", ignoreCase = true) ||
                        it.name.contains("iol", ignoreCase = true) ||
                        it.name.contains("tpd", ignoreCase = true))
            } ?: voices.firstOrNull { it.locale.country == "US" }
            ?: voices.firstOrNull()
        } else {
            voices.firstOrNull()
        }
        if (preferred != null) {
            engine.voice = preferred
            _state.value = _state.value.copy(selectedVoiceName = preferred.name)
        }
    }

    fun startListening(languageTag: String = "en-US") {
        val available = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
        if (!available) {
            _state.value = _state.value.copy(
                listening = false,
                lastError = "Speech recognition service is not available on this device."
            )
            return
        }
        stopSpeaking()
        val started = runCatching {
            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(context).also {
                    it.setRecognitionListener(listener)
                }
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            _state.value = _state.value.copy(listening = true, partialTranscript = "", lastError = null)
            recognizer?.startListening(intent)
        }
        started.onFailure { err ->
            _state.value = _state.value.copy(
                listening = false,
                audioLevelRms = 0f,
                lastError = "Unable to start microphone: ${err.message ?: "speech service unavailable"}."
            )
        }
    }

    fun stopListening() {
        runCatching { recognizer?.stopListening() }
        _state.value = _state.value.copy(listening = false, audioLevelRms = 0f)
    }

    fun speak(text: String, languageTag: String = "en-US") {
        val engine = tts ?: return
        if (!_state.value.ttsReady || text.isBlank()) return
        runCatching {
            configurePreferredVoice(languageTag)
            engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.8f))
            engine.setPitch(speechPitch.coerceIn(0.6f, 1.6f))
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_${System.currentTimeMillis()}")
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        _state.value = _state.value.copy(speaking = false)
    }

    fun release() {
        runCatching { recognizer?.destroy() }
        recognizer = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _state.value = _state.value.copy(audioLevelRms = normalized)
        }

        override fun onEndOfSpeech() {
            _state.value = _state.value.copy(listening = false, audioLevelRms = 0f)
        }

        override fun onError(error: Int) {
            val msg = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Try again."
                SpeechRecognizer.ERROR_NETWORK -> "Network required for cloud speech recognition."
                else -> "Speech recognition error ($error)."
            }
            _state.value = _state.value.copy(listening = false, audioLevelRms = 0f, lastError = msg)
        }

        override fun onResults(results: Bundle?) {
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            _state.value = _state.value.copy(listening = false, audioLevelRms = 0f, partialTranscript = "")
            if (text.isNotEmpty()) {
                onFinalTranscript(text)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            _state.value = _state.value.copy(partialTranscript = text)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
