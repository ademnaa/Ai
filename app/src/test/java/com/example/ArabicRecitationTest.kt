package com.example

import com.example.data.local.UserProgressData
import com.example.data.model.Ayah
import com.example.data.model.AyahWord
import com.example.data.model.ErrorCategory
import com.example.data.model.GamificationCatalog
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
        assertEquals(114, SurahCatalog.bundledNumbers.size)
    }

    @Test
    fun errorAnalyzer_detectsLetterSubstitutionAndMaddAndSkipped() {
        val skipped = ArabicNormalizer.analyzeWordDifference("ٱلْعَٰلَمِينَ", "")
        assertEquals(ErrorCategory.SKIPPED, skipped.category)

        val letterErr = ArabicNormalizer.analyzeWordDifference("ٱلصِّرَٰطَ", "السراط")
        assertEquals(ErrorCategory.LETTER_SUBSTITUTION, letterErr.category)

        val maddErr = ArabicNormalizer.analyzeWordDifference("مَٰلِكِ", "ملك")
        assertEquals(ErrorCategory.HARAKAH_OR_MADD, maddErr.category)

        val tashkeel = ArabicNormalizer.extractDiacritics("ٱلرَّحْمَٰنِ")
        assertTrue(tashkeel.hasShaddah)
        assertTrue(tashkeel.hasMadd)
    }

    @Test
    fun matcher_picksBestAlternativeHypothesis() {
        val ayah = buildAyah(1, listOf("قُلْ", "هُوَ", "اللَّهُ", "أَحَدٌ"))
        val best = RecitationMatcher.pickBestTranscript(
            ayahs = listOf(ayah),
            anchorCursor = WordCursor(0, 0),
            candidates = listOf("كل هو الله واحد", "قل هو الله أحد")
        )
        assertEquals("قل هو الله أحد", best)
    }

    @Test
    fun matcher_handlesJoinedAndSplitArabicWords() {
        val ayah = buildAyah(1, listOf("يَا", "أَيُّهَا", "النَّاسُ"))
        val result = RecitationMatcher.alignFromAnchor(
            ayahs = listOf(ayah),
            anchorCursor = WordCursor(0, 0),
            spokenTokens = listOf("ياايها", "الناس"),
            recordMistakes = true
        )
        assertTrue(result.ayahs[0].isCompleted)
        assertTrue(result.detectedMistakes.isEmpty())
        assertEquals(3, result.matchedWordCount)
    }

    @Test
    fun matcher_ignoresNoiseWithoutInventingPhantomMistakes() {
        val ayah = buildAyah(1, listOf("هَلْ", "أَتَاكَ", "حَدِيثُ", "الْغَاشِيَةِ"))
        val result = RecitationMatcher.alignFromAnchor(
            ayahs = listOf(ayah),
            anchorCursor = WordCursor(0, 0),
            spokenTokens = listOf("همم", "تشويش", "هل", "أتاك"),
            recordMistakes = true
        )
        assertEquals(WordState.MATCHED, result.ayahs[0].words[0].state)
        assertEquals(WordState.MATCHED, result.ayahs[0].words[1].state)
        assertEquals(WordState.CURRENT, result.ayahs[0].words[2].state)
        assertTrue(result.detectedMistakes.isEmpty())
        assertEquals(0, result.missedWordCount)
    }

    @Test
    fun matcher_realignsRevisedPartialFromAnchorWithoutDoubleAdvancing() {
        val ayah = buildAyah(1, listOf("هَلْ", "أَتَاكَ", "حَدِيثُ", "الْغَاشِيَةِ"))
        val base = listOf(ayah)
        val anchor = WordCursor(0, 0)

        // First partial mishears second word slightly
        val partial1 = RecitationMatcher.alignFromAnchor(
            ayahs = base,
            anchorCursor = anchor,
            spokenTokens = listOf("هل", "اتى"),
            recordMistakes = false
        )
        assertEquals(WordState.MATCHED, partial1.ayahs[0].words[0].state)

        // Revised final corrects and completes the verse from the SAME anchor
        val finalResult = RecitationMatcher.alignFromAnchor(
            ayahs = base,
            anchorCursor = anchor,
            spokenTokens = listOf("هل", "أتاك", "حديث", "الغاشية"),
            recordMistakes = true
        )
        assertTrue(finalResult.ayahs[0].isCompleted)
        assertEquals(4, finalResult.matchedWordCount)
        assertTrue(finalResult.detectedMistakes.isEmpty())
    }

    @Test
    fun matcher_autoResolvesMissedWordWhenRecitedAgain() {
        val ayah = buildAyah(1, listOf("الْحَمْدُ", "لِلَّهِ", "رَبِّ", "الْعَالَمِينَ"))
        val step1 = RecitationMatcher.alignFromAnchor(
            ayahs = listOf(ayah),
            anchorCursor = WordCursor(0, 0),
            spokenTokens = listOf("الحمد", "رب"),
            recordMistakes = true
        )
        assertEquals(WordState.MISSED, step1.ayahs[0].words[1].state)

        val step2 = RecitationMatcher.alignFromAnchor(
            ayahs = step1.ayahs,
            anchorCursor = step1.cursor,
            spokenTokens = listOf("لله"),
            recordMistakes = true
        )
        assertEquals(WordState.MATCHED, step2.ayahs[0].words[1].state)
        assertEquals(listOf(ayah.surahNumber to "لِلَّهِ"), step2.resolvedWords)
    }

    @Test
    fun matcher_startsDirectlyAtRequestedSurahOnSharedPage() {
        val alAlaEnd = buildAyah(19, listOf("صُحُفِ", "إِبْرَاهِيمَ", "وَمُوسَىٰ"), surahNumber = 87)
        val ghashiyahStart = buildAyah(1, listOf("هَلْ", "أَتَاكَ", "حَدِيثُ", "الْغَاشِيَةِ"), surahNumber = 88)
        val pageAyahs = listOf(alAlaEnd, ghashiyahStart)

        val result = RecitationMatcher.alignFromAnchor(
            ayahs = pageAyahs,
            anchorCursor = WordCursor(1, 0),
            spokenTokens = listOf("هل", "اتاك", "حديث", "الغاشية"),
            recordMistakes = true
        )
        assertEquals(WordState.CURRENT, result.ayahs[0].words[0].state.let { if (it == WordState.PENDING) WordState.CURRENT else it })
        assertTrue(result.ayahs[1].isCompleted)
        assertTrue(result.detectedMistakes.isEmpty())
    }

    @Test
    fun normalizer_catchesConfusableConsonantsAndVowelMaddErrors() {
        // Distinct consonants must NOT silently match
        assertFalse(ArabicNormalizer.wordsMatch("السراط", ArabicNormalizer.normalizeCandidates("ٱلصِّرَٰطَ"), strictnessLevel = 0))
        assertFalse(ArabicNormalizer.wordsMatch("علق", ArabicNormalizer.normalizeCandidates("خَلَقَ"), strictnessLevel = 0))
        assertFalse(ArabicNormalizer.wordsMatch("الضالين", ArabicNormalizer.normalizeCandidates("الظَّالِمِينَ"), strictnessLevel = 0))
        assertFalse(ArabicNormalizer.wordsMatch("ذل", ArabicNormalizer.normalizeCandidates("زَلَّ"), strictnessLevel = 0))
        assertFalse(ArabicNormalizer.wordsMatch("ثواب", ArabicNormalizer.normalizeCandidates("سواب"), strictnessLevel = 0))
        // Short-word vowel/madd errors must NOT silently match (previously slipped through skeleton stripping)
        assertFalse(ArabicNormalizer.wordsMatch("قال", ArabicNormalizer.normalizeCandidates("قُلْ"), strictnessLevel = 0))
        assertFalse(ArabicNormalizer.wordsMatch("نار", ArabicNormalizer.normalizeCandidates("نُورٍ"), strictnessLevel = 0))
    }

    @Test
    fun matcher_flagsTrailingSubstitutedWordInsteadOfIgnoringIt() {
        val ayah = buildAyah(1, listOf("قُلْ", "هُوَ", "اللَّهُ", "أَحَدٌ"), surahNumber = 112)
        val result = RecitationMatcher.alignFromAnchor(
            ayahs = listOf(ayah),
            anchorCursor = WordCursor(0, 0),
            spokenTokens = listOf("قل", "هو", "الله", "واحد"),
            recordMistakes = true,
            strictnessLevel = 0
        )
        assertFalse(result.ayahs[0].isCompleted)
        assertEquals(WordState.MISSED, result.ayahs[0].words[3].state)
        assertEquals(1, result.detectedMistakes.size)
        assertEquals("واحد", result.detectedMistakes[0].spokenWord)
        assertEquals("أَحَدٌ", result.detectedMistakes[0].expectedWord)
    }

    @Test
    fun matcher_pairsMidVerseSubstitutionWithActualSpokenWord() {
        val ayah = buildAyah(1, listOf("الْحَمْدُ", "لِلَّهِ", "رَبِّ", "الْعَالَمِينَ"), surahNumber = 1)
        val result = RecitationMatcher.alignFromAnchor(
            ayahs = listOf(ayah),
            anchorCursor = WordCursor(0, 0),
            spokenTokens = listOf("الحمد", "الله", "رب", "العالمين"),
            recordMistakes = true,
            strictnessLevel = 0
        )
        assertEquals(WordState.MISSED, result.ayahs[0].words[1].state)
        assertEquals(1, result.detectedMistakes.size)
        assertEquals("الله", result.detectedMistakes[0].spokenWord)
        assertEquals("لِلَّهِ", result.detectedMistakes[0].expectedWord)
    }

    @Test
    fun matcher_respectsTopAcousticHypothesisInStrictMode() {
        val ayah = buildAyah(1, listOf("قُلْ", "هُوَ", "اللَّهُ", "أَحَدٌ"), surahNumber = 112)
        val best = RecitationMatcher.pickBestTranscript(
            ayahs = listOf(ayah),
            anchorCursor = WordCursor(0, 0),
            candidates = listOf(
                "قل هو الله واحد",
                "قل هو الله صمد",
                "قل هو الله أحد"
            ),
            strictnessLevel = 2
        )
        assertEquals("قل هو الله واحد", best)
    }

    @Test
    fun gamification_unlocksBadgesAndLevelsFromRealStats() {
        val progress = UserProgressData(
            dailyAyahsRead = 5,
            totalAyahsRead = 100,
            bestStreak = 3,
            xp = 520,
            perfectQuizzes = 1,
            mistakesFixed = 10,
            completedSurahs = setOf(1, 112, 113, 114, 108)
        )
        val level = GamificationCatalog.resolveLevel(progress.xp)
        assertEquals(4, level.level)
        assertTrue(GamificationCatalog.buildBadges(progress).all { it.isUnlocked })
    }

    private fun buildAyah(number: Int, words: List<String>, surahNumber: Int = 1): Ayah {
        val ayahWords = words.mapIndexed { idx, w ->
            AyahWord(
                index = idx,
                text = w,
                normalizedForms = ArabicNormalizer.normalizeCandidates(w),
                state = if (idx == 0) WordState.CURRENT else WordState.PENDING
            )
        }
        return Ayah(number = number, text = words.joinToString(" "), words = ayahWords, surahNumber = surahNumber)
    }
}
