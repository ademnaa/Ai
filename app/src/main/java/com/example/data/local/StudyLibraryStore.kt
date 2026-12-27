package com.example.data.local

import android.content.Context
import com.example.data.model.AudioClipEntry
import com.example.data.model.BookmarkEntry
import com.example.data.model.BookmarkFolder
import com.example.data.model.StudyLibraryData
import com.example.data.model.SurahCatalog
import com.example.data.model.WorshipLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Local JSON store for categorized bookmark folders, personal notes, and saved audio clip ranges.
 * Uses org.json so zero extra runtime adapters are required and performs a safe, non-destructive
 * one-time migration of legacy `bookmarkedPages` into the default folder.
 */
class StudyLibraryStore(private val context: Context) {

    private val storeFile: File
        get() = File(context.filesDir, "study_library.json")

    suspend fun load(legacyBookmarkedPages: Set<Int> = emptySet()): StudyLibraryData = withContext(Dispatchers.IO) {
        val loaded = readFromDisk() ?: StudyLibraryData()
        if (!loaded.migratedLegacyPages && legacyBookmarkedPages.isNotEmpty()) {
            val existingPages = loaded.bookmarks.map { it.pageNumber }.toSet()
            val migratedEntries = legacyBookmarkedPages
                .filterNot { it in existingPages }
                .sorted()
                .map { page ->
                    val approxJuz = WorshipLogic.juzForPage(page)
                    BookmarkEntry(
                        id = "migrated_page_$page",
                        folderId = StudyLibraryData.DEFAULT_BOOKMARKS_FOLDER_ID,
                        pageNumber = page,
                        surahNumber = 0,
                        surahNameArabic = "صفحة $page • الجزء $approxJuz",
                        note = "علامة محفوظة (تم الترحيل تلقائياً)"
                    )
                }
            val migrated = loaded.copy(
                migratedLegacyPages = true,
                bookmarks = migratedEntries + loaded.bookmarks
            )
            save(migrated)
            migrated
        } else if (!loaded.migratedLegacyPages) {
            val updated = loaded.copy(migratedLegacyPages = true)
            save(updated)
            updated
        } else {
            loaded
        }
    }

    suspend fun save(data: StudyLibraryData) = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject().apply {
                put("schemaVersion", data.schemaVersion)
                put("migratedLegacyPages", data.migratedLegacyPages)
                put("folders", JSONArray().apply {
                    data.folders.forEach { f ->
                        put(JSONObject().apply {
                            put("id", f.id)
                            put("nameArabic", f.nameArabic)
                            put("iconKey", f.iconKey)
                            put("createdAtMs", f.createdAtMs)
                        })
                    }
                })
                put("bookmarks", JSONArray().apply {
                    data.bookmarks.forEach { b ->
                        put(JSONObject().apply {
                            put("id", b.id)
                            put("folderId", b.folderId)
                            put("pageNumber", b.pageNumber)
                            put("surahNumber", b.surahNumber)
                            put("surahNameArabic", b.surahNameArabic)
                            if (b.ayahNumber != null) put("ayahNumber", b.ayahNumber)
                            put("note", b.note)
                            put("createdAtMs", b.createdAtMs)
                        })
                    }
                })
                put("audioClips", JSONArray().apply {
                    data.audioClips.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("folderId", c.folderId)
                            put("titleArabic", c.titleArabic)
                            put("reciterId", c.reciterId)
                            put("surahNumber", c.surahNumber)
                            put("surahNameArabic", c.surahNameArabic)
                            put("startAyah", c.startAyah)
                            put("endAyah", c.endAyah)
                            put("speed", c.speed.toDouble())
                            put("pauseForReciteSec", c.pauseForReciteSec)
                            put("createdAtMs", c.createdAtMs)
                        })
                    }
                })
            }
            val tmp = File(storeFile.parentFile, "study_library.json.tmp")
            tmp.writeText(root.toString(2))
            if (!tmp.renameTo(storeFile)) {
                storeFile.writeText(root.toString(2))
                tmp.delete()
            }
        }
    }

    private fun readFromDisk(): StudyLibraryData? {
        if (!storeFile.exists()) return null
        return runCatching {
            val root = JSONObject(storeFile.readText())
            val foldersArr = root.optJSONArray("folders")
            val folders = if (foldersArr != null && foldersArr.length() > 0) {
                (0 until foldersArr.length()).mapNotNull { i ->
                    val o = foldersArr.optJSONObject(i) ?: return@mapNotNull null
                    BookmarkFolder(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        nameArabic = o.optString("nameArabic").ifBlank { "مجلد" },
                        iconKey = o.optString("iconKey").ifBlank { "bookmark" },
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                    )
                }
            } else StudyLibraryData.defaultFolders()

            val bookmarksArr = root.optJSONArray("bookmarks")
            val bookmarks = if (bookmarksArr != null) {
                (0 until bookmarksArr.length()).mapNotNull { i ->
                    val o = bookmarksArr.optJSONObject(i) ?: return@mapNotNull null
                    val sNum = o.optInt("surahNumber", 0)
                    BookmarkEntry(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        folderId = o.optString("folderId").ifBlank { StudyLibraryData.DEFAULT_BOOKMARKS_FOLDER_ID },
                        pageNumber = o.optInt("pageNumber", 1).coerceIn(1, 604),
                        surahNumber = sNum,
                        surahNameArabic = o.optString("surahNameArabic").ifBlank {
                            if (sNum in 1..114) SurahCatalog.findByNumber(sNum).nameArabic else "المصحف الشريف"
                        },
                        ayahNumber = if (o.has("ayahNumber")) o.optInt("ayahNumber") else null,
                        note = o.optString("note", ""),
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                    )
                }
            } else emptyList()

            val clipsArr = root.optJSONArray("audioClips")
            val clips = if (clipsArr != null) {
                (0 until clipsArr.length()).mapNotNull { i ->
                    val o = clipsArr.optJSONObject(i) ?: return@mapNotNull null
                    val sNum = o.optInt("surahNumber", 1).coerceIn(1, 114)
                    AudioClipEntry(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        folderId = o.optString("folderId").ifBlank { StudyLibraryData.DEFAULT_CLIPS_FOLDER_ID },
                        titleArabic = o.optString("titleArabic").ifBlank { "مقطع صوتي" },
                        reciterId = o.optString("reciterId").ifBlank { "husary" },
                        surahNumber = sNum,
                        surahNameArabic = o.optString("surahNameArabic").ifBlank { SurahCatalog.findByNumber(sNum).nameArabic },
                        startAyah = o.optInt("startAyah", 1).coerceAtLeast(1),
                        endAyah = o.optInt("endAyah", 1).coerceAtLeast(1),
                        speed = o.optDouble("speed", 1.0).toFloat().coerceIn(0.75f, 1.5f),
                        pauseForReciteSec = o.optInt("pauseForReciteSec", 0).coerceIn(0, 20),
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                    )
                }
            } else emptyList()

            StudyLibraryData(
                schemaVersion = root.optInt("schemaVersion", 1),
                migratedLegacyPages = root.optBoolean("migratedLegacyPages", false),
                folders = folders,
                bookmarks = bookmarks,
                audioClips = clips
            )
        }.getOrNull()
    }
}
