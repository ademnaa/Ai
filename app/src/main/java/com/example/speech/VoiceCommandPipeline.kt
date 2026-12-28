package com.example.speech

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Decoupled Voice Pipeline & State Machine.
 *
 * Guarantees:
 * 1. Audio capture is decoupled from command execution.
 * 2. Interim (partial) results NEVER trigger navigation or playback commands.
 * 3. Low-confidence utterances NEVER trigger silent actions; they transition to [VoicePipelineState.Retrying].
 * 4. Single-word or ambiguous matches produce top 2-3 quick confirmation suggestions.
 * 5. High-confidence, clear multi-word commands execute immediately.
 * 6. Background noise and rapid duplicate commands are gated via [VadNoiseGate].
 */
class VoiceCommandPipeline(
    private val noiseGate: VadNoiseGate = VadNoiseGate(),
    private val highConfidenceThreshold: Float = 0.86f,
    private val ambiguityMargin: Float = 0.11f,
    private val suggestionFloorThreshold: Float = 0.50f
) {
    private val _pipelineState = MutableStateFlow<VoicePipelineState>(VoicePipelineState.Idle)
    val pipelineState: StateFlow<VoicePipelineState> = _pipelineState.asStateFlow()

    private var isOffline = false
    private var retryAttempts = 0

    fun setNoiseFilterEnabled(enabled: Boolean) {
        noiseGate.setNoiseFilterEnabled(enabled)
    }

    fun applyVoiceProfile(profile: VoiceProfile) {
        if (profile.isCalibrated) {
            noiseGate.applyCalibration(profile.vadNoiseThreshold, profile.wordPaddingMs)
        } else {
            noiseGate.applyCalibration(0.16f, 360L)
        }
    }

    fun setOfflineMode(offline: Boolean) {
        isOffline = offline
        if (offline && _pipelineState.value is VoicePipelineState.Idle) {
            _pipelineState.value = VoicePipelineState.Offline()
        } else if (!offline && _pipelineState.value is VoicePipelineState.Offline) {
            _pipelineState.value = VoicePipelineState.Idle
        }
    }

    fun onListeningStarted() {
        retryAttempts = 0
        noiseGate.reset()
        _pipelineState.value = VoicePipelineState.Listening(isSpeechDetected = false, isOffline = isOffline)
    }

    fun onListeningStopped() {
        _pipelineState.value = if (isOffline) VoicePipelineState.Offline() else VoicePipelineState.Idle
    }

    fun onRmsChanged(normalizedLevel: Float, timestampMs: Long) {
        val speechActive = noiseGate.onRmsLevel(normalizedLevel, timestampMs)
        val current = _pipelineState.value
        if (current is VoicePipelineState.Listening || current is VoicePipelineState.Retrying) {
            _pipelineState.value = VoicePipelineState.Listening(
                isSpeechDetected = speechActive,
                isOffline = isOffline
            )
        }
    }

    fun onSuggestionDismissed() {
        _pipelineState.value = if (isOffline) VoicePipelineState.Offline() else VoicePipelineState.Idle
    }

    fun onSuggestionConfirmed(candidate: CommandCandidate, nowMs: Long): VoiceDecision {
        noiseGate.isRapidDuplicate(ArabicCommandLexicon.commandKey(candidate.command), nowMs)
        _pipelineState.value = if (isOffline) VoicePipelineState.Offline() else VoicePipelineState.Idle
        return VoiceDecision.Execute(candidate)
    }

    fun onError(messageArabic: String, isNetworkError: Boolean, isSoftRetry: Boolean) {
        if (isNetworkError) {
            isOffline = true
            _pipelineState.value = VoicePipelineState.Offline("وضع بدون إنترنت — تعذّر الاتصال، حاول بالمحرك المحلي")
        } else if (isSoftRetry) {
            retryAttempts++
            _pipelineState.value = VoicePipelineState.Retrying(messageArabic, retryAttempts)
        } else {
            _pipelineState.value = VoicePipelineState.Error(messageArabic)
        }
    }

    /**
     * Core decision function separating capture/recognition from command execution.
     *
     * @param isCommandModeOnly when true (e.g., user is on the Real Mushaf page or used Push-to-Talk
     *        for quick voice commands), non-command text prompts retry/suggestions rather than
     *        advancing recitation.
     */
    fun processUtterance(
        utterance: RawSpeechUtterance,
        isCommandModeOnly: Boolean
    ): VoiceDecision {
        if (utterance.isOffline) isOffline = true
        val cleanAlts = utterance.alternatives.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanAlts.isEmpty()) {
            return VoiceDecision.Ignore(IgnoreReason.EMPTY_INPUT)
        }

        val topText = cleanAlts.first()
        val topConfidence = utterance.confidenceScores.firstOrNull()?.takeIf { it >= 0f }

        // Never execute commands from interim/partial speech!
        if (utterance.isInterim) {
            _pipelineState.value = VoicePipelineState.Processing(previewText = topText, isOffline = isOffline)
            return if (isCommandModeOnly || ArabicCommandLexicon.looksLikeExplicitCommand(topText)) {
                VoiceDecision.Ignore(IgnoreReason.INTERIM_COMMAND_SUPPRESSED)
            } else {
                VoiceDecision.RouteToRecitation(cleanAlts, isInterim = true)
            }
        }

        // Short debounce before committing final command action
        val isCommandLike = isCommandModeOnly || ArabicCommandLexicon.looksLikeExplicitCommand(topText)
        if (!isCommandLike) {
            // Genuine Quranic verse recitation -> hand off directly to strict RecitationMatcher
            _pipelineState.value = VoicePipelineState.Listening(isSpeechDetected = false, isOffline = isOffline)
            return VoiceDecision.RouteToRecitation(cleanAlts, isInterim = false)
        }

        // Gate noise for commands only: a recognized verse must never be dropped by the RMS gate
        if (!noiseGate.hasValidSpeechBurst(utterance.timestampMs)) {
            retryAttempts++
            _pipelineState.value = VoicePipelineState.Retrying(
                reasonArabic = "لم يُلتقط صوت واضح وسط الضوضاء — أعد المحاولة",
                attempt = retryAttempts
            )
            return VoiceDecision.Ignore(IgnoreReason.BACKGROUND_NOISE)
        }

        if (!noiseGate.canCommitNow(utterance.timestampMs)) {
            return VoiceDecision.Ignore(IgnoreReason.DEBOUNCE_WINDOW)
        }

        // Merge lexicon matches across all ASR alternatives (top 8 hypotheses)
        val merged = mutableMapOf<String, CommandCandidate>()
        cleanAlts.forEachIndexed { idx, alt ->
            val altScore = utterance.confidenceScores.getOrNull(idx)?.takeIf { it >= 0f }
            val weight = when (idx) {
                0 -> 1.0f
                1 -> 0.96f
                else -> 0.92f
            }
            ArabicCommandLexicon.matchCandidates(alt, altScore).forEach { candidate ->
                val adjusted = candidate.copy(confidence = (candidate.confidence * weight).coerceIn(0f, 1f))
                val key = ArabicCommandLexicon.commandKey(adjusted.command)
                val existing = merged[key]
                if (existing == null || adjusted.confidence > existing.confidence) {
                    merged[key] = adjusted
                }
            }
        }

        val ranked = merged.values.sortedByDescending { it.confidence }.take(3)
        val best = ranked.firstOrNull()
        val second = ranked.getOrNull(1)

        if (best == null || best.confidence < suggestionFloorThreshold || (topConfidence != null && topConfidence < 0.35f && best.confidence < 0.80f)) {
            retryAttempts++
            val reason = "ثقة التعرّف منخفضة — قل الأمر بوضوح أو أعد المحاولة"
            _pipelineState.value = VoicePipelineState.Retrying(reason, retryAttempts)
            return VoiceDecision.RetryLowConfidence(topText, reason)
        }

        val wordCount = ArabicCommandLexicon.normalizeForCommand(topText)
            .split(" ")
            .count { it.isNotBlank() }

        val isAmbiguous = second != null && (best.confidence - second.confidence) < ambiguityMargin
        val isSingleWordNeedsConfirm = wordCount == 1 && (best.confidence < 0.91f || isAmbiguous)

        // Rapid duplicate suppression applies to auto-executed and suggested commands
        val cmdKey = ArabicCommandLexicon.commandKey(best.command)
        if (noiseGate.isRapidDuplicate(cmdKey, utterance.timestampMs)) {
            return VoiceDecision.Ignore(IgnoreReason.RAPID_DUPLICATE)
        }

        // High-confidence, unambiguous multi-word command -> execute immediately
        if (best.confidence >= highConfidenceThreshold && !isAmbiguous && !isSingleWordNeedsConfirm) {
            retryAttempts = 0
            _pipelineState.value = if (isOffline) VoicePipelineState.Offline() else VoicePipelineState.Idle
            return VoiceDecision.Execute(best)
        }

        // Single-word or ambiguous command -> show top 2-3 one-tap suggestions
        val suggestions = ranked.take(3)
        _pipelineState.value = VoicePipelineState.ConfirmingSuggestion(
            heardText = topText,
            candidates = suggestions
        )
        return VoiceDecision.Suggest(heardText = topText, candidates = suggestions)
    }
}
