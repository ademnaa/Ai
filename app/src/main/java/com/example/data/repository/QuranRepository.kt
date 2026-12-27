package com.example.data.repository

import android.content.Context
import com.example.data.model.Ayah
import com.example.data.model.AyahWord
import com.example.data.model.BundledQuranRoot
import com.example.data.model.BundledSurah
import com.example.data.model.BundledVerse
import com.example.data.model.QuizQuestion
import com.example.data.model.QuizScope
import com.example.data.model.QuizType
import com.example.data.model.SurahCatalog
import com.example.data.model.SurahContent
import com.example.data.model.SurahInfo
import com.example.data.model.WordState
import com.example.speech.ArabicNormalizer
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * 100% offline repository backed by the complete bundled Uthmani Quran asset
 * (114 surahs, 6,236 verses, 604 Madani Mushaf pages).
 */
class QuranRepository(
    private val context: Context,
    private val moshi: Moshi = Moshi.Builder().build()
) {
    private val bundledAdapter by lazy { moshi.adapter(BundledQuranRoot::class.java) }

    @Volatile
    private var cachedSurahs: Map<Int, BundledSurah>? = null

    @Volatile
    private var cachedPageIndex: Map<Int, List<Pair<Int, BundledVerse>>>? = null

    fun isSurahCachedOrBundled(surahNumber: Int): Boolean = surahNumber in 1..114

    suspend fun getSurah(surahNumber: Int): Result<SurahContent> = withContext(Dispatchers.IO) {
        runCatching {
            val info = SurahCatalog.findByNumber(surahNumber)
            val map = ensureLoaded()
            val bundled = map[info.number]
                ?: throw IllegalStateException("Surah $surahNumber not found in offline asset")
            buildSurahContent(info, bundled.verses)
        }
    }

    suspend fun getFirstPageOfSurah(surahNumber: Int): Int = withContext(Dispatchers.IO) {
        val map = ensureLoaded()
        map[surahNumber]?.verses?.firstOrNull()?.page ?: 1
    }

    suspend fun getLeadSurahForPage(pageNumber: Int): SurahInfo = withContext(Dispatchers.IO) {
        val safePage = pageNumber.coerceIn(1, 604)
        ensureLoaded()
        val leadSurahNum = cachedPageIndex?.get(safePage)?.firstOrNull()?.first ?: 1
        SurahCatalog.findByNumber(leadSurahNum)
    }

    suspend fun getMushafPage(pageNumber: Int): Result<List<Ayah>> = withContext(Dispatchers.IO) {
        runCatching {
            val safePage = pageNumber.coerceIn(1, 604)
            ensureLoaded()
            val entries = cachedPageIndex?.get(safePage).orEmpty()
            var isFirstWordAssigned = false
            entries.map { (surahNum, verse) ->
                val rawTokens = tokenizeVerseText(verse.text)
                val words = rawTokens.mapIndexed { wIdx, token ->
                    val state = if (!isFirstWordAssigned && wIdx == 0) {
                        isFirstWordAssigned = true
                        WordState.CURRENT
                    } else {
                        WordState.PENDING
                    }
                    AyahWord(
                        index = wIdx,
                        text = token,
                        normalizedForms = ArabicNormalizer.normalizeCandidates(token),
                        state = state
                    )
                }
                Ayah(
                    surahNumber = surahNum,
                    number = verse.number,
                    text = verse.text,
                    words = words,
                    page = verse.page,
                    juz = verse.juz
                )
            }
        }
    }

    suspend fun generateQuizQuestions(
        type: QuizType,
        scope: QuizScope,
        currentSurahNumber: Int,
        completedSurahs: Set<Int>,
        memorizedSurahs: Set<Int>,
        memorizedJuz: Set<Int>,
        memorizedAyahKeys: Set<String>,
        count: Int = 5
    ): List<QuizQuestion> = withContext(Dispatchers.IO) {
        val map = ensureLoaded()
        val fullSurahs = completedSurahs + memorizedSurahs

        fun isVerseMemorized(surahNum: Int, verse: BundledVerse): Boolean {
            return surahNum in fullSurahs ||
                verse.juz in memorizedJuz ||
                "$surahNum:${verse.number}" in memorizedAyahKeys
        }

        val candidates = mutableListOf<Pair<Int, BundledVerse>>()
        val memorizedVerseKeys = HashSet<String>()
        val generalPool = mutableListOf<Pair<Int, BundledVerse>>()

        val surahNumbers = when (scope) {
            QuizScope.CURRENT_SURAH_MEMORIZED -> listOf(currentSurahNumber)
            QuizScope.MEMORIZED_JUZS,
            QuizScope.ALL_MEMORIZED -> (1..114).toList()
        }

        (1..114).forEach { sNum ->
            val verses = map[sNum]?.verses.orEmpty()
            verses.forEach { v ->
                if (tokenizeVerseText(v.text).size >= 3) {
                    generalPool.add(sNum to v)
                }
            }
        }

        surahNumbers.forEach { sNum ->
            val verses = map[sNum]?.verses.orEmpty()
            verses.forEach { v ->
                val inScope = when (scope) {
                    QuizScope.ALL_MEMORIZED -> isVerseMemorized(sNum, v)
                    QuizScope.MEMORIZED_JUZS -> v.juz in memorizedJuz
                    QuizScope.CURRENT_SURAH_MEMORIZED -> sNum == currentSurahNumber && isVerseMemorized(sNum, v)
                }
                if (inScope) {
                    memorizedVerseKeys.add("$sNum:${v.number}")
                    if (tokenizeVerseText(v.text).size >= 3) {
                        candidates.add(sNum to v)
                    }
                }
            }
        }
        if (candidates.isEmpty()) return@withContext emptyList()

        val distractorPool = if (candidates.size >= 4) candidates else generalPool
        val rng = Random(System.currentTimeMillis())
        val selected = candidates.shuffled(rng).take(count * 3)
        val questions = mutableListOf<QuizQuestion>()

        for ((surahNum, verse) in selected) {
            if (questions.size >= count) break
            val info = SurahCatalog.findByNumber(surahNum)
            val question = when (type) {
                QuizType.COMPLETE_WORD -> buildCompleteWordQuestion(info, verse, distractorPool, rng)
                QuizType.NEXT_VERSE -> buildNextVerseQuestion(info, verse, map, memorizedVerseKeys, distractorPool, rng)
                QuizType.IDENTIFY_SURAH -> buildIdentifySurahQuestion(info, verse, rng)
            }
            if (question != null) questions.add(question)
        }
        questions
    }

    private fun buildCompleteWordQuestion(
        info: SurahInfo,
        verse: BundledVerse,
        pool: List<Pair<Int, BundledVerse>>,
        rng: Random
    ): QuizQuestion? {
        val words = tokenizeVerseText(verse.text)
        if (words.size < 3) return null
        val blankIdx = rng.nextInt(1, words.size)
        val answerWord = words[blankIdx]
        val answerNorm = ArabicNormalizer.normalize(answerWord)

        val distractors = mutableSetOf<String>()
        var attempts = 0
        while (distractors.size < 3 && attempts < 80) {
            attempts++
            val randVerse = pool[rng.nextInt(pool.size)].second
            val randTokens = tokenizeVerseText(randVerse.text)
            if (randTokens.isEmpty()) continue
            val candidate = randTokens[rng.nextInt(randTokens.size)]
            val norm = ArabicNormalizer.normalize(candidate)
            if (norm.length >= 2 && norm != answerNorm) {
                distractors.add(candidate)
            }
        }
        if (distractors.size < 3) return null

        val prompt = words.mapIndexed { idx, w -> if (idx == blankIdx) "________" else w }.joinToString(" ")
        val options = (distractors.toList() + answerWord).shuffled(rng)
        return QuizQuestion(
            type = QuizType.COMPLETE_WORD,
            surahName = info.nameArabic,
            ayahNumber = verse.number,
            promptText = prompt,
            options = options,
            correctIndex = options.indexOf(answerWord),
            referenceNote = "سورة ${info.nameArabic} • آية ${verse.number}"
        )
    }

    private fun buildNextVerseQuestion(
        info: SurahInfo,
        verse: BundledVerse,
        map: Map<Int, BundledSurah>,
        memorizedVerseKeys: Set<String>,
        pool: List<Pair<Int, BundledVerse>>,
        rng: Random
    ): QuizQuestion? {
        val verses = map[info.number]?.verses.orEmpty()
        val nextVerse = verses.firstOrNull { it.number == verse.number + 1 } ?: return null
        // Ensure BOTH the prompt verse and the next verse are within memorized content
        if ("${info.number}:${nextVerse.number}" !in memorizedVerseKeys) return null
        val answerText = nextVerse.text
        val distractors = mutableSetOf<String>()
        var attempts = 0
        while (distractors.size < 3 && attempts < 80) {
            attempts++
            val candidate = pool[rng.nextInt(pool.size)].second.text
            if (candidate != answerText && candidate != verse.text && candidate.length <= 120) {
                distractors.add(candidate)
            }
        }
        if (distractors.size < 3) return null
        val options = (distractors.toList() + answerText).shuffled(rng)
        return QuizQuestion(
            type = QuizType.NEXT_VERSE,
            surahName = info.nameArabic,
            ayahNumber = verse.number,
            promptText = verse.text,
            options = options,
            correctIndex = options.indexOf(answerText),
            referenceNote = "الآية التالية: سورة ${info.nameArabic} • آية ${nextVerse.number}"
        )
    }

    private fun buildIdentifySurahQuestion(
        info: SurahInfo,
        verse: BundledVerse,
        rng: Random
    ): QuizQuestion {
        val distractors = SurahCatalog.allSurahs
            .filter { it.number != info.number }
            .shuffled(rng)
            .take(3)
            .map { "سورة ${it.nameArabic}" }
        val answer = "سورة ${info.nameArabic}"
        val options = (distractors + answer).shuffled(rng)
        return QuizQuestion(
            type = QuizType.IDENTIFY_SURAH,
            surahName = info.nameArabic,
            ayahNumber = verse.number,
            promptText = verse.text,
            options = options,
            correctIndex = options.indexOf(answer),
            referenceNote = "سورة ${info.nameArabic} • آية ${verse.number}"
        )
    }

    private fun ensureLoaded(): Map<Int, BundledSurah> {
        cachedSurahs?.let { return it }
        val json = context.assets.open("quran_full.json").bufferedReader().use { it.readText() }
        val parsed = bundledAdapter.fromJson(json)
        val surahMap = parsed?.surahs?.associateBy { it.number }.orEmpty()

        val pageMap = HashMap<Int, MutableList<Pair<Int, BundledVerse>>>()
        surahMap.values.sortedBy { it.number }.forEach { surah ->
            surah.verses.forEach { verse ->
                pageMap.getOrPut(verse.page) { mutableListOf() }.add(surah.number to verse)
            }
        }
        cachedPageIndex = pageMap
        cachedSurahs = surahMap
        return surahMap
    }

    private fun buildSurahContent(
        info: SurahInfo,
        verses: List<BundledVerse>
    ): SurahContent {
        val ayahs = verses.mapIndexed { ayahIdx, verse ->
            val rawTokens = tokenizeVerseText(verse.text)
            val words = rawTokens.mapIndexed { wordIdx, token ->
                AyahWord(
                    index = wordIdx,
                    text = token,
                    normalizedForms = ArabicNormalizer.normalizeCandidates(token),
                    state = if (ayahIdx == 0 && wordIdx == 0) WordState.CURRENT else WordState.PENDING
                )
            }
            Ayah(
                surahNumber = info.number,
                number = verse.number,
                text = verse.text,
                words = words,
                page = verse.page,
                juz = verse.juz
            )
        }
        return SurahContent(info = info, ayahs = ayahs, fromCacheOrOffline = true)
    }

    private fun tokenizeVerseText(text: String): List<String> =
        text
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { token -> token.isNotEmpty() && !ArabicNormalizer.isPureOrnament(token) }
}
