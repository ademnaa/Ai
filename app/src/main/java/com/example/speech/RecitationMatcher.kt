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

/** A word the engine could not verify either way: shown amber, never recorded as a mistake. */
data class UncertainWord(
    val ayahIndex: Int,
    val wordIndex: Int,
    val spokenWord: String
)

data class MatchUpdateResult(
    val ayahs: List<Ayah>,
    val cursor: WordCursor,
    val completedAyahIndices: List<Int>,
    val matchedWordCount: Int,
    val missedWordCount: Int,
    val detectedMistakes: List<DetectedMistake> = emptyList(),
    val resolvedWords: List<Pair<Int, String>> = emptyList(), // (surahNumber, expectedWord)
    val alignmentConfidence: Float = 0f,
    val uncertainWords: List<UncertainWord> = emptyList()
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
    private const val FINAL_LOOKAHEAD_WINDOW = 4
    private val FILLER_TOKENS = setOf("اه", "هم", "همم", "ام", "امم", "مم", "او", "يعني")

    fun pickBestTranscript(
        ayahs: List<Ayah>,
        anchorCursor: WordCursor,
        candidates: List<String>,
        strictnessLevel: Int = 0
    ): String {
        if (candidates.isEmpty()) return ""
        if (candidates.size == 1 || ayahs.isEmpty()) return candidates.first()

        // Respect Android's acoustic confidence order so low-confidence guesses
        // cannot silently hide a reciter's genuine pronunciation or memory error.
        val maxInspect = when (strictnessLevel) {
            2 -> 2
            0 -> 4
            else -> 5
        }
        val pool = candidates.take(maxInspect)

        var bestText = pool.first()
        var bestScore = Int.MIN_VALUE

        for ((rankIdx, candidate) in pool.withIndex()) {
            val tokens = ArabicNormalizer.tokenizeTranscript(candidate)
            if (tokens.isEmpty()) continue
            val res = alignFromAnchor(
                ayahs = ayahs,
                anchorCursor = anchorCursor,
                spokenTokens = tokens,
                recordMistakes = false,
                strictnessLevel = strictnessLevel
            )
            val rankBonus = (pool.size - rankIdx) * 4
            val score = (res.matchedWordCount * 10) - (res.missedWordCount * 6) + rankBonus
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
        isFinalUtterance: Boolean,
        strictnessLevel: Int = 0
    ): MatchUpdateResult = alignFromAnchor(
        ayahs = ayahs,
        anchorCursor = startCursor,
        spokenTokens = spokenTokens,
        recordMistakes = isFinalUtterance,
        strictnessLevel = strictnessLevel
    )

    /**
     * True when the transcript follows the expected verse, so it must never be taken for a voice
     * command (e.g. «اقرأ باسم ربك» or «سورة أنزلناها»).
     */
    fun looksLikeRecitation(ayahs: List<Ayah>, cursor: WordCursor, alternatives: List<String>): Boolean =
        alternatives.take(5).any { text ->
            val tokens = ArabicNormalizer.tokenizeTranscript(text)
            if (tokens.isEmpty() || ayahs.isEmpty()) return@any false
            val res = alignFromAnchor(ayahs, cursor, tokens, recordMistakes = false)
            (res.matchedWordCount >= 2 && res.matchedWordCount * 2 >= tokens.size) ||
                (tokens.size == 1 && ayahs.getOrNull(cursor.ayahIndex)?.words?.getOrNull(cursor.wordIndex)
                    ?.let { ArabicNormalizer.wordsMatch(tokens[0], it.normalizedForms) } == true)
        }

    fun alignFromAnchor(
        ayahs: List<Ayah>,
        anchorCursor: WordCursor,
        spokenTokens: List<String>,
        recordMistakes: Boolean,
        strictnessLevel: Int = 0,
        lookaheadOverride: Int? = null,
        /** (expected, heard) normalized pairs the user explicitly confirmed as correct reading. */
        acceptedPairs: Set<Pair<String, String>> = emptySet()
    ): MatchUpdateResult {
        if (ayahs.isEmpty() || spokenTokens.isEmpty()) {
            return MatchUpdateResult(ayahs, anchorCursor, emptyList(), 0, 0, alignmentConfidence = 0f)
        }

        val mutableAyahs = ayahs.map { ayah ->
            ayah.copy(words = ayah.words.toMutableList())
        }.toMutableList()

        val completedAyahs = mutableListOf<Int>()
        val mistakes = mutableListOf<DetectedMistake>()
        val resolvedWords = mutableListOf<Pair<Int, String>>()
        val pendingUnmatched = mutableListOf<String>()
        val uncertain = mutableListOf<UncertainWord>()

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

            // 1. Direct match on expected word (or a confusion the user confirmed, flexible mode only)
            val userConfirmed = strictnessLevel != 2 &&
                (ArabicNormalizer.normalize(targetWord.text) to token) in acceptedPairs
            if (userConfirmed || ArabicNormalizer.wordsMatch(token, targetWord.normalizedForms, strictnessLevel)) {
                pendingUnmatched.clear()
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
                if (joinedTarget.isNotEmpty() &&
                    ArabicNormalizer.wordsMatch(token, listOf(joinedTarget), strictnessLevel)
                ) {
                    pendingUnmatched.clear()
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
                if (nextToken.isNotEmpty() &&
                    ArabicNormalizer.wordsMatch(mergedSpoken, targetWord.normalizedForms, strictnessLevel)
                ) {
                    pendingUnmatched.clear()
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
                    mutableAyahs[prevMissed.ayahIndex].words[prevMissed.wordIndex].normalizedForms,
                    strictnessLevel
                )
            ) {
                pendingUnmatched.clear()
                markMatched(mutableAyahs, prevMissed.ayahIndex, prevMissed.wordIndex, resolvedWords)
                val recoveredAyah = mutableAyahs[prevMissed.ayahIndex]
                if (!recoveredAyah.isCompleted && recoveredAyah.words.all { it.state == WordState.MATCHED }) {
                    mutableAyahs[prevMissed.ayahIndex] = recoveredAyah.copy(isCompleted = true)
                    completedAyahs.add(prevMissed.ayahIndex)
                }
                matchedCount++
                tIdx++
                continue
            }

            // 5. Lookahead recovery — interim results NEVER paint words red (MISSED); only final sliding-window commits judge errors!
            val window = lookaheadOverride?.coerceIn(3, 5)
                ?: if (recordMistakes) FINAL_LOOKAHEAD_WINDOW else LOOKAHEAD_WINDOW
            val found = findLookaheadMatch(mutableAyahs, ayahIdx, wordIdx, token, window, strictnessLevel)
            // A jump over 2+ words needs evidence: a long word, or the following word heard too.
            val lookaheadMatch = found?.takeIf { jump ->
                countWordsBetween(mutableAyahs, WordCursor(ayahIdx, wordIdx), jump) <= 1 ||
                    token.length >= 5 ||
                    peekNextWord(mutableAyahs, jump.ayahIndex, jump.wordIndex)?.let { after ->
                        spokenTokens.getOrNull(tIdx + 1)?.let { nextSpoken ->
                            ArabicNormalizer.wordsMatch(
                                ArabicNormalizer.normalize(nextSpoken),
                                mutableAyahs[after.ayahIndex].words[after.wordIndex].normalizedForms,
                                strictnessLevel
                            )
                        }
                    } == true
            }
            if (lookaheadMatch != null) {
                if (recordMistakes) {
                    var scanAyah = ayahIdx
                    var scanWord = wordIdx
                    var unmatchedIdx = 0
                    while (scanAyah < lookaheadMatch.ayahIndex ||
                        (scanAyah == lookaheadMatch.ayahIndex && scanWord < lookaheadMatch.wordIndex)
                    ) {
                        val skippedAyah = mutableAyahs[scanAyah]
                        val skippedWord = skippedAyah.words[scanWord]
                        val isOpen = skippedWord.state == WordState.PENDING || skippedWord.state == WordState.CURRENT
                        if (isOpen && matchedCount == 0 && pendingUnmatched.isEmpty()) {
                            // Utterance starts further on and nothing else was heard: most likely the
                            // recognizer restarting, not a skip. Unverified, not wrong.
                            setWordState(mutableAyahs, scanAyah, scanWord, WordState.HINTED)
                            uncertain.add(UncertainWord(scanAyah, scanWord, ""))
                        } else if (isOpen) {
                            setWordState(mutableAyahs, scanAyah, scanWord, WordState.MISSED)
                            missedCount++
                            val spokenSub = pendingUnmatched.getOrNull(unmatchedIdx).orEmpty()
                            unmatchedIdx++
                            val analysis = ArabicNormalizer.analyzeWordDifference(skippedWord.text, spokenSub)
                            mistakes.add(
                                DetectedMistake(
                                    surahNumber = skippedAyah.surahNumber,
                                    ayahNumber = skippedAyah.number,
                                    expectedWord = skippedWord.text,
                                    spokenWord = spokenSub.ifBlank { "—" },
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
                    pendingUnmatched.clear()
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
                } else {
                    // Provisional live interim tracking: keep cursor moving cleanly without red false positives
                    pendingUnmatched.clear()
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

            // 5b. Only the confusable letter differs: flexible mode cannot judge this from text alone
            if (strictnessLevel != 2 &&
                ArabicNormalizer.differsOnlyByConfusableLetters(token, targetWord.normalizedForms)
            ) {
                if (recordMistakes) {
                    pendingUnmatched.clear()
                    setWordState(mutableAyahs, ayahIdx, wordIdx, WordState.HINTED)
                    uncertain.add(UncertainWord(ayahIdx, wordIdx, token))
                }
                val next = advanceCursor(mutableAyahs, ayahIdx, wordIdx, completedAyahs)
                ayahIdx = next.ayahIndex
                wordIdx = next.wordIndex
                tIdx++
                continue
            }

            // 5c. The reciter going back a few words to restart is not a mistake
            if (isRepetition(mutableAyahs, ayahIdx, wordIdx, token, strictnessLevel)) {
                tIdx++
                continue
            }

            // 6. Buffer non-filler Arabic tokens so substitutions/wrong words are NOT silently discarded!
            if (token.length >= 2 && token !in FILLER_TOKENS) {
                pendingUnmatched.add(token)
            }
            tIdx++
        }

        // Flush trailing substituted words on confirmed final utterances
        // (e.g. "قل هو الله واحد" instead of "قل هو الله أحد", or "الضالين" instead of "الظالمين").
        // Pre-match noise before a valid word was already cleared above, so pure noise stays ignored.
        if (recordMistakes && pendingUnmatched.isNotEmpty() && (matchedCount > 0 || strictnessLevel == 2)) {
            for (wrongToken in pendingUnmatched) {
                while (ayahIdx < mutableAyahs.size && wordIdx >= mutableAyahs[ayahIdx].words.size) {
                    ayahIdx++
                    wordIdx = 0
                }
                if (ayahIdx >= mutableAyahs.size) break

                val targetAyah = mutableAyahs[ayahIdx]
                val targetWord = targetAyah.words[wordIdx]
                if (targetWord.state == WordState.PENDING || targetWord.state == WordState.CURRENT) {
                    setWordState(mutableAyahs, ayahIdx, wordIdx, WordState.MISSED)
                    missedCount++
                    val analysis = ArabicNormalizer.analyzeWordDifference(targetWord.text, wrongToken)
                    mistakes.add(
                        DetectedMistake(
                            surahNumber = targetAyah.surahNumber,
                            ayahNumber = targetAyah.number,
                            expectedWord = targetWord.text,
                            spokenWord = wrongToken,
                            category = analysis.category,
                            explanationArabic = analysis.explanationArabic
                        )
                    )
                    val next = advanceCursor(mutableAyahs, ayahIdx, wordIdx, completedAyahs)
                    ayahIdx = next.ayahIndex
                    wordIdx = next.wordIndex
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

        val totalEvaluated = (matchedCount + missedCount).coerceAtLeast(1)
        val confidence = if (matchedCount == 0 && missedCount == 0) 0f else (matchedCount.toFloat() / totalEvaluated.toFloat()).coerceIn(0f, 1f)

        val finalAyahs = mutableAyahs.map { it.copy(words = it.words.toList()) }
        return MatchUpdateResult(
            ayahs = finalAyahs,
            cursor = WordCursor(ayahIdx, wordIdx),
            completedAyahIndices = completedAyahs.distinct(),
            matchedWordCount = matchedCount,
            missedWordCount = missedCount,
            detectedMistakes = mistakes,
            resolvedWords = resolvedWords.distinct(),
            alignmentConfidence = confidence,
            uncertainWords = uncertain
        )
    }

    private fun isRepetition(
        ayahs: List<Ayah>,
        ayahIdx: Int,
        wordIdx: Int,
        token: String,
        strictnessLevel: Int
    ): Boolean = ayahs.take(ayahIdx + 1)
        .flatMapIndexed { i, a -> if (i < ayahIdx) a.words else a.words.take(wordIdx) }
        .takeLast(6)
        .any { it.state == WordState.MATCHED && ArabicNormalizer.wordsMatch(token, it.normalizedForms, strictnessLevel) }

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
        token: String,
        window: Int,
        strictnessLevel: Int
    ): WordCursor? {
        var scanAyah = startAyah
        var scanWord = startWord + 1
        var steps = 0

        while (steps < window && scanAyah < ayahs.size) {
            if (scanWord >= ayahs[scanAyah].words.size) {
                scanAyah++
                scanWord = 0
                continue
            }
            val candidate = ayahs[scanAyah].words[scanWord]
            if (ArabicNormalizer.wordsMatch(token, candidate.normalizedForms, strictnessLevel)) {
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
            if (ayahs[scanAyah].words[scanWord].state.let { it == WordState.MISSED || it == WordState.HINTED }) {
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
            val allMatched = currentAyah.words.all { it.state == WordState.MATCHED }
            if (allMatched && !currentAyah.isCompleted) {
                ayahs[ayahIdx] = currentAyah.copy(isCompleted = true)
                completedAyahs.add(ayahIdx)
            }
            WordCursor(ayahIdx + 1, 0)
        } else {
            WordCursor(ayahIdx, nextWord)
        }
    }
}
