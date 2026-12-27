package com.example.speech

/**
 * Manual routing preference for the Hybrid Voice Engine.
 */
enum class EngineRoutePreference(val labelArabic: String) {
    AUTO("تلقائي ذكي"),
    FORCE_ONLINE("أونلاين فقط"),
    FORCE_OFFLINE("أوفلاين فقط")
}

/**
 * Currently active execution path inside the Hybrid Voice Engine.
 */
enum class ActiveEngineRoute(val badgeArabic: String) {
    ONLINE("أونلاين"),
    OFFLINE("أوفلاين")
}

/**
 * Recitation accuracy preset giving the user instant control between
 * smooth memorization flow and strict Tajweed verification.
 */
enum class RecitationPrecisionMode(
    val labelArabic: String,
    val shortBadgeArabic: String,
    val strictnessLevel: Int,
    val slidingWindowSize: Int
) {
    FLEXIBLE_MEMORIZATION(
        labelArabic = "تسميع مرن للحفظ",
        shortBadgeArabic = "مرن للحفظ",
        strictnessLevel = 1,
        slidingWindowSize = 5
    ),
    STRICT_TAJWEED(
        labelArabic = "دقة صارمة للتجويد",
        shortBadgeArabic = "صارم للتجويد",
        strictnessLevel = 2,
        slidingWindowSize = 3
    )
}

/**
 * Snapshot of current network quality fed into the [HybridVoiceRouter].
 */
data class NetworkHealthSnapshot(
    val isConnected: Boolean,
    val isMetered: Boolean = false,
    val lastLatencyMs: Long = 0L,
    val consecutiveFailures: Int = 0
)

/**
 * Observable State Machine for the Hybrid Voice Engine.
 */
sealed interface HybridEngineState {
    data object Idle : HybridEngineState
    data class OnlineActive(
        val latencyMs: Long,
        val isCustomQuranAsr: Boolean,
        val confidencePercent: Int = 0
    ) : HybridEngineState
    data class OfflineActive(
        val constrainedWordCount: Int,
        val constrainedScopeLabel: String,
        val hasDownloadedModelPack: Boolean,
        val confidencePercent: Int = 0
    ) : HybridEngineState
    data class SwitchingToOffline(
        val reasonArabic: String
    ) : HybridEngineState
    data class SwitchingToOnline(
        val reasonArabic: String
    ) : HybridEngineState
    data class DownloadingPack(
        val labelArabic: String,
        val progress: Float
    ) : HybridEngineState
    data class DegradedRetry(
        val reasonArabic: String
    ) : HybridEngineState
}

/**
 * Contextual scope strictly bounding the offline decoder to prevent random jumps
 * and out-of-context word hallucinations from compact quantized models.
 */
data class ConstrainedDecodingScope(
    val surahNumber: Int,
    val surahNameArabic: String,
    val pageNumber: Int,
    val anchorAyahIndex: Int,
    val vocabularySize: Int,
    val allowedTokens: Set<String>
)

data class DecodedHypothesis(
    val transcript: String,
    val tokens: List<String>,
    val confidence: Float,
    val activeRoute: ActiveEngineRoute,
    val suppressedOutOfScopeCount: Int
)
