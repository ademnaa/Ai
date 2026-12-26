package com.example.speech

import com.example.data.model.Ayah
import com.example.data.model.WordState

data class WordCursor(
    val ayahIndex: Int,
    val wordIndex: Int
)

data class MatchUpdateResult(
    val ayahs: List<Ayah>,
    val cursor: WordCursor,
    val completedAyahIndices: List<Int>,
    val matchedWordCount: Int,
    val missedWordCount: Int
)

/**
 * Stateless helper aligning spoken Arabic tokens against the current surah's word stream.
 * Supports:
 * - Real-time exact & fuzzy matching
 * - Lookahead recovery when a reciter skips 1-3 words (flags skipped words as MISSED)
 * - Automatic ayah completion & advancement
 * - Gentle flagging of mismatched words when an utterance finishes
 */
object RecitationMatcher {

    private const val LOOKAHEAD_WINDOW = 3

    fun matchTokens(
        ayahs: List<Ayah>,
        startCursor: WordCursor,
        spokenTokens: List<String>,
        isFinalUtterance: Boolean
    ): MatchUpdateResult {
        if (ayahs.isEmpty() || spokenTokens.isEmpty()) {
            return MatchUpdateResult(ayahs, startCursor, emptyList(), 0, 0)
        }

        val mutableAyahs = ayahs.map { ayah ->
            ayah.copy(words = ayah.words.toMutableList())
        }.toMutableList()

        val completedAyahs = mutableListOf<Int>()
        var ayahIdx = startCursor.ayahIndex.coerceIn(0, mutableAyahs.lastIndex)
        var wordIdx = startCursor.wordIndex.coerceAtLeast(0)
        var matchedCount = 0
        var missedCount = 0

        for (rawToken in spokenTokens) {
            val token = ArabicNormalizer.normalize(rawToken)
            if (token.isEmpty()) continue

            // Skip past already completed ayahs
            while (ayahIdx < mutableAyahs.size && wordIdx >= mutableAyahs[ayahIdx].words.size) {
                ayahIdx++
                wordIdx = 0
            }
            if (ayahIdx >= mutableAyahs.size) break

            val targetWord = mutableAyahs[ayahIdx].words[wordIdx]

            // 1. Direct match on expected word
            if (ArabicNormalizer.wordsMatch(token, targetWord.normalizedForms)) {
                setWordState(mutableAyahs, ayahIdx, wordIdx, WordState.MATCHED)
                matchedCount++
                val next = advanceCursor(mutableAyahs, ayahIdx, wordIdx, completedAyahs)
                ayahIdx = next.ayahIndex
                wordIdx = next.wordIndex
                continue
            }

            // 2. Check if user re-recited the immediately missed word right before cursor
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

            // 3. Lookahead window (1..LOOKAHEAD_WINDOW) across ayah boundary
            val lookaheadMatch = findLookaheadMatch(mutableAyahs, ayahIdx, wordIdx, token)
            if (lookaheadMatch != null) {
                // Mark skipped words between current cursor and match as MISSED
                var scanAyah = ayahIdx
                var scanWord = wordIdx
                while (scanAyah < lookaheadMatch.ayahIndex ||
                    (scanAyah == lookaheadMatch.ayahIndex && scanWord < lookaheadMatch.wordIndex)
                ) {
                    val wState = mutableAyahs[scanAyah].words[scanWord].state
                    if (wState == WordState.PENDING || wState == WordState.CURRENT) {
                        setWordState(mutableAyahs, scanAyah, scanWord, WordState.MISSED)
                        missedCount++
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

            // 4. On final utterance result, gently flag expected word as MISSED if unrecognized
            if (isFinalUtterance) {
                val current = mutableAyahs[ayahIdx].words[wordIdx]
                if (current.state == WordState.PENDING || current.state == WordState.CURRENT) {
                    setWordState(mutableAyahs, ayahIdx, wordIdx, WordState.MISSED)
                    missedCount++
                }
            }
        }

        // Update CURRENT focus marker cleanly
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
            missedWordCount = missedCount
        )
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
