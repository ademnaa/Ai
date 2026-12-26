package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class RecitationMode {
    TRACKING,
    MEMORIZATION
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
    val number: Int,
    val text: String,
    val words: List<AyahWord>,
    val isCompleted: Boolean = false
)

data class SurahContent(
    val info: SurahInfo,
    val ayahs: List<Ayah>,
    val fromCacheOrOffline: Boolean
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
    @Json(name = "text") val text: String
)

@JsonClass(generateAdapter = true)
data class QuranApiVersesResponse(
    @Json(name = "verses") val verses: List<QuranApiVerse>,
    @Json(name = "pagination") val pagination: QuranApiPagination? = null
)

@JsonClass(generateAdapter = true)
data class QuranApiPagination(
    @Json(name = "current_page") val currentPage: Int = 1,
    @Json(name = "next_page") val nextPage: Int? = null,
    @Json(name = "total_pages") val totalPages: Int = 1
)

@JsonClass(generateAdapter = true)
data class QuranApiVerse(
    @Json(name = "id") val id: Int,
    @Json(name = "verse_key") val verseKey: String,
    @Json(name = "text_uthmani") val textUthmani: String
)
