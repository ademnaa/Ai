package com.example.data.model

data class BookmarkFolder(
    val id: String,
    val nameArabic: String,
    val iconKey: String = "bookmark",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class BookmarkEntry(
    val id: String,
    val folderId: String,
    val pageNumber: Int,
    val surahNumber: Int,
    val surahNameArabic: String,
    val ayahNumber: Int? = null,
    val note: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class AudioClipEntry(
    val id: String,
    val folderId: String,
    val titleArabic: String,
    val reciterId: String,
    val surahNumber: Int,
    val surahNameArabic: String,
    val startAyah: Int,
    val endAyah: Int,
    val speed: Float = 1.0f,
    val pauseForReciteSec: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class StudyLibraryData(
    val schemaVersion: Int = 1,
    val migratedLegacyPages: Boolean = false,
    val folders: List<BookmarkFolder> = defaultFolders(),
    val bookmarks: List<BookmarkEntry> = emptyList(),
    val audioClips: List<AudioClipEntry> = emptyList()
) {
    companion object {
        const val DEFAULT_BOOKMARKS_FOLDER_ID = "folder_mushaf_bookmarks"
        const val DEFAULT_NOTES_FOLDER_ID = "folder_reflections"
        const val DEFAULT_CLIPS_FOLDER_ID = "folder_audio_clips"

        fun defaultFolders(): List<BookmarkFolder> = listOf(
            BookmarkFolder(DEFAULT_BOOKMARKS_FOLDER_ID, "علامات المصحف", "bookmark"),
            BookmarkFolder(DEFAULT_NOTES_FOLDER_ID, "خواطر وتدبّرات", "note"),
            BookmarkFolder(DEFAULT_CLIPS_FOLDER_ID, "مقاطع الحفظ", "audio")
        )
    }
}

data class WordMeaningEntry(
    val wordArabic: String,
    val meaningArabic: String
)

enum class OfflinePackStatus {
    NOT_DOWNLOADED,
    DOWNLOADING,
    PAUSED,
    DOWNLOADED,
    ERROR
}

data class OfflinePackDescriptor(
    val id: String,
    val titleArabic: String,
    val subtitleArabic: String,
    val reciterId: String,
    val surahNumber: Int,
    val ayahCount: Int,
    val estimatedSizeMb: Float
)

data class OfflinePackState(
    val packId: String,
    val status: OfflinePackStatus = OfflinePackStatus.NOT_DOWNLOADED,
    val downloadedAyahs: Int = 0,
    val totalAyahs: Int = 0,
    val bytesOnDisk: Long = 0L,
    val errorMessage: String? = null
) {
    val progress: Float
        get() = if (totalAyahs <= 0) 0f else (downloadedAyahs.toFloat() / totalAyahs.toFloat()).coerceIn(0f, 1f)
}

data class StorageSummary(
    val offlinePacksBytes: Long = 0L,
    val availableDeviceBytes: Long = 0L,
    val totalDeviceBytes: Long = 0L
)
