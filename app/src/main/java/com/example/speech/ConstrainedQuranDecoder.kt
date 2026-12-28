package com.example.speech

import com.example.data.model.Ayah

/**
 * Constrained Contextual Decoder for both online Quranic re-scoring and compact offline engines.
 *
 * Offline Path (tight constraint):
 * - Builds a closed vocabulary restricted strictly to the active surah & Mushaf page window
 *   (current ayah ± 2 adjacent ayahs, falling back to full visible page/surah).
 * - Filters out hallucinated non-Quranic / out-of-context tokens so compact models never jump
 *   randomly or paint phantom red errors.
 *
 * Online Path (contextual forced-alignment re-scoring):
 * - Scores up to N recognition hypotheses against expected sequential words near the cursor,
 *   preserving genuine substitutions/skips when confidence is high (especially in Strict Tajweed mode).
 */
object ConstrainedQuranDecoder {

    private val FILLER_NOISE = setOf("اه", "هم", "همم", "ام", "امم", "مم", "ايه", "يعني", "ها")

    fun buildScope(
        ayahs: List<Ayah>,
        anchorCursor: WordCursor,
        surahNameArabic: String,
        pageNumber: Int,
        radiusAyahs: Int = 2
    ): ConstrainedDecodingScope {
        if (ayahs.isEmpty()) {
            return ConstrainedDecodingScope(
                surahNumber = 1,
                surahNameArabic = surahNameArabic,
                pageNumber = pageNumber,
                anchorAyahIndex = 0,
                vocabularySize = 0,
                allowedTokens = emptySet()
            )
        }
        val safeAyah = anchorCursor.ayahIndex.coerceIn(0, ayahs.lastIndex)
        val start = (safeAyah - radiusAyahs).coerceAtLeast(0)
        val end = (safeAyah + radiusAyahs).coerceAtMost(ayahs.lastIndex)

        val allowed = LinkedHashSet<String>()
        for (idx in start..end) {
            ayahs[idx].words.forEach { word ->
                word.normalizedForms.forEach { form ->
                    if (form.isNotEmpty()) allowed.add(form)
                }
            }
        }
        return ConstrainedDecodingScope(
            surahNumber = ayahs[safeAyah].surahNumber,
            surahNameArabic = surahNameArabic,
            pageNumber = pageNumber,
            anchorAyahIndex = safeAyah,
            vocabularySize = allowed.size,
            allowedTokens = allowed
        )
    }

    /**
     * Re-scores hypotheses and applies constrained decoding when running offline.
     */
    fun decodeBestHypothesis(
        ayahs: List<Ayah>,
        anchorCursor: WordCursor,
        alternatives: List<String>,
        asrConfidences: List<Float>,
        route: ActiveEngineRoute,
        precisionMode: RecitationPrecisionMode,
        scope: ConstrainedDecodingScope,
        voiceProfile: VoiceProfile? = null,
        acceptedPairs: Set<Pair<String, String>> = emptySet()
    ): DecodedHypothesis {
        val cleanAlts = alternatives.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanAlts.isEmpty()) {
            return DecodedHypothesis("", emptyList(), 0f, route, 0)
        }

        val strictness = precisionMode.strictnessLevel
        val isOffline = route == ActiveEngineRoute.OFFLINE

        var bestTranscript = cleanAlts.first()
        var bestTokens = ArabicNormalizer.tokenizeTranscript(bestTranscript)
        var bestScore = Float.NEGATIVE_INFINITY
        var bestConfidence = 0f
        var bestSuppressed = 0

        val inspectLimit = when {
            isOffline -> cleanAlts.size.coerceAtMost(8) // Inspect wider pool offline to overcome compact ASR noise
            precisionMode == RecitationPrecisionMode.STRICT_TAJWEED -> 3
            else -> 5
        }

        val anchorWordText = ayahs.getOrNull(anchorCursor.ayahIndex)
            ?.words?.getOrNull(anchorCursor.wordIndex)?.text.orEmpty()

        for (i in 0 until cleanAlts.size.coerceAtMost(inspectLimit)) {
            val raw = cleanAlts[i]
            val rawTokens = ArabicNormalizer.tokenizeTranscript(raw)
                .filterNot { it in FILLER_NOISE }
            if (rawTokens.isEmpty()) continue

            // Apply constrained vocabulary snap/filter offline ONLY for noise artifacts
            val (filteredTokens, suppressedCount) = if (isOffline && scope.allowedTokens.isNotEmpty()) {
                constrainTokensToScope(rawTokens, scope.allowedTokens, strictness)
            } else {
                rawTokens to 0
            }
            if (filteredTokens.isEmpty()) continue

            val alignment = RecitationMatcher.alignFromAnchor(
                ayahs = ayahs,
                anchorCursor = anchorCursor,
                spokenTokens = filteredTokens,
                recordMistakes = false,
                strictnessLevel = strictness,
                lookaheadOverride = precisionMode.slidingWindowSize,
                acceptedPairs = acceptedPairs
            )

            // Conservative user-profile rescoring bonus (returns 0f in STRICT_TAJWEED mode!)
            val rescoreBonus = if (anchorWordText.isNotEmpty() && filteredTokens.isNotEmpty()) {
                PhonemeCalibrationEngine.profileRescoreBonus(
                    expectedWord = anchorWordText,
                    heardWord = filteredTokens.first(),
                    profile = voiceProfile,
                    precisionMode = precisionMode
                )
            } else {
                0f
            }

            val asrConf = asrConfidences.getOrNull(i)?.takeIf { it > 0f } ?: (0.86f - (i * 0.06f)).coerceAtLeast(0.45f)
            val totalEval = (alignment.matchedWordCount + alignment.missedWordCount).coerceAtLeast(1)
            val seqRatio = alignment.matchedWordCount.toFloat() / totalEval.toFloat()
            val rankPrior = ((inspectLimit - i).toFloat() / inspectLimit.toFloat()) * if (precisionMode == RecitationPrecisionMode.STRICT_TAJWEED) 0.30f else 0.14f

            val score = (alignment.matchedWordCount * 2.2f) -
                (alignment.missedWordCount * (if (isOffline) 1.0f else 1.4f)) +
                (asrConf * 2.5f) +
                rankPrior +
                rescoreBonus -
                (suppressedCount * 0.25f)

            if (score > bestScore) {
                bestScore = score
                bestTranscript = raw
                bestTokens = filteredTokens
                bestConfidence = ((seqRatio * 0.65f) + (asrConf * 0.35f)).coerceIn(0f, 1f)
                bestSuppressed = suppressedCount
            }
        }

        return DecodedHypothesis(
            transcript = bestTranscript,
            tokens = bestTokens,
            confidence = bestConfidence,
            activeRoute = route,
            suppressedOutOfScopeCount = bestSuppressed
        )
    }

    /**
     * Restricts offline decoding strictly to the active surah/page lexicon while preserving
     * genuine wrong-word substitutions that look Arabic and plausible (never hides real errors!).
     */
    private fun constrainTokensToScope(
        tokens: List<String>,
        allowedTokens: Set<String>,
        strictnessLevel: Int
    ): Pair<List<String>, Int> {
        val output = mutableListOf<String>()
        var suppressed = 0
        for (token in tokens) {
            if (token in allowedTokens) {
                output.add(token)
                continue
            }
            // Check exact match or orthographic variant against closed page/surah vocabulary
            val exactInScope = allowedTokens.firstOrNull { cand ->
                ArabicNormalizer.wordsMatch(token, listOf(cand), strictnessLevel)
            }
            if (exactInScope != null) {
                output.add(exactInScope)
            } else if (token.length <= 1) {
                // Single stray noise character from compact offline ASR
                suppressed++
            } else {
                // Keep legitimate spoken word so strict substitution detection still works
                output.add(token)
            }
        }
        return output to suppressed
    }
}
