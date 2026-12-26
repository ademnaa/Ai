package com.example.data.model

import android.icu.util.IslamicCalendar
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class PrayerTimeEntry(
    val id: String,
    val nameArabic: String,
    val hour: Int,
    val minute: Int,
    val isObligatory: Boolean = true
) {
    val totalMinutes: Int get() = hour * 60 + minute
    val formatted12h: String
        get() {
            val h12 = when {
                hour == 0 -> 12
                hour > 12 -> hour - 12
                else -> hour
            }
            val period = if (hour >= 12) "م" else "ص"
            return "%d:%02d %s".format(h12, minute, period)
        }
}

data class DailyPrayerSchedule(
    val entries: List<PrayerTimeEntry>,
    val qiblaBearingDegrees: Double
)

data class ZakatResult(
    val totalAssets: Double,
    val netZakatable: Double,
    val nisabValue: Double,
    val isDue: Boolean,
    val zakatAmount: Double
)

object WorshipLogic {
    private const val KAABA_LAT = 21.422487
    private const val KAABA_LNG = 39.826206

    val juzStartPages: List<Int> = listOf(
        1, 22, 42, 62, 82, 102, 122, 142, 162, 182,
        202, 222, 242, 262, 282, 302, 322, 342, 362, 382,
        402, 422, 442, 462, 482, 502, 522, 542, 562, 582
    )

    fun juzForPage(page: Int): Int {
        val safe = page.coerceIn(1, 604)
        var result = 1
        juzStartPages.forEachIndexed { idx, startPage ->
            if (safe >= startPage) result = idx + 1
        }
        return result
    }

    fun startPageForJuz(juz: Int): Int =
        juzStartPages.getOrElse(juz.coerceIn(1, 30) - 1) { 1 }

    /**
     * Exact great-circle initial bearing from (lat, lng) to the Kaaba in Makkah (0°..360° clockwise from North).
     */
    fun calculateQiblaBearing(lat: Double, lng: Double): Double {
        val phi1 = lat * PI / 180.0
        val phi2 = KAABA_LAT * PI / 180.0
        val dLambda = (KAABA_LNG - lng) * PI / 180.0
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val theta = atan2(y, x) * 180.0 / PI
        return (theta + 360.0) % 360.0
    }

    /**
     * Offline astronomical prayer times calculation (standard solar declination & equation of time).
     */
    fun calculatePrayerTimes(
        lat: Double,
        lng: Double,
        timeZoneId: String,
        method: PrayerCalcMethod,
        dateCalendar: Calendar = Calendar.getInstance()
    ): DailyPrayerSchedule {
        val tz = TimeZone.getTimeZone(timeZoneId)
        val tzOffsetHours = tz.getOffset(dateCalendar.timeInMillis) / 3_600_000.0

        val year = dateCalendar.get(Calendar.YEAR)
        val month = dateCalendar.get(Calendar.MONTH) + 1
        val day = dateCalendar.get(Calendar.DAY_OF_MONTH)

        val jd = julianDate(year, month, day)
        val d = jd - 2451545.0

        // Mean anomaly & ecliptic longitude
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2 * g))
        val e = 23.439 - 0.00000036 * d

        val ra = atan2Deg(cosDeg(e) * sinDeg(l), cosDeg(l)) / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val decl = asinDeg(sinDeg(e) * sinDeg(l))

        val noon = fixHour(12.0 + tzOffsetHours - lng / 15.0 - eqt)
        val sunriseOffset = hourAngle(lat, decl, 0.833) / 15.0
        val fajrOffset = hourAngle(lat, decl, method.fajrAngle) / 15.0

        // Shafi'i Asr shadow factor = 1
        val asrAlt = -atan(1.0 / (1.0 + tan(abs(lat - decl) * PI / 180.0))) * 180.0 / PI
        val asrOffset = hourAngle(lat, decl, asrAlt) / 15.0

        val sunrise = noon - sunriseOffset
        val sunset = noon + sunriseOffset
        val fajr = noon - fajrOffset
        val dhuhr = noon + (2.0 / 60.0) // 2 min precaution
        val asr = noon + asrOffset
        val maghrib = sunset
        val isha = if (method.ishaFixedMinutesAfterMaghrib != null) {
            maghrib + method.ishaFixedMinutesAfterMaghrib / 60.0
        } else {
            noon + hourAngle(lat, decl, method.ishaAngle) / 15.0
        }

        val entries = listOf(
            toEntry("fajr", "الفجر", fajr, true),
            toEntry("sunrise", "الشروق", sunrise, false),
            toEntry("dhuhr", "الظهر", dhuhr, true),
            toEntry("asr", "العصر", asr, true),
            toEntry("maghrib", "المغرب", maghrib, true),
            toEntry("isha", "العشاء", isha, true)
        )
        return DailyPrayerSchedule(
            entries = entries,
            qiblaBearingDegrees = calculateQiblaBearing(lat, lng)
        )
    }

    fun currentHijriDateArabic(): String {
        val hijriMonths = listOf(
            "محرم", "صفر", "ربيع الأول", "ربيع الآخر",
            "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
            "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
        )
        return runCatching {
            val cal = IslamicCalendar()
            val day = cal.get(IslamicCalendar.DAY_OF_MONTH)
            val month = cal.get(IslamicCalendar.MONTH).coerceIn(0, 11)
            val year = cal.get(IslamicCalendar.YEAR)
            "$day ${hijriMonths[month]} $year هـ"
        }.getOrDefault("التقويم الهجري")
    }

    fun calculateZakat(
        cash: Double,
        goldGrams: Double,
        goldPricePerGram: Double,
        silverGrams: Double,
        silverPricePerGram: Double,
        tradeGoods: Double,
        debts: Double,
        useGoldNisab: Boolean
    ): ZakatResult {
        val total = (cash.coerceAtLeast(0.0)) +
            (goldGrams.coerceAtLeast(0.0) * goldPricePerGram.coerceAtLeast(0.0)) +
            (silverGrams.coerceAtLeast(0.0) * silverPricePerGram.coerceAtLeast(0.0)) +
            (tradeGoods.coerceAtLeast(0.0))
        val net = (total - debts.coerceAtLeast(0.0)).coerceAtLeast(0.0)
        val nisab = if (useGoldNisab) {
            85.0 * goldPricePerGram.coerceAtLeast(0.0)
        } else {
            595.0 * silverPricePerGram.coerceAtLeast(0.0)
        }
        val isDue = nisab > 0.0 && net >= nisab
        return ZakatResult(
            totalAssets = total,
            netZakatable = net,
            nisabValue = nisab,
            isDue = isDue,
            zakatAmount = if (isDue) net * 0.025 else 0.0
        )
    }

    private fun toEntry(id: String, name: String, rawHour: Double, obligatory: Boolean): PrayerTimeEntry {
        val safe = fixHour(rawHour)
        val totalMinutes = Math.round(safe * 60.0).toInt() % (24 * 60)
        return PrayerTimeEntry(
            id = id,
            nameArabic = name,
            hour = totalMinutes / 60,
            minute = totalMinutes % 60,
            isObligatory = obligatory
        )
    }

    private fun hourAngle(lat: Double, decl: Double, angle: Double): Double {
        val numerator = -sinDeg(angle) - sinDeg(lat) * sinDeg(decl)
        val denominator = cosDeg(lat) * cosDeg(decl)
        val cosVal = (numerator / denominator).coerceIn(-1.0, 1.0)
        return acos(cosVal) * 180.0 / PI
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sinDeg(d: Double) = sin(d * PI / 180.0)
    private fun cosDeg(d: Double) = cos(d * PI / 180.0)
    private fun asinDeg(x: Double) = asin(x.coerceIn(-1.0, 1.0)) * 180.0 / PI
    private fun atan2Deg(y: Double, x: Double) = atan2(y, x) * 180.0 / PI
    private fun fixAngle(a: Double): Double = (a % 360.0 + 360.0) % 360.0
    private fun fixHour(h: Double): Double = (h % 24.0 + 24.0) % 24.0
}
