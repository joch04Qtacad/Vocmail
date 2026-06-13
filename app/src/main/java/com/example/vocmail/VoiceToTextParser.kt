package com.example.vocmail

import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class VoiceToTextParserState(
    val isSpeaking: Boolean = false,
    val spokenText: String = "",
    val error: String? = null
)

class VoiceToTextParser(
    private val app: Application
) : RecognitionListener {

    private val _state = MutableStateFlow(VoiceToTextParserState())
    val state = _state.asStateFlow()

    private val recognizer = SpeechRecognizer.createSpeechRecognizer(app)
    private val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var isMuted = false
    private val originalVolumes = mutableMapOf<Int, Int>()

    fun startListening(languageCode: String = "fr-FR", muteBip: Boolean = false) {
        Log.d("VocMail", "startListening: muteBip=$muteBip")
        _state.update { VoiceToTextParserState(isSpeaking = true) }

        if (!SpeechRecognizer.isRecognitionAvailable(app)) {
            _state.update { it.copy(error = "Reconnaissance vocale non disponible") }
            return
        }

        if (muteBip) {
            try {
                isMuted = true
                val streams = intArrayOf(
                    AudioManager.STREAM_SYSTEM,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.STREAM_NOTIFICATION
                )
                streams.forEach { stream ->
                    originalVolumes[stream] = audioManager.getStreamVolume(stream)
                    audioManager.setStreamVolume(stream, 0, 0)
                }
            } catch (e: Exception) {
                Log.e("VocMail", "Error muting", e)
            }
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageCode)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }

        recognizer.setRecognitionListener(this)
        recognizer.startListening(intent)
    }

    fun stopListening() {
        _state.update { it.copy(isSpeaking = false) }
        recognizer.stopListening()
    }

    fun destroy() {
        recognizer.destroy()
    }

    private fun unmute() {
        if (isMuted) {
            Log.d("VocMail", "Restoring volumes")
            try {
                originalVolumes.forEach { (stream, volume) ->
                    audioManager.setStreamVolume(stream, volume, 0)
                }
                originalVolumes.clear()
            } catch (e: Exception) {
                Log.e("VocMail", "Error unmuting", e)
            }
            isMuted = false
        }
    }

    override fun onReadyForSpeech(params: Bundle?) {
        Log.d("VocMail", "onReadyForSpeech")
        _state.update { it.copy(error = null) }
        // On attend que le "bip" de départ soit passé
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            unmute()
        }, 800)
    }

    override fun onBeginningOfSpeech() {
        Log.d("VocMail", "onBeginningOfSpeech")
    }
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {
        _state.update { it.copy(isSpeaking = false) }
    }

    override fun onError(error: Int) {
        Log.d("VocMail", "onError: $error")
        unmute()
        if (error == SpeechRecognizer.ERROR_CLIENT) return
        _state.update { it.copy(error = "Erreur dictée: $error", isSpeaking = false) }
    }

    override fun onResults(results: Bundle?) {
        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.getOrNull(0)?.let { result ->
            _state.update { it.copy(spokenText = result) }
        }
    }

    override fun onPartialResults(partialResults: Bundle?) {
        partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.getOrNull(0)?.let { result ->
            _state.update { it.copy(spokenText = result) }
        }
    }

    override fun onEvent(eventType: Int, params: Bundle?) {}
}
