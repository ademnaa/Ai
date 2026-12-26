package com.example

import com.example.data.model.Ayah
import com.example.data.model.AyahWord
import com.example.data.model.SurahCatalog
import com.example.data.model.WordState
import com.example.speech.ArabicNormalizer
import com.example.speech.RecitationMatcher
import com.example.speech.WordCursor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArabicRecitationTest {

    @Test
    fun normalizer_stripsTashkeelAndUnifiesLetters() {
        assertEquals("الحمد", ArabicNormalizer.normalize("الْحَمْدُ"))
        assertEquals("الصراط", ArabicNormalizer.normalize("ٱلصِّرَاطَ"))
        assertEquals("انا", ArabicNormalizer.normalize("إِنَّا"))
        assertEquals("رحمه", ArabicNormalizer.normalize("رَحْمَةً"))
        assertEquals("علي", ArabicNormalizer.normalize("عَلَى"))
    }

    @Test
    fun normalizer_matchesUthmaniDaggerAlefVariants() {
        val rahmanCandidates = ArabicNormalizer.normalizeCandidates("ٱلرَّحْمَـٰنِ")
        assertTrue(ArabicNormalizer.wordsMatch("الرحمن", rahmanCandidates))

        val malikiCandidates = ArabicNormalizer.normalizeCandidates("مَـٰلِكِ")
        assertTrue(ArabicNormalizer.wordsMatch("مالك", malikiCandidates))

        val alaminCandidates = ArabicNormalizer.normalizeCandidates("ٱلْعَـٰلَمِينَ")
        assertTrue(ArabicNormalizer.wordsMatch("العالمين", alaminCandidates))
    }

    @Test
    fun normalizer_rejectsDifferentWords() {
        val targets = ArabicNormalizer.normalizeCandidates("الْكَوْثَرَ")
        assertFalse(ArabicNormalizer.wordsMatch("الناس", targets))
    }

    @Test
    fun matcher_advancesAndCompletesAyah() {
        val ayah = buildAyah(1, listOf("بِسْمِ", "اللَّهِ", "الرَّحْمَنِ", "الرَّحِيمِ"))
        val result = RecitationMatcher.matchTokens(
            ayahs = listOf(ayah),
            startCursor = WordCursor(0, 0),
            spokenTokens = listOf("بسم", "الله", "الرحمن", "الرحيم"),
            isFinalUtterance = true
        )

        assertTrue(result.ayahs[0].isCompleted)
        assertEquals(listOf(0), result.completedAyahIndices)
        assertTrue(result.ayahs[0].words.all { it.state == WordState.MATCHED })
    }

    @Test
    fun matcher_flagsSkippedWordAsMissedAndRecovers() {
        val ayah = buildAyah(1, listOf("الْحَمْدُ", "لِلَّهِ", "رَبِّ", "الْعَالَمِينَ"))
        val result = RecitationMatcher.matchTokens(
            ayahs = listOf(ayah),
            startCursor = WordCursor(0, 0),
            spokenTokens = listOf("الحمد", "رب"),
            isFinalUtterance = false
        )

        assertEquals(WordState.MATCHED, result.ayahs[0].words[0].state)
        assertEquals(WordState.MISSED, result.ayahs[0].words[1].state)
        assertEquals(WordState.MATCHED, result.ayahs[0].words[2].state)
        assertEquals(WordState.CURRENT, result.ayahs[0].words[3].state)
    }

    @Test
    fun matcher_recoversPreviouslyMissedWord() {
        val ayah = buildAyah(1, listOf("الْحَمْدُ", "لِلَّهِ", "رَبِّ", "الْعَالَمِينَ"))
        val step1 = RecitationMatcher.matchTokens(
            ayahs = listOf(ayah),
            startCursor = WordCursor(0, 0),
            spokenTokens = listOf("الحمد", "رب"),
            isFinalUtterance = false
        )
        val step2 = RecitationMatcher.matchTokens(
            ayahs = step1.ayahs,
            startCursor = step1.cursor,
            spokenTokens = listOf("لله"),
            isFinalUtterance = false
        )

        assertEquals(WordState.MATCHED, step2.ayahs[0].words[1].state)
    }

    @Test
    fun catalog_containsAll114SurahsAnd6236TotalVerses() {
        assertEquals(114, SurahCatalog.allSurahs.size)
        assertEquals((1..114).toList(), SurahCatalog.allSurahs.map { it.number })
        assertEquals(6236, SurahCatalog.allSurahs.sumOf { it.verseCount })
    }

    private fun buildAyah(number: Int, words: List<String>): Ayah {
        val ayahWords = words.mapIndexed { idx, w ->
            AyahWord(
                index = idx,
                text = w,
                normalizedForms = ArabicNormalizer.normalizeCandidates(w),
                state = if (idx == 0) WordState.CURRENT else WordState.PENDING
            )
        }
        return Ayah(number = number, text = words.joinToString(" "), words = ayahWords)
    }
}
