package com.example.speech

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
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
        val isOffline: Boolean = false,
        val latencyMs: Long = 0L
    ) : SpeechEvent
    data class FinalAlternatives(
        val candidates: List<String>,
        val confidenceScores: List<Float> = emptyList(),
        val isOffline: Boolean = false,
        val latencyMs: Long = 0L
    ) : SpeechEvent
    data class Error(
        val errorCode: Int,
        val isFatal: Boolean,
        val isNetworkError: Boolean = false,
        val isOfflineModelMissing: Boolean = false
    ) : SpeechEvent
    data class NetworkAvailabilityChanged(val isConnected: Boolean) : SpeechEvent
}

/**
 * Hybrid Arabic SpeechRecognizer wrapper supporting:
 * - Live seamless route switching (`Online <-> Offline`) without tearing down UI session state
 * - Real-time `ConnectivityManager.NetworkCallback` observer
 * - Latency tracking per utterance (end-of-speech / start-of-turn to result)
 * - Confidence score extraction (`EXTRA_CONFIDENCE_SCORES`)
 * - Push-to-Talk vs Auto-Continuous modes
 */
class SpeechRecognitionManager(
    context: Context,
    private val onEvent: (SpeechEvent) -> Unit,
    /** Upcoming Quran phrases used to bias the recognizer (Android 13+). Empty = no bias. */
    private val biasingPhrases: () -> List<String> = { emptyList() }
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val connectivityManager = appContext.getSystemService(ConnectivityManager::class.java)
    private var recognizer: SpeechRecognizer? = null
    private var recognizerIsOnDevice = false
    private var onDeviceUnusable = false
    private var shouldKeepListening = false
    private var consecutiveErrors = 0
    private var sensitivityLevel = 1
    private var captureMode = VoiceCaptureMode.AUTO_CONTINUOUS
    private var activeUseOffline = false
    private var lastSpeechEndMs = 0L
    private var callbackRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            mainHandler.post { onEvent(SpeechEvent.NetworkAvailabilityChanged(true)) }
        }

        override fun onLost(network: Network) {
            mainHandler.post { onEvent(SpeechEvent.NetworkAvailabilityChanged(isNetworkConnected())) }
        }
    }

    private val restartRunnable = Runnable {
        if (shouldKeepListening && captureMode == VoiceCaptureMode.AUTO_CONTINUOUS) {
            startInternal()
        }
    }

    init {
        registerNetworkCallback()
    }

    private fun registerNetworkCallback() {
        if (callbackRegistered || connectivityManager == null) return
        runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(req, networkCallback)
            callbackRegistered = true
        }
    }

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun isNetworkConnected(): Boolean {
        val cm = connectivityManager ?: return false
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

    fun setActiveRouteOffline(useOffline: Boolean) {
        activeUseOffline = useOffline
    }

    /**
     * Switches route live mid-session without canceling UI tracking state or losing cursor position.
     */
    fun switchRouteSeamlessly(useOffline: Boolean) {
        mainHandler.post {
            if (activeUseOffline == useOffline) return@post
            activeUseOffline = useOffline
            if (shouldKeepListening) {
                mainHandler.removeCallbacks(restartRunnable)
                runCatching { recognizer?.cancel() }
                scheduleRestart(90L)
            }
        }
    }

    fun startListening(useOffline: Boolean = !isNetworkConnected()) {
        mainHandler.post {
            onDeviceUnusable = false // the user may have installed the Arabic pack since last time
            shouldKeepListening = captureMode == VoiceCaptureMode.AUTO_CONTINUOUS
            consecutiveErrors = 0
            activeUseOffline = useOffline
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
            if (callbackRegistered) {
                runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
                callbackRegistered = false
            }
            runCatching { recognizer?.destroy() }
            recognizer = null
        }
    }

    private fun wantsOnDevice(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (activeUseOffline || !isNetworkConnected()) &&
            !onDeviceUnusable &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)

    private fun recreateRecognizer() {
        runCatching { recognizer?.destroy() }
        val onDevice = wantsOnDevice()
        recognizerIsOnDevice = onDevice
        recognizer = if (onDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
        } else {
            SpeechRecognizer.createSpeechRecognizer(appContext)
        }.apply {
            setRecognitionListener(listener)
        }
    }

    private fun startInternal() {
        if (!isAvailable()) {
            shouldKeepListening = false
            onEvent(SpeechEvent.Error(SpeechRecognizer.ERROR_CLIENT, isFatal = true))
            return
        }

        if (recognizer == null || recognizerIsOnDevice != wantsOnDevice()) {
            recreateRecognizer()
        }

        val isOfflineNow = activeUseOffline || !isNetworkConnected()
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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val phrases = biasingPhrases()
            if (phrases.isNotEmpty()) {
                intent.putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(phrases))
            }
        }

        lastSpeechEndMs = 0L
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

    private fun requestArabicModelDownload() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        runCatching {
            recognizer?.triggerModelDownload(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            )
        }
    }

    private fun scheduleRestart(delayMs: Long = 120L) {
        mainHandler.removeCallbacks(restartRunnable)
        if (shouldKeepListening && captureMode == VoiceCaptureMode.AUTO_CONTINUOUS) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }

    private fun measuredLatencyMs(): Long =
        if (lastSpeechEndMs > 0L) (System.currentTimeMillis() - lastSpeechEndMs).coerceAtLeast(1L) else 0L

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            consecutiveErrors = 0
            this@SpeechRecognitionManager.onEvent(SpeechEvent.Ready(isOffline = activeUseOffline || !isNetworkConnected()))
        }

        override fun onBeginningOfSpeech() {
            this@SpeechRecognitionManager.onEvent(SpeechEvent.BeginningOfSpeech)
        }

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = min(1f, max(0f, (rmsdB + 2f) / 11f))
            this@SpeechRecognitionManager.onEvent(SpeechEvent.RmsChanged(normalized))
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            lastSpeechEndMs = System.currentTimeMillis()
            this@SpeechRecognitionManager.onEvent(SpeechEvent.EndOfSpeech)
        }

        override fun onError(error: Int) {
            // 12 = language not supported, 13 = language unavailable (constants added in API 31)
            if (error == 12 || error == 13) {
                val retry = recognizerIsOnDevice && shouldKeepListening
                if (retry) {
                    onDeviceUnusable = true
                    requestArabicModelDownload()
                } else {
                    shouldKeepListening = false
                }
                this@SpeechRecognitionManager.onEvent(
                    SpeechEvent.Error(error, isFatal = !retry, isOfflineModelMissing = true)
                )
                if (retry) scheduleRestart(280L)
                return
            }

            val isSoftTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT

            val isFatal = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                error == SpeechRecognizer.ERROR_AUDIO

            val isNetwork = error == SpeechRecognizer.ERROR_NETWORK ||
                error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT

            // Seamless fallback: never kill the session on network drops — switch to offline instead!
            if (isNetwork && shouldKeepListening) {
                activeUseOffline = true
                this@SpeechRecognitionManager.onEvent(SpeechEvent.Error(error, isFatal = false, isNetworkError = true))
                scheduleRestart(240L)
                return
            }

            if (captureMode == VoiceCaptureMode.PUSH_TO_TALK) {
                shouldKeepListening = false
                this@SpeechRecognitionManager.onEvent(SpeechEvent.Error(error, isFatal = true, isNetworkError = isNetwork))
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

            if (isFatal || consecutiveErrors > 30) {
                shouldKeepListening = false
            }

            this@SpeechRecognitionManager.onEvent(
                SpeechEvent.Error(
                    errorCode = error,
                    isFatal = isFatal || !shouldKeepListening,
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
                this@SpeechRecognitionManager.onEvent(
                    SpeechEvent.FinalAlternatives(
                        candidates = list,
                        confidenceScores = scores,
                        isOffline = activeUseOffline || !isNetworkConnected(),
                        latencyMs = measuredLatencyMs()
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
                this@SpeechRecognitionManager.onEvent(
                    SpeechEvent.PartialAlternatives(
                        candidates = list,
                        isOffline = activeUseOffline || !isNetworkConnected(),
                        latencyMs = measuredLatencyMs()
                    )
                )
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
