package com.example.data.network

import android.content.Context
import com.example.data.model.PrayerCalcMethod
import com.example.data.model.PrayerTimeEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class OnlinePrayerResult(
    val entries: List<PrayerTimeEntry>,
    val hijriArabic: String,
    val methodName: String,
    val fetchedDateKey: String,
    val fetchedAtMillis: Long,
    val isFromInternet: Boolean
)

data class OnlineTafsirResult(
    val surahNumber: Int,
    val ayahNumber: Int,
    val tafsirText: String,
    val sourceName: String
)

/**
 * Live online Islamic services backed by free, reliable public APIs:
 * - Aladhan API (https://api.aladhan.com/v1/timings) — ultra-accurate prayer timings including Algeria method 19
 * - AlQuran Cloud API (https://api.alquran.cloud/v1/ayah) — Tafsir Al-Muyassar for verse review
 * Both results are cached in SharedPreferences so they keep working smoothly offline.
 */
class IslamicOnlineService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val cachePrefs by lazy {
        context.getSharedPreferences("warattil_online_cache", Context.MODE_PRIVATE)
    }

    suspend fun fetchPrayerTimes(
        lat: Double,
        lng: Double,
        method: PrayerCalcMethod,
        locationKey: String
    ): Result<OnlinePrayerResult> = withContext(Dispatchers.IO) {
        runCatching {
            val today = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
            val url = "https://api.aladhan.com/v1/timings/$today" +
                "?latitude=$lat&longitude=$lng&method=${method.aladhanMethodId}"

            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code}" }
                val body = response.body?.string().orEmpty()
                val parsed = parseAladhanJson(body, today)
                saveCachedPrayer(locationKey, method.id, body, today)
                parsed
            }
        }
    }

    fun getCachedPrayerTimes(locationKey: String, methodId: String): OnlinePrayerResult? {
        val raw = cachePrefs.getString("prayer_${locationKey}_$methodId", null) ?: return null
        val savedDate = cachePrefs.getString("prayer_date_${locationKey}_$methodId", "") ?: ""
        val savedTime = cachePrefs.getLong("prayer_ts_${locationKey}_$methodId", 0L)
        return runCatching {
            parseAladhanJson(raw, savedDate).copy(
                fetchedAtMillis = savedTime,
                isFromInternet = true
            )
        }.getOrNull()
    }

    private fun saveCachedPrayer(locationKey: String, methodId: String, rawJson: String, dateKey: String) {
        cachePrefs.edit()
            .putString("prayer_${locationKey}_$methodId", rawJson)
            .putString("prayer_date_${locationKey}_$methodId", dateKey)
            .putLong("prayer_ts_${locationKey}_$methodId", System.currentTimeMillis())
            .apply()
    }

    private fun parseAladhanJson(rawJson: String, dateKey: String): OnlinePrayerResult {
        val root = JSONObject(rawJson)
        val data = root.getJSONObject("data")
        val timings = data.getJSONObject("timings")
        val hijri = data.optJSONObject("date")?.optJSONObject("hijri")
        val hijriDay = hijri?.optString("day").orEmpty()
        val hijriMonthAr = hijri?.optJSONObject("month")?.optString("ar").orEmpty()
        val hijriYear = hijri?.optString("year").orEmpty()
        val hijriFormatted = if (hijriDay.isNotBlank() && hijriMonthAr.isNotBlank()) {
            "$hijriDay $hijriMonthAr $hijriYear هـ"
        } else {
            ""
        }
        val methodName = data.optJSONObject("meta")?.optJSONObject("method")?.optString("name").orEmpty()

        val entries = listOf(
            parseTimingEntry("fajr", "الفجر", timings.getString("Fajr"), true),
            parseTimingEntry("sunrise", "الشروق", timings.getString("Sunrise"), false),
            parseTimingEntry("dhuhr", "الظهر", timings.getString("Dhuhr"), true),
            parseTimingEntry("asr", "العصر", timings.getString("Asr"), true),
            parseTimingEntry("maghrib", "المغرب", timings.getString("Maghrib"), true),
            parseTimingEntry("isha", "العشاء", timings.getString("Isha"), true)
        )
        return OnlinePrayerResult(
            entries = entries,
            hijriArabic = hijriFormatted,
            methodName = methodName,
            fetchedDateKey = dateKey,
            fetchedAtMillis = System.currentTimeMillis(),
            isFromInternet = true
        )
    }

    private fun parseTimingEntry(
        id: String,
        nameArabic: String,
        rawValue: String,
        isObligatory: Boolean
    ): PrayerTimeEntry {
        val clean = rawValue.substringBefore(" ").trim()
        val parts = clean.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return PrayerTimeEntry(
            id = id,
            nameArabic = nameArabic,
            hour = h.coerceIn(0, 23),
            minute = m.coerceIn(0, 59),
            isObligatory = isObligatory
        )
    }

    suspend fun fetchAyahTafsir(
        surahNumber: Int,
        ayahNumber: Int
    ): Result<OnlineTafsirResult> = withContext(Dispatchers.IO) {
        val cacheKey = "tafsir_${surahNumber}_${ayahNumber}"
        cachePrefs.getString(cacheKey, null)?.let { cached ->
            return@withContext Result.success(
                OnlineTafsirResult(
                    surahNumber = surahNumber,
                    ayahNumber = ayahNumber,
                    tafsirText = cached,
                    sourceName = "التفسير الميسّر (محفوظ)"
                )
            )
        }

        runCatching {
            val url = "https://api.alquran.cloud/v1/ayah/$surahNumber:$ayahNumber/ar.muyassar"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code}" }
                val root = JSONObject(response.body?.string().orEmpty())
                val text = root.getJSONObject("data").getString("text").trim()
                cachePrefs.edit().putString(cacheKey, text).apply()
                OnlineTafsirResult(
                    surahNumber = surahNumber,
                    ayahNumber = ayahNumber,
                    tafsirText = text,
                    sourceName = "التفسير الميسّر"
                )
            }
        }
    }
}
