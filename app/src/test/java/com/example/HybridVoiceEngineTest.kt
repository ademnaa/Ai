package com.example

import com.example.data.model.Ayah
import com.example.data.model.AyahWord
import com.example.data.model.WordState
import com.example.speech.ActiveEngineRoute
import com.example.speech.ArabicNormalizer
import com.example.speech.ConstrainedQuranDecoder
import com.example.speech.EngineRoutePreference
import com.example.speech.HybridEngineState
import com.example.speech.HybridVoiceRouter
import com.example.speech.NetworkHealthSnapshot
import com.example.speech.RecitationMatcher
import com.example.speech.RecitationPrecisionMode
import com.example.speech.WordCursor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HybridVoiceEngineTest {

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
    fun router_switchesOnlineToOfflineAndBackWithHysteresis() {
        val router = HybridVoiceRouter(
            highLatencyFallbackMs = 2400L,
            lowLatencyRecoverMs = 1350L,
            maxConsecutiveFailures = 2,
            recoveryGoodSamples = 2,
            minSwitchCooldownMs = 2500L
        )

        // Start online
        assertEquals(ActiveEngineRoute.ONLINE, router.onSessionStarted(isConnected = true, nowMs = 0L))
        assertTrue(router.engineState.value is HybridEngineState.OnlineActive)

        // Immediate network drop bypasses cooldown and drops to offline
        val drop = router.evaluateNetworkHealth(NetworkHealthSnapshot(isConnected = false), nowMs = 500L)
        assertEquals(ActiveEngineRoute.OFFLINE, drop)
        assertEquals(ActiveEngineRoute.OFFLINE, router.activeRoute.value)
        assertTrue(router.engineState.value is HybridEngineState.OfflineActive)

        // First healthy sample alone should NOT flap back yet (recoveryGoodSamples = 2)
        val firstGood = router.onLatencySample(latencyMs = 900L, isConnected = true, nowMs = 4000L)
        assertNull(firstGood)
        assertEquals(ActiveEngineRoute.OFFLINE, router.activeRoute.value)

        // Second healthy sample after cooldown upgrades cleanly back to ONLINE
        val secondGood = router.onLatencySample(latencyMs = 850L, isConnected = true, nowMs = 4500L)
        assertEquals(ActiveEngineRoute.ONLINE, secondGood)
        assertEquals(ActiveEngineRoute.ONLINE, router.activeRoute.value)
    }

    @Test
    fun router_fallsBackToOfflineOnHighLatencyEma() {
        val router = HybridVoiceRouter(highLatencyFallbackMs = 2000L, minSwitchCooldownMs = 1000L)
        assertEquals(ActiveEngineRoute.ONLINE, router.onSessionStarted(isConnected = true, nowMs = 0L))

        // Spike above 2000ms sets EMA > 2000ms immediately
        val switched = router.onLatencySample(latencyMs = 3100L, isConnected = true, nowMs = 2000L)
        assertEquals(ActiveEngineRoute.OFFLINE, switched)
    }

    @Test
    fun router_fallsBackAfterConsecutiveNetworkFailures() {
        val router = HybridVoiceRouter(maxConsecutiveFailures = 2, minSwitchCooldownMs = 1000L)
        router.onSessionStarted(isConnected = true, nowMs = 0L)

        // Single transient error keeps ONLINE
        assertNull(router.onNetworkFailure(isConnected = true, nowMs = 2000L))
        assertEquals(ActiveEngineRoute.ONLINE, router.activeRoute.value)

        // Second consecutive error switches to OFFLINE
        val second = router.onNetworkFailure(isConnected = true, nowMs = 3500L)
        assertEquals(ActiveEngineRoute.OFFLINE, second)
    }

    @Test
    fun router_respectsManualOverrides() {
        val router = HybridVoiceRouter()
        router.onSessionStarted(isConnected = true, nowMs = 0L)

        val forcedOffline = router.setRoutePreference(EngineRoutePreference.FORCE_OFFLINE, isConnected = true, nowMs = 500L)
        assertEquals(ActiveEngineRoute.OFFLINE, forcedOffline)
        // Even with strong connection, stays OFFLINE
        assertNull(router.evaluateNetworkHealth(NetworkHealthSnapshot(isConnected = true, lastLatencyMs = 200L), nowMs = 5000L))
        assertEquals(ActiveEngineRoute.OFFLINE, router.activeRoute.value)

        // Forcing ONLINE when disconnected safely runs OFFLINE temporarily
        val forcedOnlineNoNet = router.setRoutePreference(EngineRoutePreference.FORCE_ONLINE, isConnected = false, nowMs = 6000L)
        assertNull(forcedOnlineNoNet)
        assertEquals(ActiveEngineRoute.OFFLINE, router.activeRoute.value)

        // Once network arrives, honors FORCE_ONLINE immediately
        val onlineNow = router.evaluateNetworkHealth(NetworkHealthSnapshot(isConnected = true), nowMs = 9500L)
        assertEquals(ActiveEngineRoute.ONLINE, onlineNow)
    }

    @Test
    fun normalizer_stripsAyahOrnamentsAndDigits() {
        val tokens = ArabicNormalizer.tokenizeTranscript("ٱلْحَمْدُ لِلَّهِ رَبِّ ٱلْعَـٰلَمِينَ ﴿٢﴾ 3 ۝")
        assertEquals(listOf("الحمد", "لله", "رب", "العلمين"), tokens)
        assertTrue(ArabicNormalizer.wordsMatch("العالمين", ArabicNormalizer.normalizeCandidates("ٱلْعَـٰلَمِينَ")))
    }

    @Test
    fun matcher_interimResultsNeverMarkWordsRed() {
        val fatihah = listOf(
            buildAyah(1, 1, listOf("بِسْمِ", "اللَّهِ", "الرَّحْمَنِ", "الرَّحِيمِ")),
            buildAyah(1, 2, listOf("الْحَمْدُ", "لِلَّهِ", "رَبِّ", "الْعَالَمِينَ"))
        )

        // Simulate interim transcript skipping "اللَّهِ" and hearing "الرحمن الرحيم"
        val interimResult = RecitationMatcher.alignFromAnchor(
            ayahs = fatihah,
            anchorCursor = WordCursor(0, 0),
            spokenTokens = listOf("بسم", "الرحمن", "الرحيم"),
            recordMistakes = false,
            strictnessLevel = RecitationPrecisionMode.FLEXIBLE_MEMORIZATION.strictnessLevel,
            lookaheadOverride = RecitationPrecisionMode.FLEXIBLE_MEMORIZATION.slidingWindowSize
        )

        assertEquals(0, interimResult.missedWordCount)
        assertTrue(interimResult.detectedMistakes.isEmpty())
        assertTrue(interimResult.ayahs.flatMap { it.words }.none { it.state == WordState.MISSED })
    }

    @Test
    fun matcher_finalResultFlagsSkippedWordOnlyWhenCommitted() {
        val ayah = buildAyah(1, 1, listOf("بِسْمِ", "اللَّهِ", "الرَّحْمَنِ", "الرَّحِيمِ"))

        val finalResult = RecitationMatcher.alignFromAnchor(
            ayahs = listOf(ayah),
            anchorCursor = WordCursor(0, 0),
            spokenTokens = listOf("بسم", "الرحمن", "الرحيم"),
            recordMistakes = true,
            strictnessLevel = RecitationPrecisionMode.STRICT_TAJWEED.strictnessLevel,
            lookaheadOverride = RecitationPrecisionMode.STRICT_TAJWEED.slidingWindowSize
        )

        assertEquals(1, finalResult.missedWordCount)
        assertEquals(WordState.MISSED, finalResult.ayahs[0].words[1].state)
        assertEquals(1, finalResult.detectedMistakes.size)
        assertTrue(finalResult.alignmentConfidence > 0f)
    }

    @Test
    fun constrainedDecoder_filtersNoiseAndSingleStrayTokensOffline() {
        val ayahs = listOf(
            buildAyah(1, 6, listOf("اهْدِنَا", "الصِّرَاطَ", "الْمُسْتَقِيمَ")),
            buildAyah(1, 7, listOf("صِرَاطَ", "الَّذِينَ", "أَنْعَمْتَ", "عَلَيْهِمْ"))
        )
        val scope = ConstrainedQuranDecoder.buildScope(
            ayahs = ayahs,
            anchorCursor = WordCursor(0, 0),
            surahNameArabic = "الفاتحة",
            pageNumber = 1
        )
        assertTrue(scope.vocabularySize >= 6)

        val hypothesis = ConstrainedQuranDecoder.decodeBestHypothesis(
            ayahs = ayahs,
            anchorCursor = WordCursor(0, 0),
            alternatives = listOf("اه ام اهدنا ف الصراط المستقيم"),
            asrConfidences = listOf(0.75f),
            route = ActiveEngineRoute.OFFLINE,
            precisionMode = RecitationPrecisionMode.FLEXIBLE_MEMORIZATION,
            scope = scope
        )

        assertEquals(listOf("اهدنا", "الصراط", "المستقيم"), hypothesis.tokens)
        assertTrue(hypothesis.suppressedOutOfScopeCount >= 1)
        assertEquals(ActiveEngineRoute.OFFLINE, hypothesis.activeRoute)
        assertTrue(hypothesis.confidence > 0.6f)
    }

    @Test
    fun constrainedDecoder_preservesGenuineWrongWordSubstitution() {
        val ayahs = listOf(
            buildAyah(1, 6, listOf("اهْدِنَا", "الصِّرَاطَ", "الْمُسْتَقِيمَ"))
        )
        val scope = ConstrainedQuranDecoder.buildScope(
            ayahs = ayahs,
            anchorCursor = WordCursor(0, 0),
            surahNameArabic = "الفاتحة",
            pageNumber = 1
        )

        // Spoken wrong word "سراط" instead of "صراط" or "الطريق" must NOT be silently erased
        val hypothesis = ConstrainedQuranDecoder.decodeBestHypothesis(
            ayahs = ayahs,
            anchorCursor = WordCursor(0, 0),
            alternatives = listOf("اهدنا الطريق المستقيم"),
            asrConfidences = listOf(0.92f),
            route = ActiveEngineRoute.OFFLINE,
            precisionMode = RecitationPrecisionMode.STRICT_TAJWEED,
            scope = scope
        )
        assertTrue("الطريق" in hypothesis.tokens)

        val aligned = RecitationMatcher.alignFromAnchor(
            ayahs = ayahs,
            anchorCursor = WordCursor(0, 0),
            spokenTokens = hypothesis.tokens,
            recordMistakes = true,
            strictnessLevel = RecitationPrecisionMode.STRICT_TAJWEED.strictnessLevel,
            lookaheadOverride = RecitationPrecisionMode.STRICT_TAJWEED.slidingWindowSize
        )
        assertEquals(1, aligned.missedWordCount)
        assertEquals(WordState.MISSED, aligned.ayahs[0].words[1].state)
    }

    @Test
    fun matcher_strictVsFlexiblePrecisionWindow() {
        // Strict Tajweed: "سراط" vs "الصراط" / "قال" vs "قل"
        assertFalse(
            ArabicNormalizer.wordsMatch(
                "قل",
                ArabicNormalizer.normalizeCandidates("قَالَ"),
                strictnessLevel = RecitationPrecisionMode.STRICT_TAJWEED.strictnessLevel
            )
        )
        assertFalse(
            ArabicNormalizer.wordsMatch(
                "سراط",
                ArabicNormalizer.normalizeCandidates("صِرَاطَ"),
                strictnessLevel = RecitationPrecisionMode.STRICT_TAJWEED.strictnessLevel
            )
        )
        assertEquals(3, RecitationPrecisionMode.STRICT_TAJWEED.slidingWindowSize)
        assertEquals(5, RecitationPrecisionMode.FLEXIBLE_MEMORIZATION.slidingWindowSize)
    }

    @Test
    fun router_sessionSeamlessnessKeepsScopeAndConfidence() {
        val router = HybridVoiceRouter(minSwitchCooldownMs = 0L)
        router.updateScopeMetadata(wordCount = 42, label = "سورة الفاتحة", hasModelPack = false, hasCustomAsr = false)
        router.updateConfidence(0.88f)
        router.onSessionStarted(isConnected = true, nowMs = 0L)

        val online = router.engineState.value as? HybridEngineState.OnlineActive
        assertNotNull(online)
        assertEquals(88, online!!.confidencePercent)

        // Drop offline — confidence & scope remain intact for UI continuity
        router.evaluateNetworkHealth(NetworkHealthSnapshot(isConnected = false), nowMs = 100L)
        val offline = router.engineState.value as? HybridEngineState.OfflineActive
        assertNotNull(offline)
        assertEquals(42, offline!!.constrainedWordCount)
        assertEquals(88, offline.confidencePercent)
    }
}
