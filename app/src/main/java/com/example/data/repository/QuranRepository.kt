package com.example.data.repository

import android.content.Context
import com.example.data.model.Ayah
import com.example.data.model.AyahWord
import com.example.data.model.BundledQuranRoot
import com.example.data.model.BundledSurah
import com.example.data.model.BundledVerse
import com.example.data.model.SurahCatalog
import com.example.data.model.SurahContent
import com.example.data.model.SurahInfo
import com.example.data.model.WordState
import com.example.data.remote.QuranApiService
import com.example.speech.ArabicNormalizer
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class QuranRepository(
    private val context: Context,
    private val apiService: QuranApiService = QuranApiService.create(),
    private val moshi: Moshi = Moshi.Builder().build()
) {
    private val bundledAdapter by lazy { moshi.adapter(BundledQuranRoot::class.java) }
    private val singleSurahAdapter by lazy { moshi.adapter(BundledSurah::class.java) }
    private val cacheDir: File by lazy {
        File(context.filesDir, "quran_cache").apply { mkdirs() }
    }

    @Volatile
    private var bundledMap: Map<Int, BundledSurah>? = null

    fun isSurahCachedOrBundled(surahNumber: Int): Boolean {
        if (surahNumber in SurahCatalog.bundledNumbers) return true
        return File(cacheDir, "surah_$surahNumber.json").exists()
    }

    suspend fun getSurah(surahNumber: Int): Result<SurahContent> = withContext(Dispatchers.IO) {
        val info = SurahCatalog.findByNumber(surahNumber)

        // 1. Try bundled offline asset first for instant startup
        val bundled = loadBundledMap()[surahNumber]
        if (bundled != null) {
            return@withContext Result.success(buildSurahContent(info, bundled.verses, fromCache = true))
        }

        // 2. Try locally cached API response (only if complete)
        val cacheFile = File(cacheDir, "surah_$surahNumber.json")
        if (cacheFile.exists()) {
            runCatching {
                val cached = singleSurahAdapter.fromJson(cacheFile.readText())
                if (cached != null && cached.verses.size >= info.verseCount) {
                    return@withContext Result.success(
                        buildSurahContent(info, cached.verses, fromCache = true)
                    )
                }
            }
        }

        // 3. Fetch all Uthmani verses from Quran.com API v4 (handling pagination for long surahs)
        runCatching {
            val collected = LinkedHashMap<Int, BundledVerse>()
            var page = 1
            val maxPages = 10

            while (page <= maxPages) {
                val response = apiService.getUthmaniVerses(
                    chapterNumber = surahNumber,
                    page = page,
                    perPage = 50
                )
                if (response.verses.isEmpty()) break

                response.verses.forEachIndexed { idx, apiVerse ->
                    val num = apiVerse.verseKey.substringAfter(':').toIntOrNull()
                        ?: ((page - 1) * 50 + idx + 1)
                    collected[num] = BundledVerse(number = num, text = apiVerse.textUthmani.trim())
                }

                val pagination = response.pagination
                val hasMorePages = when {
                    pagination != null -> pagination.nextPage != null && page < pagination.totalPages
                    else -> collected.size < info.verseCount && response.verses.size >= 50
                }
                if (!hasMorePages || collected.size >= info.verseCount) break
                page++
            }

            val verses = collected.values.sortedBy { it.number }
            if (verses.isEmpty()) {
                throw IllegalStateException("Empty verses response")
            }
            val payload = BundledSurah(number = surahNumber, verses = verses)
            cacheFile.writeText(singleSurahAdapter.toJson(payload))
            buildSurahContent(info, verses, fromCache = false)
        }
    }

    private fun loadBundledMap(): Map<Int, BundledSurah> {
        bundledMap?.let { return it }
        val json = context.assets.open("quran_sample.json").bufferedReader().use { it.readText() }
        val parsed = bundledAdapter.fromJson(json)
        val map = parsed?.surahs?.associateBy { it.number }.orEmpty()
        bundledMap = map
        return map
    }

    private fun buildSurahContent(
        info: SurahInfo,
        verses: List<BundledVerse>,
        fromCache: Boolean
    ): SurahContent {
        val ayahs = verses.mapIndexed { ayahIdx, verse ->
            val rawTokens = verse.text
                .split(Regex("\\s+"))
                .map { it.trim() }
                .filter { token -> token.isNotEmpty() && !ArabicNormalizer.isPureOrnament(token) }

            val words = rawTokens.mapIndexed { wordIdx, token ->
                AyahWord(
                    index = wordIdx,
                    text = token,
                    normalizedForms = ArabicNormalizer.normalizeCandidates(token),
                    state = if (ayahIdx == 0 && wordIdx == 0) WordState.CURRENT else WordState.PENDING
                )
            }
            Ayah(number = verse.number, text = verse.text, words = words)
        }
        return SurahContent(info = info, ayahs = ayahs, fromCacheOrOffline = fromCache)
    }
}
