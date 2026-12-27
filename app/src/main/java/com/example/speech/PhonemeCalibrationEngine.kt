package com.example.speech

import com.example.data.model.Ayah
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin Phoneme & Acoustic Calibration Engine.
 *
 * Extracts deterministic user-specific parameters from a short (60-120s) guided drill session:
 * - Minimal-pair confusion counts (`ت/ط`, `س/ص`, `ذ/ز/ظ`, `ق/ك`, `ض/د/ظ`)
 * - Singular vs plural morphological confusion detection (`مؤمن`/`مؤمنون`, `عالم`/`العالمين`, ...)
 * - Madd/Wasl patterns (`مَـٰلِكِ`, `يَا أَيُّهَا`)
 * - Dynamic current-surah vocabulary probes
 * - Real ambient RMS noise floor -> VAD threshold & word padding
 * - Safe contextual rescoring boosts ONLY in flexible mode (never silences strict Tajweed errors!)
 */
object PhonemeCalibrationEngine {

    private val PHONEME_GROUPS: List<Pair<PhonemePairKind, Set<Char>>> = listOf(
        PhonemePairKind.TA_TAH to setOf('ت', 'ط'),
        PhonemePairKind.SIN_SAD to setOf('س', 'ص'),
        PhonemePairKind.DHAL_ZAY_ZAH to setOf('ذ', 'ز', 'ظ'),
        PhonemePairKind.QAF_KAF to setOf('ق', 'ك'),
        PhonemePairKind.DAD_DAL to setOf('ض', 'د')
    )

    private val PLURAL_SUFFIXES = listOf("ون", "ين", "ات", "وا", "تم", "هم")

    private val CORE_DRILL_PROMPTS = listOf(
        CalibrationPrompt(
            id = "tin_vs_tin_1",
            kind = PhonemePairKind.TA_TAH,
            targetDisplayArabic = "وَالتِّينِ وَالزَّيْتُونِ",
            trapLabelArabic = "فخ: التاء المرقّقة مقابل الطاء المفخّمة",
            expectedNormalized = "والتين والزيتون",
            expectedTokens = listOf("والتين", "والزيتون"),
            tipArabic = "رقّق التاء في «والتين» وتجنب تفخيمها كـ «والطين»"
        ),
        CalibrationPrompt(
            id = "tin_vs_tin_2",
            kind = PhonemePairKind.TA_TAH,
            targetDisplayArabic = "مِن طِينٍ",
            trapLabelArabic = "فخ: الطاء المفخّمة مقابل التاء",
            expectedNormalized = "من طين",
            expectedTokens = listOf("من", "طين"),
            tipArabic = "فخّم الطاء بوضوح مع كسرة قصيرة"
        ),
        CalibrationPrompt(
            id = "sad_vs_sin",
            kind = PhonemePairKind.SIN_SAD,
            targetDisplayArabic = "اهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ",
            trapLabelArabic = "فخ: الصاد مقابل السين",
            expectedNormalized = "اهدنا الصراط المستقيم",
            expectedTokens = listOf("اهدنا", "الصراط", "المستقيم"),
            tipArabic = "ميّز بين صاد «الصراط» المفخّمة وسين «المستقيم» المرقّقة"
        ),
        CalibrationPrompt(
            id = "dhal_zay_zah",
            kind = PhonemePairKind.DHAL_ZAY_ZAH,
            targetDisplayArabic = "ذَٰلِكَ الْكِتَابُ",
            trapLabelArabic = "فخ: الذال مقابل الزاي والظاء",
            expectedNormalized = "ذلك الكتاب",
            expectedTokens = listOf("ذلك", "الكتاب"),
            tipArabic = "أخرج طرف اللسان في الذال مع الترقيق"
        ),
        CalibrationPrompt(
            id = "qaf_vs_kaf",
            kind = PhonemePairKind.QAF_KAF,
            targetDisplayArabic = "قُلْ هُوَ اللَّهُ أَحَدٌ",
            trapLabelArabic = "فخ: القاف مقابل الكاف",
            expectedNormalized = "قل هو الله احد",
            expectedTokens = listOf("قل", "هو", "الله", "احد"),
            tipArabic = "انطق القاف من أقصى اللسان مع تفخيمها"
        ),
        CalibrationPrompt(
            id = "dad_vs_zah",
            kind = PhonemePairKind.DAD_DAL,
            targetDisplayArabic = "وَلَا الضَّالِّينَ",
            trapLabelArabic = "فخ: الضاد مقابل الظاء/الدال",
            expectedNormalized = "ولا الضالين",
            expectedTokens = listOf("ولا", "الضالين"),
            tipArabic = "مدّ الألف قبل اللام المشددة مع إخراج الضاد من حافة اللسان"
        ),
        CalibrationPrompt(
            id = "singular_plural_1",
            kind = PhonemePairKind.SINGULAR_PLURAL,
            targetDisplayArabic = "الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ",
            trapLabelArabic = "فخ: الجمع مقابل المفرد (العالمين / العالم)",
            expectedNormalized = "الحمد لله رب العالمين",
            expectedTokens = listOf("الحمد", "لله", "رب", "العالمين"),
            tipArabic = "أكمل نطق النون في آخر جمع المذكر السالم «العالمين»"
        ),
        CalibrationPrompt(
            id = "madd_wasl_1",
            kind = PhonemePairKind.MADD_WASL,
            targetDisplayArabic = "مَـٰلِكِ يَوْمِ الدِّينِ",
            trapLabelArabic = "فخ: المدّ الطبيعي (مالك / ملك)",
            expectedNormalized = "مالك يوم الدين",
            expectedTokens = listOf("مالك", "يوم", "الدين"),
            tipArabic = "أعطِ مدّ الألف الخنجرية حقه (حركتين) في «مَـٰلِكِ»"
        )
    )

    /**
     * Builds a focused 60-120s drill pack combining core phonetic traps with distinctive words
     * sampled directly from the currently open surah (so rescoring tunes to the user's real context).
     */
    fun buildDrillPack(
        surahNameArabic: String,
        activeAyahs: List<Ayah>
    ): List<CalibrationPrompt> {
        val pack = CORE_DRILL_PROMPTS.toMutableList()
        val firstAyah = activeAyahs.firstOrNull { it.words.size in 3..8 }
        if (firstAyah != null) {
            val rawTokens = firstAyah.words.map { it.text.trim() }.filter { it.isNotEmpty() }
            val normalizedLine = rawTokens.map { ArabicNormalizer.normalize(it) }.filter { it.isNotEmpty() }.joinToString(" ")
            if (rawTokens.isNotEmpty()) {
                pack.add(
                    CalibrationPrompt(
                        id = "surah_${firstAyah.surahNumber}_${firstAyah.number}",
                        kind = PhonemePairKind.SURAH_CONTEXT,
                        targetDisplayArabic = firstAyah.text,
                        trapLabelArabic = "معايرة سياقية: سورة $surahNameArabic • آية ${firstAyah.number}",
                        expectedNormalized = normalizedLine,
                        expectedTokens = rawTokens,
                        tipArabic = "اقرأ الآية بصوتك الطبيعي كما تتلو في الصلاة لضبط أوزان هذه السورة"
                    )
                )
            }
        }
        return pack
    }

    /**
     * Detects whether two words represent a targeted phonetic confusion pair
     * (e.g., `والتين` vs `والطين` -> `TA_TAH`, `مؤمن` vs `مؤمنون` -> `SINGULAR_PLURAL`).
     */
    fun detectConfusionPair(expectedRaw: String, heardRaw: String): String? {
        val exp = ArabicNormalizer.normalize(expectedRaw)
        val hrd = ArabicNormalizer.normalize(heardRaw)
        if (exp.isEmpty() || hrd.isEmpty() || exp == hrd) return null

        // Check singular vs plural morphology first
        if (isPluralSingularPair(exp, hrd)) {
            return PhonemePairKind.SINGULAR_PLURAL.code
        }

        // Check madd / elongation length difference (e.g. مالك vs ملك, قال vs قل)
        if (exp.replace("ا", "") == hrd.replace("ا", "") && exp != hrd) {
            return PhonemePairKind.MADD_WASL.code
        }

        // Check equal-length (or ±1) minimal pair consonant substitutions
        if (abs(exp.length - hrd.length) <= 1) {
            val minLen = min(exp.length, hrd.length)
            for (i in 0 until minLen) {
                val c1 = exp[i]
                val c2 = hrd[i]
                if (c1 == c2) continue
                for ((kind, chars) in PHONEME_GROUPS) {
                    if (c1 in chars && c2 in chars) return kind.code
                }
                // Also handle ظ <-> ض cross-confusion
                if ((c1 == 'ض' && c2 == 'ظ') || (c1 == 'ظ' && c2 == 'ض')) {
                    return PhonemePairKind.DAD_DAL.code
                }
            }
        }
        return null
    }

    fun isPluralSingularPair(a: String, b: String): Boolean {
        val n1 = ArabicNormalizer.normalize(a)
        val n2 = ArabicNormalizer.normalize(b)
        if (n1 == n2 || n1.isEmpty() || n2.isEmpty()) return false
        val (shortW, longW) = if (n1.length <= n2.length) n1 to n2 else n2 to n1
        if (shortW.length < 2) return false
        if (!longW.startsWith(shortW)) {
            // Check feminine plural swap: آية (ايه) <-> آيات (ايات)
            if (shortW.endsWith("ه") && longW == shortW.dropLast(1) + "ات") return true
            return false
        }
        val suffix = longW.removePrefix(shortW)
        return suffix in PLURAL_SUFFIXES
    }

    fun evaluateTrial(
        prompt: CalibrationPrompt,
        heardAlternatives: List<String>,
        ambientRms: Float,
        peakRms: Float,
        timestampMs: Long
    ): CalibrationTrialResult {
        val cleanAlts = heardAlternatives.map { it.trim() }.filter { it.isNotEmpty() }
        val primaryHeard = cleanAlts.firstOrNull().orEmpty()
        var matched = false
        var bestHeard = primaryHeard
        var detectedPair: String? = null

        for (alt in cleanAlts) {
            val tokens = ArabicNormalizer.tokenizeTranscript(alt)
            if (tokens.isEmpty()) continue
            val allMatch = prompt.expectedTokens.allIndexedMatch(tokens)
            if (allMatch) {
                matched = true
                bestHeard = alt
                detectedPair = null
                break
            }
            if (detectedPair == null) {
                val minLen = min(prompt.expectedTokens.size, tokens.size)
                for (i in 0 until minLen) {
                    val pair = detectConfusionPair(prompt.expectedTokens[i], tokens[i])
                    if (pair != null) {
                        detectedPair = pair
                        bestHeard = alt
                        break
                    }
                }
            }
        }
        return CalibrationTrialResult(
            promptId = prompt.id,
            kind = prompt.kind,
            expectedText = prompt.targetDisplayArabic,
            heardText = bestHeard,
            matched = matched,
            detectedConfusionKey = detectedPair,
            ambientRms = ambientRms.coerceIn(0f, 1f),
            peakRms = peakRms.coerceIn(0f, 1f),
            timestampMs = timestampMs
        )
    }

    private fun List<String>.allIndexedMatch(spoken: List<String>): Boolean {
        if (size != spoken.size) {
            // Allow single joined/split edge or exact token containment for longer surah lines
            val expJoined = joinToString("")
            val spkJoined = spoken.joinToString("")
            if (expJoined == spkJoined) return true
            return false
        }
        return indices.all { i ->
            val candidates = ArabicNormalizer.normalizeCandidates(this[i])
            ArabicNormalizer.wordsMatch(spoken[i], candidates, strictnessLevel = 2)
        }
    }

    /**
     * Deterministically computes a calibrated [VoiceProfile] from real session trials
     * and any existing user-consented Hard-Negative entries.
     */
    fun computeVoiceProfile(
        trials: List<CalibrationTrialResult>,
        hardNegatives: List<HardNegativeSample>,
        surahNumber: Int,
        nowMs: Long
    ): VoiceProfile {
        if (trials.isEmpty()) {
            val hnMap = hardNegatives.groupingBy { it.confusionPairKey }.eachCount()
            return VoiceProfile(
                isCalibrated = false,
                pairHardNegativeCounts = hnMap,
                activeSurahNumber = surahNumber
            )
        }

        val ambientSamples = trials.map { it.ambientRms }.filter { it > 0f }
        val peakSamples = trials.map { it.peakRms }.filter { it > 0f }
        val avgAmbient = if (ambientSamples.isNotEmpty()) ambientSamples.average().toFloat() else 0.10f
        val avgPeak = if (peakSamples.isNotEmpty()) peakSamples.average().toFloat() else 0.55f

        // Compute adaptive VAD noise threshold midway safely above ambient floor
        val computedVad = (avgAmbient + max(0.08f, (avgPeak - avgAmbient) * 0.22f)).coerceIn(0.12f, 0.42f)

        val confusionCounts = mutableMapOf<String, Int>()
        var matchedCount = 0
        for (t in trials) {
            if (t.matched) {
                matchedCount++
            } else {
                val key = t.detectedConfusionKey ?: t.kind.code
                confusionCounts[key] = (confusionCounts[key] ?: 0) + 1
            }
        }
        val hnCounts = hardNegatives
            .filter { it.confusionPairKey.isNotBlank() }
            .groupingBy { it.confusionPairKey }
            .eachCount()

        val accuracy = ((matchedCount.toFloat() / trials.size.toFloat()) * 100f).toInt().coerceIn(0, 100)
        val totalConfusions = confusionCounts.values.sum() + hnCounts.values.sum()

        // More measured confusions -> slightly longer end-of-word padding & higher contextual rescoring weight
        val paddingMs = (360L + (totalConfusions * 35L)).coerceIn(360L, 620L)
        val tolerance = ((totalConfusions.toFloat() / max(trials.size, 1).toFloat()) * 0.28f).coerceIn(0f, 0.35f)
        val rescoreWeight = (1.0f + (totalConfusions * 0.08f)).coerceIn(1.0f, 1.65f)

        return VoiceProfile(
            profileVersion = 1,
            isCalibrated = true,
            calibratedAtMs = nowMs,
            sampleCount = trials.size,
            accuracyPercent = accuracy,
            vadNoiseThreshold = computedVad,
            wordPaddingMs = paddingMs,
            confusableTolerance = tolerance,
            contextualRescoreWeight = rescoreWeight,
            pairConfusionCounts = confusionCounts,
            pairHardNegativeCounts = hnCounts,
            activeSurahNumber = surahNumber
        )
    }

    /**
     * Returns a conservative contextual rescoring bonus when evaluating ASR N-best alternatives
     * against expected Quranic words in the current surah scope.
     *
     * CRITICAL SAFETY RULE:
     * - Returns `0f` in [RecitationPrecisionMode.STRICT_TAJWEED] so genuine articulation mistakes
     *   (like `سراط` instead of `صراط` or `والطين` instead of `والتين`) are NEVER masked.
     */
    fun profileRescoreBonus(
        expectedWord: String,
        heardWord: String,
        profile: VoiceProfile?,
        precisionMode: RecitationPrecisionMode
    ): Float {
        if (profile == null || !profile.isCalibrated) return 0f
        if (precisionMode == RecitationPrecisionMode.STRICT_TAJWEED) return 0f
        val pairKey = detectConfusionPair(expectedWord, heardWord) ?: return 0f
        val seenCount = (profile.pairConfusionCounts[pairKey] ?: 0) +
            (profile.pairHardNegativeCounts[pairKey] ?: 0)
        if (seenCount <= 0) return 0f
        return min(0.85f, seenCount * 0.22f * profile.contextualRescoreWeight)
    }
}
