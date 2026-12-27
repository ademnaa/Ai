package com.example.data.local

import android.content.Context
import android.os.StatFs
import com.example.audio.RecitersCatalog
import com.example.data.model.OfflinePackDescriptor
import com.example.data.model.OfflinePackState
import com.example.data.model.OfflinePackStatus
import com.example.data.model.StorageSummary
import com.example.data.model.SurahCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Real resumable offline audio pack manager backed by `filesDir/offline_packs/` and OkHttpClient.
 *
 * Downloads authentic ayah MP3 files from everyayah.com per surah so the user can listen
 * and repeat offline. Supports real progress, pause/cancel, resume (skips completed non-empty files),
 * retry on failure, deletion, and real disk usage via [StatFs].
 */
class OfflinePackManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = mutableMapOf<String, Job>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val packsRootDir: File
        get() = File(appContext.filesDir, "offline_packs").apply { mkdirs() }

    private val _packStates = MutableStateFlow<Map<String, OfflinePackState>>(emptyMap())
    val packStates: StateFlow<Map<String, OfflinePackState>> = _packStates.asStateFlow()

    private val _storageSummary = MutableStateFlow(StorageSummary())
    val storageSummary: StateFlow<StorageSummary> = _storageSummary.asStateFlow()

    /** Curated downloadable surah packs (most memorized surahs) for the currently selected reciter. */
    fun availablePacksForReciter(reciterId: String): List<OfflinePackDescriptor> {
        val reciter = RecitersCatalog.findById(reciterId)
        val prioritySurahs = listOf(1, 18, 36, 55, 56, 67, 78, 87, 93, 94, 97, 108, 109, 112, 113, 114)
        return prioritySurahs.map { sNum ->
            val info = SurahCatalog.findByNumber(sNum)
            OfflinePackDescriptor(
                id = "${reciter.id}_surah_${"%03d".format(sNum)}",
                titleArabic = "سورة ${info.nameArabic}",
                subtitleArabic = "${reciter.nameArabic} • ${info.verseCount} آية",
                reciterId = reciter.id,
                surahNumber = sNum,
                ayahCount = info.verseCount,
                estimatedSizeMb = ((info.verseCount * 0.14f)).coerceAtLeast(0.4f)
            )
        }
    }

    fun refreshDiskStatus(reciterId: String) {
        scope.launch {
            val descriptors = availablePacksForReciter(reciterId)
            val updated = _packStates.value.toMutableMap()
            for (desc in descriptors) {
                if (activeJobs[desc.id]?.isActive == true) continue
                val dir = packDirectory(desc.reciterId, desc.surahNumber)
                val (downloadedCount, totalBytes) = inspectPackDir(dir, desc.ayahCount)
                val status = when {
                    downloadedCount >= desc.ayahCount && desc.ayahCount > 0 -> OfflinePackStatus.DOWNLOADED
                    downloadedCount > 0 -> OfflinePackStatus.PAUSED
                    else -> OfflinePackStatus.NOT_DOWNLOADED
                }
                updated[desc.id] = OfflinePackState(
                    packId = desc.id,
                    status = status,
                    downloadedAyahs = downloadedCount,
                    totalAyahs = desc.ayahCount,
                    bytesOnDisk = totalBytes
                )
            }
            _packStates.value = updated
            refreshStorageSummary()
        }
    }

    fun startOrResumePack(descriptor: OfflinePackDescriptor) {
        if (activeJobs[descriptor.id]?.isActive == true) return
        val reciter = RecitersCatalog.findById(descriptor.reciterId)
        val dir = packDirectory(descriptor.reciterId, descriptor.surahNumber).apply { mkdirs() }

        val job = scope.launch {
            var downloaded = 0
            var bytes = 0L
            // Check already completed files for seamless resume
            for (ayah in 1..descriptor.ayahCount) {
                val f = ayahFile(dir, descriptor.surahNumber, ayah)
                if (f.exists() && f.length() > 512L) {
                    downloaded++
                    bytes += f.length()
                }
            }
            _packStates.update {
                it + (descriptor.id to OfflinePackState(
                    packId = descriptor.id,
                    status = OfflinePackStatus.DOWNLOADING,
                    downloadedAyahs = downloaded,
                    totalAyahs = descriptor.ayahCount,
                    bytesOnDisk = bytes
                ))
            }

            try {
                for (ayah in 1..descriptor.ayahCount) {
                    val targetFile = ayahFile(dir, descriptor.surahNumber, ayah)
                    if (targetFile.exists() && targetFile.length() > 512L) continue

                    val url = RecitersCatalog.ayahAudioUrl(reciter, descriptor.surahNumber, ayah)
                    val request = Request.Builder().url(url).build()
                    val tempFile = File(dir, "${targetFile.name}.part")

                    client.newCall(request).execute().use { response ->
                        check(response.isSuccessful) { "تعذّر تنزيل الآية $ayah (HTTP ${response.code})" }
                        val body = response.body ?: error("استجابة فارغة")
                        body.byteStream().use { input ->
                            tempFile.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                    }

                    if (tempFile.length() <= 512L) {
                        tempFile.delete()
                        error("ملف صوتي غير مكتمل للآية $ayah")
                    }
                    if (!tempFile.renameTo(targetFile)) {
                        tempFile.copyTo(targetFile, overwrite = true)
                        tempFile.delete()
                    }
                    downloaded++
                    bytes += targetFile.length()

                    _packStates.update {
                        it + (descriptor.id to OfflinePackState(
                            packId = descriptor.id,
                            status = OfflinePackStatus.DOWNLOADING,
                            downloadedAyahs = downloaded,
                            totalAyahs = descriptor.ayahCount,
                            bytesOnDisk = bytes
                        ))
                    }
                }

                _packStates.update {
                    it + (descriptor.id to OfflinePackState(
                        packId = descriptor.id,
                        status = OfflinePackStatus.DOWNLOADED,
                        downloadedAyahs = downloaded,
                        totalAyahs = descriptor.ayahCount,
                        bytesOnDisk = bytes
                    ))
                }
                refreshStorageSummary()
            } catch (e: CancellationException) {
                _packStates.update {
                    it + (descriptor.id to OfflinePackState(
                        packId = descriptor.id,
                        status = OfflinePackStatus.PAUSED,
                        downloadedAyahs = downloaded,
                        totalAyahs = descriptor.ayahCount,
                        bytesOnDisk = bytes
                    ))
                }
                refreshStorageSummary()
                throw e
            } catch (e: Exception) {
                _packStates.update {
                    it + (descriptor.id to OfflinePackState(
                        packId = descriptor.id,
                        status = OfflinePackStatus.ERROR,
                        downloadedAyahs = downloaded,
                        totalAyahs = descriptor.ayahCount,
                        bytesOnDisk = bytes,
                        errorMessage = e.message ?: "انقطع الاتصال — يمكنك الاستئناف أو إعادة المحاولة"
                    ))
                }
                refreshStorageSummary()
            } finally {
                activeJobs.remove(descriptor.id)
            }
        }
        activeJobs[descriptor.id] = job
    }

    fun pausePack(packId: String) {
        activeJobs[packId]?.cancel()
        activeJobs.remove(packId)
    }

    fun deletePack(descriptor: OfflinePackDescriptor) {
        pausePack(descriptor.id)
        scope.launch {
            packDirectory(descriptor.reciterId, descriptor.surahNumber).deleteRecursively()
            _packStates.update {
                it + (descriptor.id to OfflinePackState(
                    packId = descriptor.id,
                    status = OfflinePackStatus.NOT_DOWNLOADED,
                    downloadedAyahs = 0,
                    totalAyahs = descriptor.ayahCount,
                    bytesOnDisk = 0L
                ))
            }
            refreshStorageSummary()
        }
    }

    fun resolveLocalAyahFile(reciterId: String, surahNumber: Int, ayahNumber: Int): File? {
        val dir = packDirectory(reciterId, surahNumber)
        val file = ayahFile(dir, surahNumber, ayahNumber)
        return if (file.exists() && file.length() > 512L) file else null
    }

    private fun refreshStorageSummary() {
        val used = folderSizeBytes(packsRootDir)
        val stat = runCatching { StatFs(appContext.filesDir.absolutePath) }.getOrNull()
        _storageSummary.value = StorageSummary(
            offlinePacksBytes = used,
            availableDeviceBytes = stat?.availableBytes ?: 0L,
            totalDeviceBytes = stat?.totalBytes ?: 0L
        )
    }

    private fun packDirectory(reciterId: String, surahNumber: Int): File =
        File(File(packsRootDir, reciterId), "surah_${"%03d".format(surahNumber)}")

    private fun ayahFile(dir: File, surahNumber: Int, ayahNumber: Int): File {
        val sss = "%03d".format(surahNumber.coerceIn(1, 114))
        val aaa = "%03d".format(ayahNumber.coerceAtLeast(1))
        return File(dir, "$sss$aaa.mp3")
    }

    private fun inspectPackDir(dir: File, expectedCount: Int): Pair<Int, Long> {
        if (!dir.exists()) return 0 to 0L
        var count = 0
        var bytes = 0L
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".mp3") && file.length() > 512L) {
                count++
                bytes += file.length()
            }
        }
        return count.coerceAtMost(expectedCount) to bytes
    }

    private fun folderSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
