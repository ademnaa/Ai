package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class AppTab {
    RECITATION,
    AZKAR,
    WORSHIP,
    LIBRARY,
    PROFILE
}

enum class RecitationMode {
    TRACKING,
    MEMORIZATION
}

enum class RecitationViewMode {
    REAL_MUSHAF,
    MUSHAF,
    CARDS
}

enum class WordState {
    PENDING,
    CURRENT,
    MATCHED,
    MISSED,
    HINTED
}

enum class RevelationType {
    MECCAN,
    MEDINAN
}

enum class ErrorCategory {
    SKIPPED,
    LETTER_SUBSTITUTION,
    HARAKAH_OR_MADD,
    EXTRA_WORD,
    NEAR_MISS
}

data class SurahInfo(
    val number: Int,
    val nameArabic: String,
    val verseCount: Int,
    val revelationType: RevelationType,
    val isBundledOffline: Boolean
)

data class AyahWord(
    val index: Int,
    val text: String,
    val normalizedForms: List<String>,
    val state: WordState = WordState.PENDING
)

data class Ayah(
    val surahNumber: Int = 1,
    val number: Int,
    val text: String,
    val words: List<AyahWord>,
    val page: Int = 1,
    val juz: Int = 1,
    val isCompleted: Boolean = false
)

data class SurahContent(
    val info: SurahInfo,
    val ayahs: List<Ayah>,
    val fromCacheOrOffline: Boolean
)

@JsonClass(generateAdapter = true)
data class RecitationMistake(
    @Json(name = "id") val id: String,
    @Json(name = "surahNumber") val surahNumber: Int,
    @Json(name = "surahName") val surahName: String,
    @Json(name = "ayahNumber") val ayahNumber: Int,
    @Json(name = "expectedWord") val expectedWord: String,
    @Json(name = "spokenWord") val spokenWord: String,
    @Json(name = "category") val category: String,
    @Json(name = "explanation") val explanation: String,
    @Json(name = "timestampMs") val timestampMs: Long,
    @Json(name = "resolved") val resolved: Boolean = false
) {
    fun categoryEnum(): ErrorCategory =
        runCatching { ErrorCategory.valueOf(category) }.getOrDefault(ErrorCategory.NEAR_MISS)
}

enum class QuizType {
    COMPLETE_WORD,
    NEXT_VERSE,
    IDENTIFY_SURAH
}

enum class QuizScope {
    ALL_MEMORIZED,
    MEMORIZED_JUZS,
    CURRENT_SURAH_MEMORIZED
}

data class QuizQuestion(
    val type: QuizType,
    val surahName: String,
    val ayahNumber: Int,
    val promptText: String,
    val options: List<String>,
    val correctIndex: Int,
    val referenceNote: String
)

@JsonClass(generateAdapter = true)
data class BundledQuranRoot(
    @Json(name = "surahs") val surahs: List<BundledSurah>
)

@JsonClass(generateAdapter = true)
data class BundledSurah(
    @Json(name = "number") val number: Int,
    @Json(name = "verses") val verses: List<BundledVerse>
)

@JsonClass(generateAdapter = true)
data class BundledVerse(
    @Json(name = "number") val number: Int,
    @Json(name = "text") val text: String,
    @Json(name = "page") val page: Int = 1,
    @Json(name = "juz") val juz: Int = 1
)
