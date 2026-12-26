package com.example.speech

import com.example.data.model.Ayah
import com.example.data.model.ErrorCategory
import com.example.data.model.WordState

data class WordCursor(
    val ayahIndex: Int,
    val wordIndex: Int
)

data class DetectedMistake(
    val surahNumber: Int,
    val ayahNumber: Int,
    val expectedWord: String,
    val spokenWord: String,
    val category: ErrorCategory,
    val explanationArabic: String
)

data class MatchUpdateResult(
    val ayahs: List<Ayah>,
    val cursor: WordCursor,
    val completedAyahIndices: List<Int>,
    val matchedWordCount: Int,
    val missedWordCount: Int,
    val detectedMistakes: List<DetectedMistake> = emptyList()
)

/**
 * Stateless aligner matching spoken Arabic tokens against Quranic word streams,
 * scoring multiple SpeechRecognizer hypotheses, and producing detailed error reports
 * (SKIPPED, LETTER_SUBSTITUTION, HARAKAH_OR_MADD, EXTRA_WORD, NEAR_MISS).
 */
object RecitationMatcher {

    private const val LOOKAHEAD_WINDOW = 3

    fun pickBestTranscript(
        ayahs: List<Ayah>,
        startCursor: WordCursor,
        candidates: List<String>,
        consumedOffset: Int
    ): String {
        if (candidates.isEmpty()) return ""
        if (candidates.size == 1 || ayahs.isEmpty()) return candidates.first()

        var bestText = candidates.first()
        var bestScore = Int.MIN_VALUE

        for (candidate in candidates) {
            val tokens = ArabicNormalizer.tokenizeTranscript(candidate)
            val newTokens = if (tokens.size > consumedOffset) {
                tokens.subList(consumedOffset, tokens.size)
            } else {
                tokens
            }
            val result = matchTokens(ayahs, startCursor, newTokens, isFinalUtterance = false)
            val score = (result.matchedWordCount * 10) - (result.missedWordCount * 3)
            if (score > bestScore) {
                bestScore = score
                bestText = candidate
            }
        }
        return bestText
    }

    fun matchTokens(
        ayahs: List<Ayah>,
        startCursor: WordCursor,
        spokenTokens: List<String>,
        isFinalUtterance: Boolean
    ): MatchUpdateResult {
        if (ayahs.isEmpty() || spokenTokens.isEmpty()) {
            return MatchUpdateResult(ayahs, startCursor, emptyList(), 0, 0, emptyList())
        }

        val mutableAyahs = ayahs.map { ayah ->
            ayah.copy(words = ayah.words.toMutableList())
        }.toMutableList()

        val completedAyahs = mutableListOf<Int>()
        val mistakes = mutableListOf<DetectedMistake>()
        var ayahIdx = startCursor.ayahIndex.coerceIn(0, mutableAyahs.lastIndex)
        var wordIdx = startCursor.wordIndex.coerceAtLeast(0)
        var matchedCount = 0
        var missedCount = 0

        for (rawToken in spokenTokens) {
            val token = ArabicNormalizer.normalize(rawToken)
            if (token.isEmpty()) continue

            while (ayahIdx < mutableAyahs.size && wordIdx >= mutableAyahs[ayahIdx].words.size) {
                ayahIdx++
                wordIdx = 0
            }
            if (ayahIdx >= mutableAyahs.size) break

            val targetAyah = mutableAyahs[ayahIdx]
            val targetWord = targetAyah.words[wordIdx]

            // 1. Direct match on expected word
            if (ArabicNormalizer.wordsMatch(token, targetWord.normalizedForms)) {
                setWordState(mutableAyahs, ayahIdx, wordIdx, WordState.MATCHED)
                matchedCount++
                val next = advanceCursor(mutableAyahs, ayahIdx, wordIdx, completedAyahs)
                ayahIdx = next.ayahIndex
                wordIdx = next.wordIndex
                continue
            }

            // 2. Recover immediately missed word if re-recited
            val prevMissed = findRecentMissedWord(mutableAyahs, ayahIdx, wordIdx)
            if (prevMissed != null &&
                ArabicNormalizer.wordsMatch(
                    token,
                    mutableAyahs[prevMissed.ayahIndex].words[prevMissed.wordIndex].normalizedForms
                )
            ) {
                setWordState(mutableAyahs, prevMissed.ayahIndex, prevMissed.wordIndex, WordState.MATCHED)
                matchedCount++
                continue
            }

            // 3. Lookahead window across ayah boundary
            val lookaheadMatch = findLookaheadMatch(mutableAyahs, ayahIdx, wordIdx, token)
            if (lookaheadMatch != null) {
                var scanAyah = ayahIdx
                var scanWord = wordIdx
                while (scanAyah < lookaheadMatch.ayahIndex ||
                    (scanAyah == lookaheadMatch.ayahIndex && scanWord < lookaheadMatch.wordIndex)
                ) {
                    val skippedAyah = mutableAyahs[scanAyah]
                    val skippedWord = skippedAyah.words[scanWord]
                    if (skippedWord.state == WordState.PENDING || skippedWord.state == WordState.CURRENT) {
                        setWordState(mutableAyahs, scanAyah, scanWord, WordState.MISSED)
                        missedCount++
                        val analysis = ArabicNormalizer.analyzeWordDifference(skippedWord.text, "")
                        mistakes.add(
                            DetectedMistake(
                                surahNumber = skippedAyah.surahNumber,
                                ayahNumber = skippedAyah.number,
                                expectedWord = skippedWord.text,
                                spokenWord = "—",
                                category = analysis.category,
                                explanationArabic = analysis.explanationArabic
                            )
                        )
                    }
                    scanWord++
                    if (scanWord >= mutableAyahs[scanAyah].words.size) {
                        scanAyah++
                        scanWord = 0
                    }
                }
                setWordState(mutableAyahs, lookaheadMatch.ayahIndex, lookaheadMatch.wordIndex, WordState.MATCHED)
                matchedCount++
                val next = advanceCursor(
                    mutableAyahs,
                    lookaheadMatch.ayahIndex,
                    lookaheadMatch.wordIndex,
                    completedAyahs
                )
                ayahIdx = next.ayahIndex
                wordIdx = next.wordIndex
                continue
            }

            // 4. Ignore accidental immediate repetition of the previous matched word
            if (isImmediateRepetition(mutableAyahs, ayahIdx, wordIdx, token)) {
                continue
            }

            // 5. On final utterance result, log exact classified error (letter / madd / tashkeel / extra)
            if (isFinalUtterance) {
                val current = mutableAyahs[ayahIdx].words[wordIdx]
                if (current.state == WordState.PENDING || current.state == WordState.CURRENT) {
                    setWordState(mutableAyahs, ayahIdx, wordIdx, WordState.MISSED)
                    missedCount++
                    val analysis = ArabicNormalizer.analyzeWordDifference(current.text, rawToken)
                    mistakes.add(
                        DetectedMistake(
                            surahNumber = targetAyah.surahNumber,
                            ayahNumber = targetAyah.number,
                            expectedWord = current.text,
                            spokenWord = rawToken,
                            category = analysis.category,
                            explanationArabic = analysis.explanationArabic
                        )
                    )
                } else {
                    mistakes.add(
                        DetectedMistake(
                            surahNumber = targetAyah.surahNumber,
                            ayahNumber = targetAyah.number,
                            expectedWord = current.text,
                            spokenWord = rawToken,
                            category = ErrorCategory.EXTRA_WORD,
                            explanationArabic = "كلمة زائدة التقطها الميكروفون: «$rawToken»"
                        )
                    )
                }
            }
        }

        clearCurrentMarkers(mutableAyahs)
        if (ayahIdx < mutableAyahs.size && wordIdx < mutableAyahs[ayahIdx].words.size) {
            val existing = mutableAyahs[ayahIdx].words[wordIdx].state
            if (existing == WordState.PENDING) {
                setWordState(mutableAyahs, ayahIdx, wordIdx, WordState.CURRENT)
            }
        }

        val finalAyahs = mutableAyahs.map { it.copy(words = it.words.toList()) }
        return MatchUpdateResult(
            ayahs = finalAyahs,
            cursor = WordCursor(ayahIdx, wordIdx),
            completedAyahIndices = completedAyahs.distinct(),
            matchedWordCount = matchedCount,
            missedWordCount = missedCount,
            detectedMistakes = mistakes
        )
    }

    private fun isImmediateRepetition(
        ayahs: List<Ayah>,
        ayahIdx: Int,
        wordIdx: Int,
        token: String
    ): Boolean {
        val prevWord = if (wordIdx > 0) {
            ayahs[ayahIdx].words[wordIdx - 1]
        } else if (ayahIdx > 0 && ayahs[ayahIdx - 1].words.isNotEmpty()) {
            ayahs[ayahIdx - 1].words.last()
        } else {
            return false
        }
        return ArabicNormalizer.wordsMatch(token, prevWord.normalizedForms)
    }

    private fun findLookaheadMatch(
        ayahs: List<Ayah>,
        startAyah: Int,
        startWord: Int,
        token: String
    ): WordCursor? {
        var scanAyah = startAyah
        var scanWord = startWord + 1
        var steps = 0

        while (steps < LOOKAHEAD_WINDOW && scanAyah < ayahs.size) {
            if (scanWord >= ayahs[scanAyah].words.size) {
                scanAyah++
                scanWord = 0
                continue
            }
            val candidate = ayahs[scanAyah].words[scanWord]
            if (ArabicNormalizer.wordsMatch(token, candidate.normalizedForms)) {
                return WordCursor(scanAyah, scanWord)
            }
            scanWord++
            steps++
        }
        return null
    }

    private fun findRecentMissedWord(
        ayahs: List<Ayah>,
        ayahIdx: Int,
        wordIdx: Int
    ): WordCursor? {
        var scanAyah = ayahIdx
        var scanWord = wordIdx - 1
        var checked = 0
        while (checked < 3 && scanAyah >= 0) {
            if (scanWord < 0) {
                scanAyah--
                if (scanAyah >= 0) {
                    scanWord = ayahs[scanAyah].words.lastIndex
                }
                continue
            }
            if (ayahs[scanAyah].words[scanWord].state == WordState.MISSED) {
                return WordCursor(scanAyah, scanWord)
            }
            scanWord--
            checked++
        }
        return null
    }

    private fun setWordState(
        ayahs: MutableList<Ayah>,
        ayahIdx: Int,
        wordIdx: Int,
        state: WordState
    ) {
        val list = ayahs[ayahIdx].words as MutableList
        list[wordIdx] = list[wordIdx].copy(state = state)
    }

    private fun clearCurrentMarkers(ayahs: MutableList<Ayah>) {
        for (aIdx in ayahs.indices) {
            val words = ayahs[aIdx].words as MutableList
            for (wIdx in words.indices) {
                if (words[wIdx].state == WordState.CURRENT) {
                    words[wIdx] = words[wIdx].copy(state = WordState.PENDING)
                }
            }
        }
    }

    private fun advanceCursor(
        ayahs: MutableList<Ayah>,
        ayahIdx: Int,
        wordIdx: Int,
        completedAyahs: MutableList<Int>
    ): WordCursor {
        val currentAyah = ayahs[ayahIdx]
        val nextWord = wordIdx + 1
        return if (nextWord >= currentAyah.words.size) {
            if (!currentAyah.isCompleted) {
                ayahs[ayahIdx] = currentAyah.copy(isCompleted = true)
                completedAyahs.add(ayahIdx)
            }
            WordCursor(ayahIdx + 1, 0)
        } else {
            WordCursor(ayahIdx, nextWord)
        }
    }
}
