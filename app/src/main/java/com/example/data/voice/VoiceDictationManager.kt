package com.example.data.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class VoiceLanguageOption(
    val tag: String,
    val label: String
)

enum class DictationState {
    IDLE,
    LISTENING,
    PAUSED
}

data class VoiceUiState(
    val dictationState: DictationState = DictationState.IDLE,
    val partialTranscript: String = "",
    val rmsDb: Float = 0f,
    val isAvailable: Boolean = true,
    val errorMessage: String? = null
)

class VoiceDictationManager(private val context: Context) {
    private val _state = MutableStateFlow(
        VoiceUiState(isAvailable = SpeechRecognizer.isRecognitionAvailable(context))
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private val _finalizedSegments = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val finalizedSegments: SharedFlow<String> = _finalizedSegments.asSharedFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var continuousMode: Boolean = true
    private var currentLanguageTag: String = "en-US"
    private var shouldKeepListening: Boolean = false

    fun start(languageTag: String, continuous: Boolean) {
        currentLanguageTag = languageTag
        continuousMode = continuous
        shouldKeepListening = true

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.update {
                it.copy(
                    isAvailable = false,
                    dictationState = DictationState.IDLE,
                    errorMessage = "Speech recognition service is unavailable on this device."
                )
            }
            return
        }

        _state.update { it.copy(dictationState = DictationState.LISTENING, errorMessage = null) }
        beginSession()
    }

    fun pause() {
        shouldKeepListening = false
        runCatching { speechRecognizer?.stopListening() }
        _state.update {
            it.copy(
                dictationState = DictationState.PAUSED,
                partialTranscript = "",
                rmsDb = 0f
            )
        }
    }

    fun resume() {
        start(currentLanguageTag, continuousMode)
    }

    fun stop() {
        shouldKeepListening = false
        runCatching { speechRecognizer?.cancel() }
        _state.update {
            it.copy(
                dictationState = DictationState.IDLE,
                partialTranscript = "",
                rmsDb = 0f,
                errorMessage = null
            )
        }
    }

    fun destroy() {
        shouldKeepListening = false
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }

    private fun ensureRecognizer(): SpeechRecognizer {
        val existing = speechRecognizer
        if (existing != null) return existing
        val created = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
        created.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.update { it.copy(dictationState = DictationState.LISTENING, errorMessage = null) }
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                _state.update { it.copy(rmsDb = rmsdB.coerceIn(0f, 12f)) }
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _state.update { it.copy(rmsDb = 0f) }
            }

            override fun onError(error: Int) {
                val message = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> null
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech service network timeout"
                    else -> "Speech recognizer code $error"
                }

                if (shouldKeepListening && continuousMode &&
                    (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                ) {
                    beginSession()
                } else {
                    shouldKeepListening = false
                    _state.update {
                        it.copy(
                            dictationState = DictationState.IDLE,
                            partialTranscript = "",
                            rmsDb = 0f,
                            errorMessage = message
                        )
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull()?.trim().orEmpty()
                _state.update { it.copy(partialTranscript = "") }
                if (spoken.isNotEmpty()) {
                    _finalizedSegments.tryEmit(spoken)
                }
                if (shouldKeepListening && continuousMode) {
                    beginSession()
                } else {
                    shouldKeepListening = false
                    _state.update { it.copy(dictationState = DictationState.IDLE, rmsDb = 0f) }
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotEmpty()) {
                    _state.update { it.copy(partialTranscript = partial) }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        speechRecognizer = created
        return created
    }

    private fun beginSession() {
        val recognizer = ensureRecognizer()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLanguageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, currentLanguageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { recognizer.startListening(intent) }.onFailure { err ->
            shouldKeepListening = false
            _state.update {
                it.copy(
                    dictationState = DictationState.IDLE,
                    errorMessage = err.message ?: "Unable to start speech recognition"
                )
            }
        }
    }

    companion object {
        val defaultLanguages = listOf(
            VoiceLanguageOption("en-US", "English (US)"),
            VoiceLanguageOption("en-IN", "English (India)"),
            VoiceLanguageOption("kn-IN", "Kannada (ಕನ್ನಡ)"),
            VoiceLanguageOption("hi-IN", "Hindi (हिन्दी)"),
            VoiceLanguageOption("ur-IN", "Urdu (اردو)"),
            VoiceLanguageOption("ta-IN", "Tamil (தமிழ்)"),
            VoiceLanguageOption("te-IN", "Telugu (తెలుగు)"),
            VoiceLanguageOption("ml-IN", "Malayalam (മലയാളം)"),
            VoiceLanguageOption("es-ES", "Spanish"),
            VoiceLanguageOption("fr-FR", "French"),
            VoiceLanguageOption("de-DE", "German")
        )
    }
}
