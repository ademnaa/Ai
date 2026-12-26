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
    val detectedMistakes: List<DetectedMistake> = emptyList(),
    val resolvedWords: List<Pair<Int, String>> = emptyList() // (surahNumber, expectedWord)
)

/**
 * Tarteel-style utterance-anchored Quranic word aligner.
 *
 * Key upgrades to eliminate phantom errors:
 * - Aligns every revised partial transcript cleanly from the utterance's anchor cursor
 *   (no fragile token-count slicing when SpeechRecognizer revises earlier words!).
 * - Supports joined/split Arabic words (e.g. "ياايها" <-> "يا أيها", "بسمالله" <-> "بسم الله").
 * - ONLY flags a word as MISSED when the reciter clearly skips ahead inside the verse
 *   and matches a subsequent word — never invents fake errors from background noise!
 * - Auto-resolves previously missed words when re-recited accurately.
 */
object RecitationMatcher {

    private const val LOOKAHEAD_WINDOW = 3

    fun pickBestTranscript(
        ayahs: List<Ayah>,
        anchorCursor: WordCursor,
        candidates: List<String>
    ): String {
        if (candidates.isEmpty()) return ""
        if (candidates.size == 1 || ayahs.isEmpty()) return candidates.first()

        var bestText = candidates.first()
        var bestScore = Int.MIN_VALUE

        for (candidate in candidates) {
            val tokens = ArabicNormalizer.tokenizeTranscript(candidate)
            if (tokens.isEmpty()) continue
            val res = alignFromAnchor(ayahs, anchorCursor, tokens, recordMistakes = false)
            val score = (res.matchedWordCount * 12) - (res.missedWordCount * 4)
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
    ): MatchUpdateResult = alignFromAnchor(
        ayahs = ayahs,
        anchorCursor = startCursor,
        spokenTokens = spokenTokens,
        recordMistakes = isFinalUtterance
    )

    fun alignFromAnchor(
        ayahs: List<Ayah>,
        anchorCursor: WordCursor,
        spokenTokens: List<String>,
        recordMistakes: Boolean
    ): MatchUpdateResult {
        if (ayahs.isEmpty() || spokenTokens.isEmpty()) {
            return MatchUpdateResult(ayahs, anchorCursor, emptyList(), 0, 0)
        }

        val mutableAyahs = ayahs.map { ayah ->
            ayah.copy(words = ayah.words.toMutableList())
        }.toMutableList()

        val completedAyahs = mutableListOf<Int>()
        val mistakes = mutableListOf<DetectedMistake>()
        val resolvedWords = mutableListOf<Pair<Int, String>>()

        var ayahIdx = anchorCursor.ayahIndex.coerceIn(0, mutableAyahs.lastIndex)
        var wordIdx = anchorCursor.wordIndex.coerceAtLeast(0)
        var matchedCount = 0
        var missedCount = 0
        var tIdx = 0

        while (tIdx < spokenTokens.size) {
            val token = ArabicNormalizer.normalize(spokenTokens[tIdx])
            if (token.isEmpty()) {
                tIdx++
                continue
            }

            while (ayahIdx < mutableAyahs.size && wordIdx >= mutableAyahs[ayahIdx].words.size) {
                ayahIdx++
                wordIdx = 0
            }
            if (ayahIdx >= mutableAyahs.size) break

            val targetAyah = mutableAyahs[ayahIdx]
            val targetWord = targetAyah.words[wordIdx]

            // 1. Direct match on expected word
            if (ArabicNormalizer.wordsMatch(token, targetWord.normalizedForms)) {
                markMatched(mutableAyahs, ayahIdx, wordIdx, resolvedWords)
                matchedCount++
                val next = advanceCursor(mutableAyahs, ayahIdx, wordIdx, completedAyahs)
                ayahIdx = next.ayahIndex
                wordIdx = next.wordIndex
                tIdx++
                continue
            }

            // 2. Spoken token is 2 consecutive Quranic words joined together (e.g. "ياايها" -> "يا" + "ايها")
            val nextTarget = peekNextWord(mutableAyahs, ayahIdx, wordIdx)
            if (nextTarget != null) {
                val nWord = mutableAyahs[nextTarget.ayahIndex].words[nextTarget.wordIndex]
                val joinedTarget = targetWord.normalizedForms.firstOrNull().orEmpty() +
                    nWord.normalizedForms.firstOrNull().orEmpty()
                if (joinedTarget.isNotEmpty() && ArabicNormalizer.wordsMatch(token, listOf(joinedTarget))) {
                    markMatched(mutableAyahs, ayahIdx, wordIdx, resolvedWords)
                    markMatched(mutableAyahs, nextTarget.ayahIndex, nextTarget.wordIndex, resolvedWords)
                    matchedCount += 2
                    val afterFirst = advanceCursor(mutableAyahs, ayahIdx, wordIdx, completedAyahs)
                    val afterSecond = advanceCursor(mutableAyahs, nextTarget.ayahIndex, nextTarget.wordIndex, completedAyahs)
                    ayahIdx = maxOf(afterFirst.ayahIndex, afterSecond.ayahIndex)
                    wordIdx = if (afterSecond.ayahIndex >= afterFirst.ayahIndex) afterSecond.wordIndex else afterFirst.wordIndex
                    tIdx++
                    continue
                }
            }

            // 3. Two consecutive spoken tokens form 1 Quranic word (e.g. "يا" + "ايها" -> "يايها")
            if (tIdx + 1 < spokenTokens.size) {
                val nextToken = ArabicNormalizer.normalize(spokenTokens[tIdx + 1])
                val mergedSpoken = token + nextToken
                if (nextToken.isNotEmpty() && ArabicNormalizer.wordsMatch(mergedSpoken, targetWord.normalizedForms)) {
                    markMatched(mutableAyahs, ayahIdx, wordIdx, resolvedWords)
                    matchedCount++
                    val next = advanceCursor(mutableAyahs, ayahIdx, wordIdx, completedAyahs)
                    ayahIdx = next.ayahIndex
                    wordIdx = next.wordIndex
                    tIdx += 2
                    continue
                }
            }

            // 4. Recover a recently skipped/missed word right before cursor
            val prevMissed = findRecentMissedWord(mutableAyahs, ayahIdx, wordIdx)
            if (prevMissed != null &&
                ArabicNormalizer.wordsMatch(
                    token,
                    mutableAyahs[prevMissed.ayahIndex].words[prevMissed.wordIndex].normalizedForms
                )
            ) {
                markMatched(mutableAyahs, prevMissed.ayahIndex, prevMissed.wordIndex, resolvedWords)
                matchedCount++
                tIdx++
                continue
            }

            // 5. Lookahead recovery — ONLY flag skipped words if the reciter genuinely moved ahead
            val lookaheadMatch = findLookaheadMatch(mutableAyahs, ayahIdx, wordIdx, token)
            if (lookaheadMatch != null) {
                // Only commit a multi-word skip if it's confirmed on final result OR a clean 1-word skip
                val skipSteps = countWordsBetween(mutableAyahs, WordCursor(ayahIdx, wordIdx), lookaheadMatch)
                if (recordMistakes || skipSteps == 1) {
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
                            if (recordMistakes) {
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
                        }
                        scanWord++
                        if (scanWord >= mutableAyahs[scanAyah].words.size) {
                            scanAyah++
                            scanWord = 0
                        }
                    }
                    markMatched(mutableAyahs, lookaheadMatch.ayahIndex, lookaheadMatch.wordIndex, resolvedWords)
                    matchedCount++
                    val next = advanceCursor(
                        mutableAyahs,
                        lookaheadMatch.ayahIndex,
                        lookaheadMatch.wordIndex,
                        completedAyahs
                    )
                    ayahIdx = next.ayahIndex
                    wordIdx = next.wordIndex
                }
                tIdx++
                continue
            }

            // 6. Silently ignore unrecognized noise, coughs, breaths, or ASR glitches
            // (NO phantom mistakes invented out of nowhere!)
            tIdx++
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
            detectedMistakes = mistakes,
            resolvedWords = resolvedWords.distinct()
        )
    }

    private fun markMatched(
        ayahs: MutableList<Ayah>,
        ayahIdx: Int,
        wordIdx: Int,
        resolvedWords: MutableList<Pair<Int, String>>
    ) {
        val prevState = ayahs[ayahIdx].words[wordIdx].state
        if (prevState == WordState.MISSED) {
            resolvedWords.add(ayahs[ayahIdx].surahNumber to ayahs[ayahIdx].words[wordIdx].text)
        }
        setWordState(ayahs, ayahIdx, wordIdx, WordState.MATCHED)
    }

    private fun peekNextWord(ayahs: List<Ayah>, ayahIdx: Int, wordIdx: Int): WordCursor? {
        var nextAyah = ayahIdx
        var nextWord = wordIdx + 1
        while (nextAyah < ayahs.size) {
            if (nextWord < ayahs[nextAyah].words.size) {
                return WordCursor(nextAyah, nextWord)
            }
            nextAyah++
            nextWord = 0
        }
        return null
    }

    private fun countWordsBetween(ayahs: List<Ayah>, start: WordCursor, end: WordCursor): Int {
        var count = 0
        var a = start.ayahIndex
        var w = start.wordIndex
        while (a < end.ayahIndex || (a == end.ayahIndex && w < end.wordIndex)) {
            count++
            w++
            if (a < ayahs.size && w >= ayahs[a].words.size) {
                a++
                w = 0
            }
            if (count > 20) break
        }
        return count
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
