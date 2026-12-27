package com.example.speech

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlin.math.max
import kotlin.math.min

sealed interface SpeechEvent {
    data class Ready(val isOffline: Boolean = false) : SpeechEvent
    data object BeginningOfSpeech : SpeechEvent
    data object EndOfSpeech : SpeechEvent
    data class RmsChanged(val normalizedLevel: Float) : SpeechEvent
    data class PartialAlternatives(
        val candidates: List<String>,
        val isOffline: Boolean = false
    ) : SpeechEvent
    data class FinalAlternatives(
        val candidates: List<String>,
        val confidenceScores: List<Float> = emptyList(),
        val isOffline: Boolean = false
    ) : SpeechEvent
    data class Error(
        val errorCode: Int,
        val isFatal: Boolean,
        val isNetworkError: Boolean = false
    ) : SpeechEvent
}

/**
 * Enhanced Arabic SpeechRecognizer wrapper (ar-SA) supporting:
 * - Confidence score extraction (`EXTRA_CONFIDENCE_SCORES`)
 * - Push-to-Talk vs Auto-Continuous capture modes
 * - Automatic offline preference (`EXTRA_PREFER_OFFLINE`) when network is unavailable
 * - Up to 8 recognition hypotheses with Quran-friendly pause tolerances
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
    private var captureMode = VoiceCaptureMode.AUTO_CONTINUOUS
    private var preferOfflineFallback = false

    private val restartRunnable = Runnable {
        if (shouldKeepListening && captureMode == VoiceCaptureMode.AUTO_CONTINUOUS) {
            startInternal()
        }
    }

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun isNetworkConnected(): Boolean {
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun setSensitivity(level: Int) {
        sensitivityLevel = level.coerceIn(0, 2)
    }

    fun setCaptureMode(mode: VoiceCaptureMode) {
        captureMode = mode
    }

    fun startListening() {
        mainHandler.post {
            shouldKeepListening = captureMode == VoiceCaptureMode.AUTO_CONTINUOUS
            consecutiveErrors = 0
            preferOfflineFallback = !isNetworkConnected()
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

        val isOfflineNow = preferOfflineFallback || !isNetworkConnected()
        val (completeSilence, possibleSilence, minLength) = when {
            captureMode == VoiceCaptureMode.PUSH_TO_TALK -> Triple(1400L, 1000L, 500L)
            sensitivityLevel == 2 -> Triple(1900L, 1400L, 1000L)
            sensitivityLevel == 0 -> Triple(2600L, 1900L, 1400L)
            else -> Triple(3400L, 2400L, 1800L)
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 8)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, isOfflineNow)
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
        if (shouldKeepListening && captureMode == VoiceCaptureMode.AUTO_CONTINUOUS) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            consecutiveErrors = 0
            onEvent(SpeechEvent.Ready(isOffline = preferOfflineFallback || !isNetworkConnected()))
        }

        override fun onBeginningOfSpeech() {
            onEvent(SpeechEvent.BeginningOfSpeech)
        }

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = min(1f, max(0f, (rmsdB + 2f) / 11f))
            onEvent(SpeechEvent.RmsChanged(normalized))
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            onEvent(SpeechEvent.EndOfSpeech)
        }

        override fun onError(error: Int) {
            val isSoftTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT

            val isFatal = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                error == SpeechRecognizer.ERROR_AUDIO

            val isNetwork = error == SpeechRecognizer.ERROR_NETWORK ||
                error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT

            if (isNetwork) {
                preferOfflineFallback = true
            }

            if (captureMode == VoiceCaptureMode.PUSH_TO_TALK) {
                shouldKeepListening = false
                onEvent(SpeechEvent.Error(error, isFatal = true, isNetworkError = isNetwork))
                return
            }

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

            if (isNetwork && shouldKeepListening && consecutiveErrors < 2) {
                consecutiveErrors++
                onEvent(SpeechEvent.Error(error, isFatal = false, isNetworkError = true))
                scheduleRestart(800L)
                return
            }

            if (isFatal || isNetwork || consecutiveErrors > 30) {
                shouldKeepListening = false
            }

            onEvent(
                SpeechEvent.Error(
                    errorCode = error,
                    isFatal = isFatal || isNetwork || !shouldKeepListening,
                    isNetworkError = isNetwork
                )
            )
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
            val scores = results
                ?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                ?.toList()
                .orEmpty()

            if (list.isNotEmpty()) {
                consecutiveErrors = 0
                onEvent(
                    SpeechEvent.FinalAlternatives(
                        candidates = list,
                        confidenceScores = scores,
                        isOffline = preferOfflineFallback || !isNetworkConnected()
                    )
                )
            }
            if (shouldKeepListening && captureMode == VoiceCaptureMode.AUTO_CONTINUOUS) {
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
                onEvent(
                    SpeechEvent.PartialAlternatives(
                        candidates = list,
                        isOffline = preferOfflineFallback || !isNetworkConnected()
                    )
                )
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
