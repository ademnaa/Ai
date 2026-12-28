package com.example

import com.example.data.model.Ayah
import com.example.data.model.AyahWord
import com.example.data.model.WordState
import com.example.speech.ActiveEngineRoute
import com.example.speech.ArabicNormalizer
import com.example.speech.HybridVoiceRouter
import com.example.speech.NetworkHealthSnapshot
import com.example.speech.RecitationMatcher
import com.example.speech.WordCursor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecitationRegressionTest {

    private fun ayah(text: String, number: Int = 1) = Ayah(
        number = number,
        text = text,
        words = text.split(" ").mapIndexed { i, w -> AyahWord(i, w, ArabicNormalizer.normalizeCandidates(w)) }
    )

    private val nas = listOf(ayah("قُلْ أَعُوذُ بِرَبِّ ٱلنَّاسِ"), ayah("مَلِكِ ٱلنَّاسِ", 2))

    private fun align(ayahs: List<Ayah>, spoken: String, cursor: WordCursor = WordCursor(0, 0), level: Int = 1) =
        RecitationMatcher.alignFromAnchor(ayahs, cursor, ArabicNormalizer.tokenizeTranscript(spoken), true, level)

    @Test
    fun confusableLetterIsAmberWhenFlexibleAndRedWhenStrict() {
        val tin = listOf(ayah("وَٱلتِّينِ وَٱلزَّيْتُونِ"))
        val flexible = align(tin, "والطين والزيتون")
        assertEquals(WordState.HINTED, flexible.ayahs[0].words[0].state)
        assertTrue(flexible.detectedMistakes.isEmpty())
        assertEquals("والطين", flexible.uncertainWords.single().spokenWord)
        assertEquals(WordState.MISSED, align(tin, "والطين والزيتون", level = 2).ayahs[0].words[0].state)
    }

    @Test
    fun userConfirmedPairIsAcceptedOnlyWhenFlexible() {
        val tin = listOf(ayah("وَٱلتِّينِ وَٱلزَّيْتُونِ"))
        val pairs = setOf("والتين" to "والطين")
        val res = RecitationMatcher.alignFromAnchor(
            tin, WordCursor(0, 0), listOf("والطين", "والزيتون"), true, 1, acceptedPairs = pairs
        )
        assertTrue(res.ayahs[0].isCompleted)
    }

    @Test
    fun pluralEndingsAreNotInterchangeable() {
        val target = ArabicNormalizer.normalizeCandidates("ٱلْمُؤْمِنُونَ")
        for (level in 0..2) {
            assertFalse(ArabicNormalizer.wordsMatch(ArabicNormalizer.normalize("المؤمنين"), target, level))
        }
    }

    @Test
    fun uthmaniSingleLamLaylMatches() {
        assertTrue(ArabicNormalizer.wordsMatch("الليل", ArabicNormalizer.normalizeCandidates("ٱلَّيْلِ"), 2))
    }

    @Test
    fun wordsLostWhileRecognizerRestartsAreNotRed() {
        val res = align(nas, "برب الناس")
        assertTrue(res.detectedMistakes.isEmpty())
        assertEquals(WordState.HINTED, res.ayahs[0].words[0].state)
    }

    @Test
    fun goingBackToRepeatIsNotAMistake() {
        val first = align(nas, "قل اعوذ")
        val again = align(first.ayahs, "قل اعوذ", first.cursor)
        assertTrue(again.detectedMistakes.isEmpty())
    }

    @Test
    fun versesContainingCommandWordsAreRecognisedAsRecitation() {
        val alaq = listOf(ayah("ٱقْرَأْ بِٱسْمِ رَبِّكَ ٱلَّذِى خَلَقَ"))
        assertTrue(RecitationMatcher.looksLikeRecitation(alaq, WordCursor(0, 0), listOf("اقرا باسم ربك")))
        assertFalse(RecitationMatcher.looksLikeRecitation(alaq, WordCursor(0, 0), listOf("افتح سورة الكهف")))
    }

    @Test
    fun routerReturnsOnlineAfterNetworkComesBack() {
        val router = HybridVoiceRouter()
        router.onSessionStarted(true, 0)
        router.onLatencySample(900, true, 1_000)
        router.evaluateNetworkHealth(NetworkHealthSnapshot(false), 10_000)
        router.evaluateNetworkHealth(NetworkHealthSnapshot(true), 60_000)
        assertEquals(ActiveEngineRoute.ONLINE, router.activeRoute.value)
    }
}
