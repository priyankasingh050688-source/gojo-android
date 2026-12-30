package com.gojo.assistant.platform

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.gojo.assistant.domain.model.GojoLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class VoiceUiState(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val partialTranscript: String = "",
    val speechAvailable: Boolean = true,
    val ttsReady: Boolean = false,
    val lastError: String? = null,
)

class VoiceController(private val context: Context) {

    private val _state = MutableStateFlow(
        VoiceUiState(
            speechAvailable = SpeechRecognizer.isRecognitionAvailable(context),
        ),
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null

    @Volatile
    var lastTtsFinishedAtMillis: Long = 0L
        private set

    init {
        textToSpeech = TextToSpeech(context.applicationContext) { status ->
            val ready = status == TextToSpeech.SUCCESS
            if (ready) {
                textToSpeech?.language = Locale.forLanguageTag("en-IN")
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = true)
                    }

                    override fun onDone(utteranceId: String?) {
                        lastTtsFinishedAtMillis = System.currentTimeMillis()
                        _state.value = _state.value.copy(isSpeaking = false)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        lastTtsFinishedAtMillis = System.currentTimeMillis()
                        _state.value = _state.value.copy(isSpeaking = false)
                    }
                })
            }
            _state.value = _state.value.copy(ttsReady = ready)
        }
    }

    fun startListening(
        language: GojoLanguage,
        onFinalResult: (String) -> Unit,
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = _state.value.copy(
                speechAvailable = false,
                lastError = "Speech recognition service is unavailable on this device.",
            )
            return
        }

        // Barge-in: immediately stop speaking when the user starts talking
        stopSpeaking()
        stopListening()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.value = _state.value.copy(
                    isListening = true,
                    partialTranscript = "",
                    lastError = null,
                )
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _state.value = _state.value.copy(isListening = false)
            }

            override fun onError(error: Int) {
                val message = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Network timeout for speech recognizer."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard."
                    else -> "Speech recognizer error ($error)."
                }
                _state.value = _state.value.copy(
                    isListening = false,
                    partialTranscript = "",
                    lastError = message,
                )
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull()?.trim().orEmpty()
                _state.value = _state.value.copy(
                    isListening = false,
                    partialTranscript = "",
                )
                if (transcript.isNotEmpty()) {
                    onFinalResult(transcript)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _state.value = _state.value.copy(partialTranscript = partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocaleTag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        recognizer.startListening(intent)
    }

    fun stopListening() {
        runCatching { speechRecognizer?.stopListening() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        _state.value = _state.value.copy(isListening = false, partialTranscript = "")
    }

    fun speak(text: String, language: GojoLanguage) {
        val tts = textToSpeech ?: return
        if (!_state.value.ttsReady || text.isBlank()) return
        val locale = Locale.forLanguageTag(language.speechLocaleTag)
        if (tts.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE) {
            tts.language = locale
        }
        _state.value = _state.value.copy(isSpeaking = true)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "gojo_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        runCatching { textToSpeech?.stop() }
        lastTtsFinishedAtMillis = System.currentTimeMillis()
        _state.value = _state.value.copy(isSpeaking = false)
    }

    fun isInEchoCooldownWindow(windowMillis: Long = 1200L): Boolean {
        return _state.value.isSpeaking ||
            (System.currentTimeMillis() - lastTtsFinishedAtMillis) < windowMillis
    }

    fun clearError() {
        _state.value = _state.value.copy(lastError = null)
    }

    fun release() {
        stopListening()
        runCatching { textToSpeech?.shutdown() }
        textToSpeech = null
    }
}
