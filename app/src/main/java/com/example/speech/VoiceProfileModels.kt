package com.example.speech

/**
 * Targeted phonetic trap categories measured during the 60-120s Voice & Phoneme Calibration Session.
 */
enum class PhonemePairKind(val code: String, val labelArabic: String, val examplePairArabic: String) {
    TA_TAH("TA_TAH", "التاء والطاء", "والتين / والطين"),
    SIN_SAD("SIN_SAD", "السين والصاد", "سراط / صراط"),
    DHAL_ZAY_ZAH("DHAL_ZAY_ZAH", "الذال والزاي والظاء", "الذكر / الزكر / الظكر"),
    QAF_KAF("QAF_KAF", "القاف والكاف", "قل / كل"),
    DAD_DAL("DAD_DAL", "الضاد والدال/الظاء", "الضالين / الظالين"),
    SINGULAR_PLURAL("SINGULAR_PLURAL", "المفرد والجمع", "مؤمن / مؤمنون"),
    MADD_WASL("MADD_WASL", "المدود والوصل", "مالك / يا أيها"),
    SURAH_CONTEXT("SURAH_CONTEXT", "كلمات السورة الحالية", "تخصيص سياقي")
}

data class CalibrationPrompt(
    val id: String,
    val kind: PhonemePairKind,
    val targetDisplayArabic: String,
    val trapLabelArabic: String,
    val expectedNormalized: String,
    val expectedTokens: List<String>,
    val tipArabic: String
)

data class CalibrationTrialResult(
    val promptId: String,
    val kind: PhonemePairKind,
    val expectedText: String,
    val heardText: String,
    val matched: Boolean,
    val detectedConfusionKey: String? = null,
    val ambientRms: Float = 0f,
    val peakRms: Float = 0f,
    val timestampMs: Long = 0L
)

/**
 * Locally persisted, calibrated acoustic & phonetic user profile (NO random guessing).
 * Exportable/importable as JSON and resettable with a single tap.
 */
data class VoiceProfile(
    val profileVersion: Int = 1,
    val isCalibrated: Boolean = false,
    val calibratedAtMs: Long = 0L,
    val sampleCount: Int = 0,
    val accuracyPercent: Int = 0,
    val vadNoiseThreshold: Float = 0.16f,
    val wordPaddingMs: Long = 360L,
    val confusableTolerance: Float = 0.0f, // 0.0 = strict, up to 0.35 in flexible mode
    val contextualRescoreWeight: Float = 1.0f, // 1.0..1.65 within constrained surah scope
    val pairConfusionCounts: Map<String, Int> = emptyMap(),
    val pairHardNegativeCounts: Map<String, Int> = emptyMap(),
    val activeSurahNumber: Int = 0
) {
    val totalConfusionEvents: Int get() = pairConfusionCounts.values.sum()
    val totalHardNegatives: Int get() = pairHardNegativeCounts.values.sum()

    fun confusionRateFor(pairKey: String): Float {
        val count = pairConfusionCounts[pairKey] ?: 0
        if (sampleCount <= 0 || count <= 0) return 0f
        return (count.toFloat() / sampleCount.toFloat()).coerceIn(0f, 1f)
    }
}

/**
 * Explicit-consent entry stored in the local Hard-Negative Bank when a user taps
 * «قراءتي كانت صحيحة» or corrects a false flag. Used for local regression tests & profile tuning.
 */
data class HardNegativeSample(
    val id: String,
    val surahNumber: Int,
    val surahName: String,
    val ayahNumber: Int,
    val expectedWord: String,
    val heardWord: String,
    val confusionPairKey: String,
    val timestampMs: Long,
    val consentGiven: Boolean
)

/**
 * Explicit State Machine for the Voice & Phoneme Calibration Session.
 */
sealed interface CalibrationSessionState {
    data object Idle : CalibrationSessionState
    data class MeasuringNoiseFloor(
        val progress: Float,
        val measuredFloorRms: Float
    ) : CalibrationSessionState
    data class PromptReady(
        val promptIndex: Int,
        val totalPrompts: Int,
        val prompt: CalibrationPrompt
    ) : CalibrationSessionState
    data class ListeningPrompt(
        val promptIndex: Int,
        val totalPrompts: Int,
        val prompt: CalibrationPrompt,
        val liveRms: Float
    ) : CalibrationSessionState
    data class TrialFeedback(
        val promptIndex: Int,
        val totalPrompts: Int,
        val result: CalibrationTrialResult
    ) : CalibrationSessionState
    data class Completed(
        val profile: VoiceProfile,
        val trials: List<CalibrationTrialResult>
    ) : CalibrationSessionState
}
