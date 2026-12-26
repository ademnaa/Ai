package com.example.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlin.math.max
import kotlin.math.min

sealed interface SpeechEvent {
    data object Ready : SpeechEvent
    data class RmsChanged(val normalizedLevel: Float) : SpeechEvent
    data class PartialAlternatives(val candidates: List<String>) : SpeechEvent
    data class FinalAlternatives(val candidates: List<String>) : SpeechEvent
    data class Error(val errorCode: Int, val isFatal: Boolean) : SpeechEvent
}

/**
 * Enhanced continuous Arabic SpeechRecognizer wrapper (ar-SA) with:
 * - Up to 8 recognition hypotheses for much sharper Quranic verse matching
 * - Longer, recitation-friendly silence tolerances so verses aren't cut off mid-breath
 * - Smart auto-restart with recognizer recreation on stuck/busy states
 * - Configurable sensitivity presets (0 = balanced, 1 = tolerant for Quran pauses, 2 = fast/strict)
 */
class SpeechRecognitionManager(
    context: Context,
    private val onEvent: (SpeechEvent) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var shouldKeepListening = false
    private var consecutiveErrors = 0
    private var sensitivityLevel = 1

    private val restartRunnable = Runnable {
        if (shouldKeepListening) {
            startInternal()
        }
    }

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun setSensitivity(level: Int) {
        sensitivityLevel = level.coerceIn(0, 2)
    }

    fun startListening() {
        mainHandler.post {
            shouldKeepListening = true
            consecutiveErrors = 0
            startInternal()
        }
    }

    fun stopListening() {
        mainHandler.post {
            shouldKeepListening = false
            mainHandler.removeCallbacks(restartRunnable)
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.cancel() }
        }
    }

    fun destroy() {
        mainHandler.post {
            shouldKeepListening = false
            mainHandler.removeCallbacks(restartRunnable)
            runCatching { recognizer?.destroy() }
            recognizer = null
        }
    }

    private fun recreateRecognizer() {
        runCatching { recognizer?.destroy() }
        recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
            setRecognitionListener(listener)
        }
    }

    private fun startInternal() {
        if (!isAvailable()) {
            shouldKeepListening = false
            onEvent(SpeechEvent.Error(SpeechRecognizer.ERROR_CLIENT, isFatal = true))
            return
        }

        if (recognizer == null) {
            recreateRecognizer()
        }

        val (completeSilence, possibleSilence, minLength) = when (sensitivityLevel) {
            2 -> Triple(1900L, 1400L, 1000L) // Fast/strict
            0 -> Triple(2600L, 1900L, 1400L) // Balanced
            else -> Triple(3400L, 2400L, 1800L) // Tolerant for Madd & breath pauses
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 8)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, completeSilence)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, possibleSilence)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, minLength)
        }

        runCatching {
            recognizer?.startListening(intent)
        }.onFailure {
            recreateRecognizer()
            runCatching { recognizer?.startListening(intent) }.onFailure {
                shouldKeepListening = false
                onEvent(SpeechEvent.Error(SpeechRecognizer.ERROR_CLIENT, isFatal = true))
            }
        }
    }

    private fun scheduleRestart(delayMs: Long = 120L) {
        mainHandler.removeCallbacks(restartRunnable)
        if (shouldKeepListening) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            consecutiveErrors = 0
            onEvent(SpeechEvent.Ready)
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = min(1f, max(0f, (rmsdB + 2f) / 11f))
            onEvent(SpeechEvent.RmsChanged(normalized))
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() = Unit

        override fun onError(error: Int) {
            val isSoftTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT

            val isFatal = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                error == SpeechRecognizer.ERROR_AUDIO

            val isNetwork = error == SpeechRecognizer.ERROR_NETWORK ||
                error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT

            if (isSoftTimeout && shouldKeepListening) {
                consecutiveErrors++
                val delay = min(500L, 120L + (consecutiveErrors * 40L))
                if (consecutiveErrors <= 30) {
                    scheduleRestart(delay)
                    return
                }
            }

            if ((error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || error == SpeechRecognizer.ERROR_CLIENT) &&
                shouldKeepListening && consecutiveErrors < 6
            ) {
                consecutiveErrors++
                recreateRecognizer()
                scheduleRestart(280L)
                return
            }

            if (isNetwork && shouldKeepListening && consecutiveErrors < 3) {
                consecutiveErrors++
                onEvent(SpeechEvent.Error(error, isFatal = false))
                scheduleRestart(900L)
                return
            }

            if (isFatal || isNetwork || consecutiveErrors > 30) {
                shouldKeepListening = false
            }

            onEvent(SpeechEvent.Error(error, isFatal = isFatal || isNetwork || !shouldKeepListening))
            if (shouldKeepListening) {
                scheduleRestart(260L)
            }
        }

        override fun onResults(results: Bundle?) {
            val list = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()

            if (list.isNotEmpty()) {
                consecutiveErrors = 0
                onEvent(SpeechEvent.FinalAlternatives(list))
            }
            if (shouldKeepListening) {
                scheduleRestart(90L)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val list = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()

            if (list.isNotEmpty()) {
                onEvent(SpeechEvent.PartialAlternatives(list))
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
