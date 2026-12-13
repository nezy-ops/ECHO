package com.nezyops.echo.core

import android.Manifest
import android.content.Context
import android.content.Intent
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
import java.util.Locale

enum class VoicePhase { Idle, Listening, Speaking }

/**
 * Real Android voice engine (Stage 3):
 * - Speech-to-text via [SpeechRecognizer] (Android's own speech service).
 * - Text-to-speech via [TextToSpeech].
 * Never pretends to work: every missing permission / unavailable service is
 * reported through [errors] as a plain, recoverable message.
 */
class AndroidVoiceEngine(private val appCtx: Context) {

    val phase = MutableStateFlow(VoicePhase.Idle)
    val partials = MutableStateFlow("")
    val ttsReady = MutableStateFlow(false)
    val voices = MutableStateFlow<List<String>>(emptyList())
    val results = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val errors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val utteranceDone = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var speechRate = 1.0f
    private var voiceName: String? = null

    init { initTts() }

    private fun initTts() {
        val engineTts = TextToSpeech(appCtx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady.value = true
                try {
                    tts?.setLanguage(Locale.getDefault())
                    voices.value = tts?.voices?.map { it.name }?.sorted() ?: emptyList()
                    applyVoice()
                } catch (_: Exception) { }
            } else {
                ttsReady.value = false
                errors.tryEmit("Text-to-speech isn't available on this device, so spoken replies are off. You can still type and talk with the mic if speech recognition works.")
            }
        }
        tts = engineTts
        engineTts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                phase.value = VoicePhase.Speaking
            }
            override fun onDone(utteranceId: String?) {
                if (phase.value == VoicePhase.Speaking) phase.value = VoicePhase.Idle
                utteranceDone.tryEmit(Unit)
            }
            override fun onError(utteranceId: String?) {
                if (phase.value == VoicePhase.Speaking) phase.value = VoicePhase.Idle
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                onError(utteranceId)
            }
        })
    }

    fun setSpeechRate(rate: Float) {
        speechRate = rate.coerceIn(0.5f, 2.0f)
        try { tts?.setSpeechRate(speechRate) } catch (_: Exception) { }
    }

    fun setVoiceName(name: String?) {
        voiceName = name
        applyVoice()
    }

    private fun applyVoice() {
        val engineTts = tts ?: return
        try {
            engineTts.setSpeechRate(speechRate)
            val wanted = voiceName
            if (!wanted.isNullOrBlank()) {
                engineTts.voices?.firstOrNull { it.name == wanted }?.let { engineTts.voice = it }
            }
        } catch (_: Exception) { }
    }

    fun speak(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val engineTts = tts
        if (engineTts == null || !ttsReady.value) {
            errors.tryEmit("Text-to-speech isn't ready yet (or isn't available on this device), so ECHO can't speak this reply. Turn Auto-speak off in Settings if you only want to read replies.")
            return
        }
        applyVoice()
        val result = try {
            engineTts.speak(clean.take(2500), TextToSpeech.QUEUE_FLUSH, null, "echo-" + System.currentTimeMillis())
        } catch (_: Exception) { TextToSpeech.ERROR }
        if (result == TextToSpeech.ERROR) {
            phase.value = VoicePhase.Idle
            errors.tryEmit("ECHO couldn't speak that reply. Check Android text-to-speech in system Settings, or turn Auto-speak off.")
        }
    }

    fun stopSpeaking() {
        try { tts?.stop() } catch (_: Exception) { }
        if (phase.value == VoicePhase.Speaking) phase.value = VoicePhase.Idle
    }

    fun startListening() {
        if (phase.value == VoicePhase.Listening) return
        if (ContextCompat.checkSelfPermission(appCtx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            errors.tryEmit("Microphone permission needed for voice. Tap the mic and allow it, or grant it in Android Settings > Apps > ECHO > Permissions.")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(appCtx)) {
            errors.tryEmit("Speech recognition not available on this device. You can still type messages.")
            return
        }
        stopSpeaking()
        try {
            if (recognizer == null) recognizer = SpeechRecognizer.createSpeechRecognizer(appCtx)
            recognizer?.setRecognitionListener(recognitionListener)
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toString())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Listening...")
            }
            partials.value = ""
            phase.value = VoicePhase.Listening
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            phase.value = VoicePhase.Idle
            errors.tryEmit("Couldn't start listening: " + (e.message ?: "speech service unavailable") + ". Tap the mic to try again.")
        }
    }

    fun cancelListening() {
        try { recognizer?.cancel() } catch (_: Exception) { }
        if (phase.value == VoicePhase.Listening) phase.value = VoicePhase.Idle
    }

    fun stopAll() {
        cancelListening()
        stopSpeaking()
        partials.value = ""
    }

    fun shutdown() {
        stopAll()
        try { recognizer?.destroy() } catch (_: Exception) { }
        recognizer = null
        try { tts?.stop(); tts?.shutdown() } catch (_: Exception) { }
        tts = null
        ttsReady.value = false
    }

    private fun mapError(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Tap the mic and try again, a bit closer to the phone."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't hear anything that time. Tap the mic and try again."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed for voice. Allow it in Android Settings > Apps > ECHO > Permissions, then tap the mic again."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Speech recognition needed the network on this device and it failed. Check your connection, or type your message instead."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognition is busy right now. Wait a second and tap the mic again."
        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error. Tap the mic to try again, or type your message."
        SpeechRecognizer.ERROR_SERVER -> "The speech service hit an error. Tap the mic to try again, or type your message."
        SpeechRecognizer.ERROR_CLIENT -> "The speech service had a problem starting. Tap the mic to try again."
        else -> "Voice recognition failed. You can tap the mic to try again, or type your message."
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { }
        override fun onBeginningOfSpeech() { }
        override fun onRmsChanged(rmsdB: Float) { }
        override fun onBufferReceived(buffer: ByteArray?) { }
        override fun onEndOfSpeech() { }
        override fun onPartialResults(partialResults: Bundle?) {
            val texts = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val text = texts?.firstOrNull()?.trim()
            if (!text.isNullOrBlank()) partials.value = text
        }
        override fun onResults(resultsBundle: Bundle?) {
            val texts = resultsBundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val text = texts?.firstOrNull()?.trim()
            partials.value = ""
            phase.value = VoicePhase.Idle
            if (text.isNullOrBlank()) {
                errors.tryEmit("No speech detected. Tap the mic and try again.")
            } else {
                results.tryEmit(text)
            }
        }
        override fun onError(error: Int) {
            partials.value = ""
            phase.value = VoicePhase.Idle
            errors.tryEmit(mapError(error))
        }
        override fun onEvent(eventType: Int, params: Bundle?) { }
    }
}
