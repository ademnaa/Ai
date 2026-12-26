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
 * Optimized continuous Arabic SpeechRecognizer wrapper (ar-SA) with top-5 hypotheses,
 * clean restart cadence, and reliable silence handling for seamless Quran recitation.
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

    private val restartRunnable = Runnable {
        if (shouldKeepListening) {
            startInternal()
        }
    }

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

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

    private fun startInternal() {
        if (!isAvailable()) {
            shouldKeepListening = false
            onEvent(SpeechEvent.Error(SpeechRecognizer.ERROR_CLIENT, isFatal = true))
            return
        }

        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(listener)
            }
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
        }

        runCatching {
            recognizer?.startListening(intent)
        }.onFailure {
            shouldKeepListening = false
            onEvent(SpeechEvent.Error(SpeechRecognizer.ERROR_CLIENT, isFatal = true))
        }
    }

    private fun scheduleRestart(delayMs: Long = 160L) {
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
            val normalized = min(1f, max(0f, (rmsdB + 2f) / 12f))
            onEvent(SpeechEvent.RmsChanged(normalized))
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() = Unit

        override fun onError(error: Int) {
            val isSoftTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT

            val isFatal = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                error == SpeechRecognizer.ERROR_AUDIO ||
                error == SpeechRecognizer.ERROR_NETWORK ||
                error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT

            if (isSoftTimeout && shouldKeepListening) {
                consecutiveErrors++
                val delay = min(600L, 180L + (consecutiveErrors * 60L))
                if (consecutiveErrors <= 15) {
                    scheduleRestart(delay)
                    return
                }
            }

            if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY && shouldKeepListening && consecutiveErrors < 5) {
                consecutiveErrors++
                runCatching { recognizer?.cancel() }
                scheduleRestart(380L)
                return
            }

            if (isFatal || consecutiveErrors > 15) {
                shouldKeepListening = false
            }

            onEvent(SpeechEvent.Error(error, isFatal = isFatal || !shouldKeepListening))
            if (shouldKeepListening) {
                scheduleRestart(320L)
            }
        }

        override fun onResults(results: Bundle?) {
            val list = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()

            if (list.isNotEmpty()) {
                onEvent(SpeechEvent.FinalAlternatives(list))
            }
            if (shouldKeepListening) {
                scheduleRestart(140L)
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
