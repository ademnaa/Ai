package com.example.speech

/**
 * Capture mode for voice interaction inWaRattil:
 * - AUTO_CONTINUOUS: auto-restarts recognizer after pauses (ideal for recitation).
 * - PUSH_TO_TALK: single utterance per tap; stops cleanly after committing (ideal for commands).
 */
enum class VoiceCaptureMode(val labelArabic: String) {
    AUTO_CONTINUOUS("الوضع التلقائي"),
    PUSH_TO_TALK("الضغط للتحدث")
}

/**
 * Explicit Voice Pipeline State Machine displayed to the user with calm visual indicators.
 */
sealed interface VoicePipelineState {
    data object Idle : VoicePipelineState
    data class Listening(val isSpeechDetected: Boolean = false, val isOffline: Boolean = false) : VoicePipelineState
    data class Processing(val previewText: String = "", val isOffline: Boolean = false) : VoicePipelineState
    data class ConfirmingSuggestion(
        val heardText: String,
        val candidates: List<CommandCandidate>
    ) : VoicePipelineState
    data class Retrying(val reasonArabic: String, val attempt: Int = 1) : VoicePipelineState
    data class Offline(val messageArabic: String = "وضع بدون إنترنت — يتم استخدام المحرك المحلي") : VoicePipelineState
    data class Error(val messageArabic: String) : VoicePipelineState
}

/**
 * Strongly-typed Quran & playback commands resolved from Arabic speech.
 */
sealed interface VoiceCommand {
    data class OpenSurah(val surahNumber: Int, val surahNameArabic: String) : VoiceCommand
    data class GoToPage(val pageNumber: Int) : VoiceCommand
    data class GoToAyah(val ayahNumber: Int) : VoiceCommand
    data object StopPlayback : VoiceCommand
    data object RepeatAyah : VoiceCommand
    data object NextAyah : VoiceCommand
    data object PreviousAyah : VoiceCommand
    data object SaveBookmark : VoiceCommand
    data object OpenTafsir : VoiceCommand
    data object OpenNotes : VoiceCommand
    data object OpenTrainer : VoiceCommand
    data object StartAudio : VoiceCommand
}

data class CommandCandidate(
    val command: VoiceCommand,
    val labelArabic: String,
    val confidence: Float,
    val matchedText: String
)

/**
 * Decoupled output of the VoiceCommandPipeline before any UI/navigation side-effect runs.
 */
sealed interface VoiceDecision {
    /** High-confidence, unambiguous command safe to execute immediately. */
    data class Execute(val candidate: CommandCandidate) : VoiceDecision

    /** Ambiguous or single-word command: surface top 2-3 quick one-tap choices instead of guessing silently. */
    data class Suggest(
        val heardText: String,
        val candidates: List<CommandCandidate>
    ) : VoiceDecision

    /** Pass transcript through to the strict Quranic recitation matcher. */
    data class RouteToRecitation(
        val alternatives: List<String>,
        val isInterim: Boolean
    ) : VoiceDecision

    /** Low-confidence utterance that did not match commands clearly: prompt retry instead of executing. */
    data class RetryLowConfidence(
        val heardText: String,
        val reasonArabic: String
    ) : VoiceDecision

    /** Filtered noise, interim non-actionable command, or rapid duplicate. */
    data class Ignore(val reason: IgnoreReason) : VoiceDecision
}

enum class IgnoreReason {
    BACKGROUND_NOISE,
    INTERIM_COMMAND_SUPPRESSED,
    DEBOUNCE_WINDOW,
    RAPID_DUPLICATE,
    EMPTY_INPUT
}

data class RawSpeechUtterance(
    val alternatives: List<String>,
    val confidenceScores: List<Float> = emptyList(),
    val isInterim: Boolean,
    val timestampMs: Long,
    val isOffline: Boolean = false
)
