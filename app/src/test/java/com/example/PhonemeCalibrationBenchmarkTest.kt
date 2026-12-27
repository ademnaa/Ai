package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.VoiceProfileStore
import com.example.data.model.Ayah
import com.example.data.model.AyahWord
import com.example.data.model.WordState
import com.example.speech.ActiveEngineRoute
import com.example.speech.ArabicNormalizer
import com.example.speech.ConstrainedQuranDecoder
import com.example.speech.HardNegativeSample
import com.example.speech.HybridVoiceRouter
import com.example.speech.NetworkHealthSnapshot
import com.example.speech.PhonemeCalibrationEngine
import com.example.speech.PhonemePairKind
import com.example.speech.RecitationMatcher
import com.example.speech.RecitationPrecisionMode
import com.example.speech.VadNoiseGate
import com.example.speech.VoiceProfile
import com.example.speech.WordCursor
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Comprehensive Benchmark & Regression Suite for:
 * - Minimal-pair phoneme confusion detection (`ت/ط`, `س/ص`, `ذ/ز/ظ`, `ق/ك`, `ض/د/ظ`)
 * - Singular vs plural morphology (`مؤمن/مؤمنون`, `العالمين/العالم`, `آية/آيات`)
 * - Madd / Wasl length differences (`مالك/ملك`, `قال/قل`)
 * - Safety guard: `STRICT_TAJWEED` MUST yield 0% masked errors (`profileRescoreBonus == 0f`)
 * - Calibrated `VadNoiseGate` background-noise rejection
 * - Seamless `Online -> Offline -> Online` switching preserving cursor & `VoiceProfile`
 * - Local `VoiceProfileStore` persistence, explicit-consent Hard-Negative Bank enforcement, export/import & reset
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhonemeCalibrationBenchmarkTest {

    private fun buildAyah(surah: Int, number: Int, words: List<String>, page: Int = 1): Ayah = Ayah(
        surahNumber = surah,
        number = number,
        text = words.joinToString(" "),
        page = page,
        juz = 1,
        words = words.mapIndexed { idx, w ->
            AyahWord(
                index = idx,
                text = w,
                normalizedForms = ArabicNormalizer.normalizeCandidates(w),
                state = if (number == 1 && idx == 0) WordState.CURRENT else WordState.PENDING
            )
        }
    )

    @Test
    fun benchmark_confusionPairDetectionCoversAllQuranicTraps() {
        val cases = listOf(
            Triple("والتين", "والطين", PhonemePairKind.TA_TAH.code),
            Triple("طين", "تين", PhonemePairKind.TA_TAH.code),
            Triple("صراط", "سراط", PhonemePairKind.SIN_SAD.code),
            Triple("المستقيم", "المصتقيم", PhonemePairKind.SIN_SAD.code),
            Triple("الذكر", "الزكر", PhonemePairKind.DHAL_ZAY_ZAH.code),
            Triple("الذكر", "الظكر", PhonemePairKind.DHAL_ZAY_ZAH.code),
            Triple("قل", "كل", PhonemePairKind.QAF_KAF.code),
            Triple("الضالين", "الظالين", PhonemePairKind.DAD_DAL.code),
            Triple("الضالين", "الدالين", PhonemePairKind.DAD_DAL.code),
            Triple("مؤمن", "مؤمنون", PhonemePairKind.SINGULAR_PLURAL.code),
            Triple("العالم", "العالمين", PhonemePairKind.SINGULAR_PLURAL.code),
            Triple("آية", "آيات", PhonemePairKind.SINGULAR_PLURAL.code),
            Triple("مالك", "ملك", PhonemePairKind.MADD_WASL.code),
            Triple("قال", "قل", PhonemePairKind.MADD_WASL.code)
        )

        var detected = 0
        for ((expected, heard, expectedCode) in cases) {
            val got = PhonemeCalibrationEngine.detectConfusionPair(expected, heard)
            assertEquals("Mismatch for $expected vs $heard", expectedCode, got)
            if (got == expectedCode) detected++
        }
        val accuracy = detected.toFloat() / cases.size.toFloat()
        assertEquals("Expected 100% trap detection across benchmark pairs", 1.0f, accuracy, 0.001f)
    }

    @Test
    fun benchmark_drillPackIncludesCoreTrapsAndCurrentSurahContext() {
        val surahAyahs = listOf(
            buildAyah(95, 1, listOf("وَالتِّينِ", "وَالزَّيْتُونِ")),
            buildAyah(95, 2, listOf("وَطُورِ", "سِينِينَ")),
            buildAyah(95, 3, listOf("وَهَـٰذَا", "الْبَلَدِ", "الْأَمِينِ"))
        )
        val pack = PhonemeCalibrationEngine.buildDrillPack("التين", surahAyahs)
        assertTrue(pack.size >= 9)
        assertTrue(pack.any { it.kind == PhonemePairKind.TA_TAH })
        assertTrue(pack.any { it.kind == PhonemePairKind.SIN_SAD })
        assertTrue(pack.any { it.kind == PhonemePairKind.DHAL_ZAY_ZAH })
        assertTrue(pack.any { it.kind == PhonemePairKind.QAF_KAF })
        assertTrue(pack.any { it.kind == PhonemePairKind.SINGULAR_PLURAL })
        assertTrue(pack.any { it.kind == PhonemePairKind.MADD_WASL })
        val contextPrompt = pack.firstOrNull { it.kind == PhonemePairKind.SURAH_CONTEXT }
        assertNotNull("Expected a dynamic prompt from current surah", contextPrompt)
        assertTrue(contextPrompt!!.trapLabelArabic.contains("التين"))
    }

    @Test
    fun benchmark_calibrationComputesDeterministicProfileAndAccuracyMetrics() {
        val pack = PhonemeCalibrationEngine.buildDrillPack("الفاتحة", emptyList())
        val simulatedTranscripts = mapOf(
            "tin_vs_tin_1" to listOf("والطين والزيتون"),       // TA_TAH confusion
            "tin_vs_tin_2" to listOf("من طين"),                 // Exact match
            "sad_vs_sin" to listOf("اهدنا السراط المستقيم"),    // SIN_SAD confusion
            "dhal_zay_zah" to listOf("ذلك الكتاب"),             // Exact match
            "qaf_vs_kaf" to listOf("كل هو الله احد"),           // QAF_KAF confusion
            "dad_vs_zah" to listOf("ولا الضالين"),              // Exact match
            "singular_plural_1" to listOf("الحمد لله رب العالمين"), // Exact match
            "madd_wasl_1" to listOf("مالك يوم الدين")           // Exact match
        )

        val trials = pack.mapIndexed { idx, prompt ->
            PhonemeCalibrationEngine.evaluateTrial(
                prompt = prompt,
                heardAlternatives = simulatedTranscripts[prompt.id] ?: listOf(prompt.expectedNormalized),
                ambientRms = 0.14f,
                peakRms = 0.72f,
                timestampMs = 1_000L + idx * 10_000L
            )
        }

        val profile = PhonemeCalibrationEngine.computeVoiceProfile(
            trials = trials,
            hardNegatives = emptyList(),
            surahNumber = 1,
            nowMs = 99_000L
        )

        assertTrue(profile.isCalibrated)
        assertEquals(8, profile.sampleCount)
        assertEquals(62, profile.accuracyPercent) // 5 / 8 matched
        assertEquals(1, profile.pairConfusionCounts[PhonemePairKind.TA_TAH.code])
        assertEquals(1, profile.pairConfusionCounts[PhonemePairKind.SIN_SAD.code])
        assertEquals(1, profile.pairConfusionCounts[PhonemePairKind.QAF_KAF.code])
        assertTrue("Adaptive VAD should sit safely above 0.14 ambient floor", profile.vadNoiseThreshold > 0.20f)
        assertTrue("Word padding should grow when confusions exist", profile.wordPaddingMs > 360L)
        assertTrue("Contextual rescore weight should exceed baseline", profile.contextualRescoreWeight > 1.0f)
    }

    @Test
    fun benchmark_strictTajweedMasksZeroErrorsWhileFlexibleAppliesBoundedBonus() {
        val calibratedProfile = VoiceProfile(
            isCalibrated = true,
            sampleCount = 8,
            accuracyPercent = 65,
            vadNoiseThreshold = 0.26f,
            wordPaddingMs = 465L,
            confusableTolerance = 0.14f,
            contextualRescoreWeight = 1.24f,
            pairConfusionCounts = mapOf(
                PhonemePairKind.TA_TAH.code to 2,
                PhonemePairKind.SIN_SAD.code to 2,
                PhonemePairKind.QAF_KAF.code to 1,
                PhonemePairKind.SINGULAR_PLURAL.code to 1
            ),
            pairHardNegativeCounts = mapOf(
                PhonemePairKind.TA_TAH.code to 2
            )
        )

        val intentionalMistakePairs = listOf(
            "والتين" to "والطين",
            "صراط" to "سراط",
            "قل" to "كل",
            "مؤمن" to "مؤمنون"
        )

        var strictMaskedCount = 0
        for ((expected, wrongHeard) in intentionalMistakePairs) {
            val strictBonus = PhonemeCalibrationEngine.profileRescoreBonus(
                expectedWord = expected,
                heardWord = wrongHeard,
                profile = calibratedProfile,
                precisionMode = RecitationPrecisionMode.STRICT_TAJWEED
            )
            if (strictBonus > 0f) strictMaskedCount++
            assertEquals("STRICT_TAJWEED must never mask $expected vs $wrongHeard", 0f, strictBonus, 0.0f)

            val flexBonus = PhonemeCalibrationEngine.profileRescoreBonus(
                expectedWord = expected,
                heardWord = wrongHeard,
                profile = calibratedProfile,
                precisionMode = RecitationPrecisionMode.FLEXIBLE_MEMORIZATION
            )
            assertTrue("FLEXIBLE mode should apply positive conservative bonus for $expected vs $wrongHeard", flexBonus > 0f)
            assertTrue("FLEXIBLE bonus must remain bounded <= 0.85f", flexBonus <= 0.85f)
        }
        assertEquals(0, strictMaskedCount)
    }

    @Test
    fun benchmark_calibratedVadRejectsBackgroundNoiseAndAcceptsSpeech() {
        val gate = VadNoiseGate()
        gate.setNoiseFilterEnabled(true)
        gate.applyCalibration(noiseThreshold = 0.28f, wordPaddingMs = 460L)

        // Room fan / street hum stays below 0.28
        assertFalse(gate.onRmsLevel(0.18f, 100L))
        assertFalse(gate.onRmsLevel(0.24f, 200L))
        assertEquals(0.28f, gate.currentThreshold(), 0.001f)

        // Clear recitation rises above calibrated floor
        assertTrue(gate.onRmsLevel(0.55f, 350L))
        // Short pause within calibrated 460ms hangover stays open (prevents clipping word endings)
        assertTrue(gate.onRmsLevel(0.15f, 650L))
        // Extended silence after hangover closes cleanly
        assertFalse(gate.onRmsLevel(0.10f, 1200L))
    }

    @Test
    fun benchmark_onlineOfflineOnlineSwitchPreservesCursorAndVoiceProfile() {
        val router = HybridVoiceRouter(
            highLatencyFallbackMs = 2400L,
            lowLatencyRecoverMs = 1350L,
            maxConsecutiveFailures = 2,
            recoveryGoodSamples = 2,
            minSwitchCooldownMs = 2000L
        )
        val profile = VoiceProfile(
            isCalibrated = true,
            sampleCount = 8,
            accuracyPercent = 75,
            vadNoiseThreshold = 0.25f,
            wordPaddingMs = 430L,
            contextualRescoreWeight = 1.16f,
            pairConfusionCounts = mapOf(PhonemePairKind.TA_TAH.code to 1)
        )
        val ayahs = listOf(
            buildAyah(95, 1, listOf("وَالتِّينِ", "وَالزَّيْتُونِ")),
            buildAyah(95, 2, listOf("وَطُورِ", "سِينِينَ"))
        )

        // 1. Start online and match first word
        assertEquals(ActiveEngineRoute.ONLINE, router.onSessionStarted(isConnected = true, nowMs = 0L))
        val step1 = RecitationMatcher.alignFromAnchor(
            ayahs = ayahs,
            anchorCursor = WordCursor(0, 0),
            spokenTokens = ArabicNormalizer.tokenizeTranscript("والتين"),
            recordMistakes = true,
            strictnessLevel = RecitationPrecisionMode.FLEXIBLE_MEMORIZATION.strictnessLevel,
            lookaheadOverride = RecitationPrecisionMode.FLEXIBLE_MEMORIZATION.slidingWindowSize
        )
        assertEquals(WordCursor(0, 1), step1.cursor)

        // 2. Network drops -> seamless offline switch WITHOUT resetting cursor
        val offlineSwitch = router.evaluateNetworkHealth(NetworkHealthSnapshot(isConnected = false), nowMs = 1000L)
        assertEquals(ActiveEngineRoute.OFFLINE, offlineSwitch)
        val scope = ConstrainedQuranDecoder.buildScope(step1.ayahs, step1.cursor, "التين", 597)
        val hypOffline = ConstrainedQuranDecoder.decodeBestHypothesis(
            ayahs = step1.ayahs,
            anchorCursor = step1.cursor,
            alternatives = listOf("والزيتون"),
            asrConfidences = listOf(0.8f),
            route = ActiveEngineRoute.OFFLINE,
            precisionMode = RecitationPrecisionMode.FLEXIBLE_MEMORIZATION,
            scope = scope,
            voiceProfile = profile
        )
        val step2 = RecitationMatcher.alignFromAnchor(
            ayahs = step1.ayahs,
            anchorCursor = step1.cursor,
            spokenTokens = hypOffline.tokens,
            recordMistakes = true
        )
        assertEquals(WordCursor(1, 0), step2.cursor)

        // 3. Network recovers with two good latency samples -> returns ONLINE, profile remains intact
        assertEquals(null, router.onLatencySample(latencyMs = 900L, isConnected = true, nowMs = 4000L))
        val onlineSwitch = router.onLatencySample(latencyMs = 850L, isConnected = true, nowMs = 5000L)
        assertEquals(ActiveEngineRoute.ONLINE, onlineSwitch)
        assertTrue(profile.isCalibrated)
        assertEquals(0.25f, profile.vadNoiseThreshold, 0.001f)
    }

    @Test
    fun benchmark_voiceProfileStoreRoundTripEnforcesConsentAndResetsCleanly() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = VoiceProfileStore(context)

        val profile = VoiceProfile(
            isCalibrated = true,
            calibratedAtMs = 123_456L,
            sampleCount = 9,
            accuracyPercent = 78,
            vadNoiseThreshold = 0.27f,
            wordPaddingMs = 470L,
            confusableTolerance = 0.12f,
            contextualRescoreWeight = 1.28f,
            pairConfusionCounts = mapOf(PhonemePairKind.TA_TAH.code to 2),
            pairHardNegativeCounts = mapOf(PhonemePairKind.SIN_SAD.code to 1),
            activeSurahNumber = 95
        )
        val consented = HardNegativeSample(
            id = "hn-1",
            surahNumber = 1,
            surahName = "الفاتحة",
            ayahNumber = 6,
            expectedWord = "الصراط",
            heardWord = "السراط",
            confusionPairKey = PhonemePairKind.SIN_SAD.code,
            timestampMs = 555_000L,
            consentGiven = true
        )
        val unconsented = consented.copy(id = "hn-unconsented", consentGiven = false)

        store.saveProfile(profile)
        store.saveHardNegatives(listOf(consented, unconsented))

        val loadedProfile = store.loadProfile()
        assertEquals(profile.isCalibrated, loadedProfile.isCalibrated)
        assertEquals(profile.accuracyPercent, loadedProfile.accuracyPercent)
        assertEquals(profile.vadNoiseThreshold, loadedProfile.vadNoiseThreshold, 0.001f)
        assertEquals(profile.wordPaddingMs, loadedProfile.wordPaddingMs)
        assertEquals(2, loadedProfile.pairConfusionCounts[PhonemePairKind.TA_TAH.code])

        // Consent guard: only consented entries are ever loaded back
        val loadedHn = store.loadHardNegatives()
        assertEquals(1, loadedHn.size)
        assertEquals("hn-1", loadedHn.first().id)

        // Export & import bundle JSON round-trip
        val bundleJson = store.exportBundleJson(loadedProfile, loadedHn)
        val imported = store.importProfileFromJson(bundleJson)
        assertTrue(imported.isSuccess)
        assertEquals(9, imported.getOrThrow().sampleCount)
        assertEquals(95, imported.getOrThrow().activeSurahNumber)

        // Clean reset wipes profile & hard negatives safely
        val reset = store.resetProfile()
        assertFalse(reset.isCalibrated)
        store.clearHardNegatives()
        assertTrue(store.loadHardNegatives().isEmpty())
    }
}
