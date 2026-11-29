package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import com.example.model.AssistantMode
import com.example.model.VerityMood
import java.util.Locale

private const val TAG = "VoiceController"

class VoiceController(
    private val context: Context,
    private val onPartialSpeech: (String) -> Unit,
    private val onFinalSpeech: (String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onVoiceError: (String) -> Unit
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale.US)
                if (result == TextToSpeech.LANG_MISSING_DATA ||
                    result == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    tts?.setLanguage(Locale.ENGLISH)
                }
                isTtsReady = true
            } else {
                Log.w(TAG, "TextToSpeech init failed with status=$status")
            }
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    fun startListening() {
        stopSpeaking()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onListeningChanged(false)
            onVoiceError("Speech recognition service is unavailable on this device.")
            return
        }

        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onListeningChanged(true)
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    onListeningChanged(false)
                }

                override fun onError(error: Int) {
                    onListeningChanged(false)
                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error during voice recognition."
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that, please try speaking again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard, please try again."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Microphone is busy, please try again in a moment."
                        else -> "Voice input error ($error)."
                    }
                    onVoiceError(message)
                }

                override fun onResults(results: Bundle?) {
                    onListeningChanged(false)
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!spoken.isNullOrEmpty()) {
                        onFinalSpeech(spoken)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!partial.isNullOrEmpty()) {
                        onPartialSpeech(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toLanguageTag())
            }
            recognizer.startListening(intent)
            onListeningChanged(true)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start speech recognizer", e)
            onListeningChanged(false)
            onVoiceError(e.localizedMessage ?: "Could not start voice input.")
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping speech recognizer", e)
        }
        onListeningChanged(false)
    }

    fun speak(text: String, mode: AssistantMode, mood: VerityMood) {
        if (!isTtsReady || text.isBlank()) return
        try {
            when (mode) {
                AssistantMode.SIMPLE_AI -> {
                    tts?.setPitch(1.0f)
                    tts?.setSpeechRate(1.0f)
                }
                AssistantMode.VERITY -> {
                    when (mood) {
                        VerityMood.HAPPY -> {
                            tts?.setPitch(1.12f)
                            tts?.setSpeechRate(1.02f)
                        }
                        VerityMood.FRIENDLY -> {
                            tts?.setPitch(1.04f)
                            tts?.setSpeechRate(1.0f)
                        }
                        VerityMood.ANNOYED -> {
                            tts?.setPitch(0.92f)
                            tts?.setSpeechRate(1.05f)
                        }
                        VerityMood.ANGRY -> {
                            tts?.setPitch(0.80f)
                            tts?.setSpeechRate(1.12f)
                        }
                    }
                }
            }
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "verity_utterance_${System.currentTimeMillis()}")
        } catch (e: Exception) {
            Log.w(TAG, "TTS speak failed", e)
        }
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "TTS stop failed", e)
        }
    }

    fun release() {
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (e: Exception) {
            Log.w(TAG, "SpeechRecognizer destroy failed", e)
        }
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
        } catch (e: Exception) {
            Log.w(TAG, "TTS shutdown failed", e)
        }
    }
}
