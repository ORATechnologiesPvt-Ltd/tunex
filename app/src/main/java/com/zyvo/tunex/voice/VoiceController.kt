package com.zyvo.tunex.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/** Modular speech input/output. All states are exposed to the UI. */
class VoiceController(private val context: Context) {
    private val _listening = MutableStateFlow(false)
    val listening: StateFlow<Boolean> = _listening
    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking
    private val _transcript = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val transcript: SharedFlow<String> = _transcript
    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val errors: SharedFlow<String> = _errors

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    fun canListen(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun startListening() {
        if (!canListen()) {
            _errors.tryEmit("Microphone permission is not granted")
            return
        }
        stopListening()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() { _listening.compareAndSet(true, false) }
                override fun onError(error: Int) {
                    _listening.value = false
                    _errors.tryEmit("Speech recognition error: $error")
                }
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    _listening.value = false
                    if (text.isNotBlank()) _transcript.tryEmit(text)
                }
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            })
        }
        _listening.value = SpeechRecognizer.isRecognitionAvailable(context)
    }

    fun stopListening() {
        recognizer?.stopListening()
        recognizer?.destroy()
        recognizer = null
        _listening.value = false
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        if (tts == null) {
            ttsReady = false
            tts = TextToSpeech(context.applicationContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) speakNow(text) else _errors.tryEmit("Text-to-speech unavailable")
                Unit
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) { _speaking.compareAndSet(false, true) }
                override fun onDone(utteranceId: String?) { _speaking.compareAndSet(true, false) }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) { _speaking.compareAndSet(true, false) }
            })
        } else if (ttsReady) speakNow(text)
    }

    private fun speakNow(text: String) {
        val result = tts?.speak(text.take(600), TextToSpeech.QUEUE_FLUSH, Bundle(), "tunex-${System.currentTimeMillis()}")
        if (result != TextToSpeech.SUCCESS) _errors.tryEmit("Could not speak the response")
    }

    fun stopSpeaking() {
        tts?.stop()
        _speaking.value = false
    }

    fun destroy() {
        stopListening()
        tts?.shutdown()
        tts = null
    }
}

private fun Intent(action: String): android.content.Intent = android.content.Intent(action)
