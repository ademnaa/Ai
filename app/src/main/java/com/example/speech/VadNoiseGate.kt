package com.example.speech

import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin Voice Activity Detection (VAD), adaptive noise-floor suppression,
 * debounce timing, and rapid-repeat command deduplication gate.
 */
class VadNoiseGate(
    private val minSpeechEnergyDelta: Float = 0.14f,
    private val absoluteFloorMinimum: Float = 0.16f,
    private val hangoverMs: Long = 360L,
    private val minSpeechDurationMs: Long = 160L,
    private val commitDebounceMs: Long = 220L,
    private val duplicateCooldownMs: Long = 1400L
) {
    private var noiseFloor = 0.10f
    private var calibratedFloorThreshold = absoluteFloorMinimum
    private var calibratedHangoverMs = hangoverMs
    private var isSpeechActive = false
    private var speechStartMs = 0L
    private var lastVoiceMs = 0L
    private var lastCommitMs = -1L
    private var lastCommandSignature: String? = null
    private var lastCommandMs = -1L
    private var enabled = true

    fun setNoiseFilterEnabled(isEnabled: Boolean) {
        enabled = isEnabled
    }

    fun applyCalibration(noiseThreshold: Float, wordPaddingMs: Long) {
        calibratedFloorThreshold = noiseThreshold.coerceIn(0.12f, 0.45f)
        calibratedHangoverMs = wordPaddingMs.coerceIn(280L, 700L)
    }

    fun currentThreshold(): Float = max(calibratedFloorThreshold, noiseFloor + minSpeechEnergyDelta)

    fun reset() {
        noiseFloor = 0.10f
        isSpeechActive = false
        speechStartMs = 0L
        lastVoiceMs = 0L
        lastCommitMs = -1L
        lastCommandSignature = null
        lastCommandMs = -1L
    }

    /**
     * Evaluates an incoming normalized RMS level [0f..1f] and returns true if genuine speech is active.
     */
    fun onRmsLevel(normalizedLevel: Float, timestampMs: Long): Boolean {
        val level = normalizedLevel.coerceIn(0f, 1f)
        if (!enabled) {
            isSpeechActive = level > 0.08f
            return isSpeechActive
        }

        val threshold = currentThreshold()
        if (level >= threshold) {
            if (!isSpeechActive) {
                speechStartMs = timestampMs
                isSpeechActive = true
            }
            lastVoiceMs = timestampMs
        } else {
            // Slowly adapt ambient noise floor when speech is not active
            noiseFloor = min(0.45f, (noiseFloor * 0.90f) + (level * 0.10f))
            if (isSpeechActive && (timestampMs - lastVoiceMs) > calibratedHangoverMs) {
                isSpeechActive = false
            }
        }
        return isSpeechActive
    }

    fun hasValidSpeechBurst(nowMs: Long): Boolean {
        if (!enabled) return true
        // If recognizer fired a final transcript without prior RMS frames (e.g., hardware/unit tests), allow it
        if (lastVoiceMs == 0L) return true
        val activeDuration = if (isSpeechActive) nowMs - speechStartMs else lastVoiceMs - speechStartMs
        return activeDuration >= minSpeechDurationMs
    }

    fun isSpeechCurrentlyActive(): Boolean = isSpeechActive

    /**
     * Short debounce gate before committing a final command result.
     */
    fun canCommitNow(nowMs: Long): Boolean {
        if (lastCommitMs < 0L) {
            lastCommitMs = nowMs
            return true
        }
        if ((nowMs - lastCommitMs) < commitDebounceMs) {
            return false
        }
        lastCommitMs = nowMs
        return true
    }

    /**
     * Suppresses rapid accidental repetition of the exact same command within [duplicateCooldownMs].
     */
    fun isRapidDuplicate(signature: String, nowMs: Long): Boolean {
        if (lastCommandSignature == signature && lastCommandMs >= 0L &&
            (nowMs - lastCommandMs) < duplicateCooldownMs
        ) {
            return true
        }
        lastCommandSignature = signature
        lastCommandMs = nowMs
        return false
    }
}
