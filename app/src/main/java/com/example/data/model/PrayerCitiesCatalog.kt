package com.example.data.model

data class PrayerCity(
    val id: String,
    val nameArabic: String,
    val countryArabic: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val wilayaCode: Int? = null
)

enum class PrayerCalcMethod(
    val id: String,
    val titleArabic: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val aladhanMethodId: Int,
    val ishaFixedMinutesAfterMaghrib: Int? = null
) {
    ALGERIA("algeria", "وزارة الشؤون الدينية (الجزائر)", 18.0, 17.0, 19),
    UMM_AL_QURA("umm_al_qura", "أم القرى (مكة)", 18.5, 0.0, 4, 90),
    MWL("mwl", "رابطة العالم الإسلامي", 18.0, 17.0, 3),
    EGYPT("egypt", "الهيئة المصرية", 19.5, 17.5, 5),
    KARACHI("karachi", "جامعة كراتشي", 18.0, 18.0, 1),
    ISNA("isna", "أمريكا الشمالية (ISNA)", 15.0, 15.0, 2);

    companion object {
        fun fromId(id: String): PrayerCalcMethod =
            entries.firstOrNull { it.id == id } ?: ALGERIA
    }
}

object PrayerCitiesCatalog {
    /** All 58 Algerian Wilayas (01 Adrar .. 58 El Meniaa) with accurate GPS coordinates. */
    val algerianWilayas: List<PrayerCity> = listOf(
        PrayerCity("dz_01", "01 - أدرار", "الجزائر", 27.8742, -0.2939, "Africa/Algiers", 1),
        PrayerCity("dz_02", "02 - الشلف", "الجزائر", 36.1653, 1.3345, "Africa/Algiers", 2),
        PrayerCity("dz_03", "03 - الأغواط", "الجزائر", 33.8000, 2.8651, "Africa/Algiers", 3),
        PrayerCity("dz_04", "04 - أم البواقي", "الجزائر", 35.8754, 7.1135, "Africa/Algiers", 4),
        PrayerCity("dz_05", "05 - باتنة", "الجزائر", 35.5560, 6.1741, "Africa/Algiers", 5),
        PrayerCity("dz_06", "06 - بجاية", "الجزائر", 36.7515, 5.0557, "Africa/Algiers", 6),
        PrayerCity("dz_07", "07 - بسكرة", "الجزائر", 34.8504, 5.7281, "Africa/Algiers", 7),
        PrayerCity("dz_08", "08 - بشار", "الجزائر", 31.6167, -2.2167, "Africa/Algiers", 8),
        PrayerCity("dz_09", "09 - البليدة", "الجزائر", 36.4700, 2.8300, "Africa/Algiers", 9),
        PrayerCity("dz_10", "10 - البويرة", "الجزائر", 36.3749, 3.9020, "Africa/Algiers", 10),
        PrayerCity("dz_11", "11 - تمنراست", "الجزائر", 22.7850, 5.5228, "Africa/Algiers", 11),
        PrayerCity("dz_12", "12 - تبسة", "الجزائر", 35.4042, 8.1242, "Africa/Algiers", 12),
        PrayerCity("dz_13", "13 - تلمسان", "الجزائر", 34.8783, -1.3150, "Africa/Algiers", 13),
        PrayerCity("dz_14", "14 - تيارت", "الجزائر", 35.3710, 1.3170, "Africa/Algiers", 14),
        PrayerCity("dz_15", "15 - تيزي وزو", "الجزائر", 36.7169, 4.0497, "Africa/Algiers", 15),
        PrayerCity("dz_16", "16 - الجزائر العاصمة", "الجزائر", 36.7538, 3.0588, "Africa/Algiers", 16),
        PrayerCity("dz_17", "17 - الجلفة", "الجزائر", 34.6728, 3.2630, "Africa/Algiers", 17),
        PrayerCity("dz_18", "18 - جيجل", "الجزائر", 36.8206, 5.7667, "Africa/Algiers", 18),
        PrayerCity("dz_19", "19 - سطيف", "الجزائر", 36.1905, 5.4137, "Africa/Algiers", 19),
        PrayerCity("dz_20", "20 - سعيدة", "الجزائر", 34.8303, 0.1517, "Africa/Algiers", 20),
        PrayerCity("dz_21", "21 - سكيكدة", "الجزائر", 36.8762, 6.9092, "Africa/Algiers", 21),
        PrayerCity("dz_22", "22 - سيدي بلعباس", "الجزائر", 35.1899, -0.6309, "Africa/Algiers", 22),
        PrayerCity("dz_23", "23 - عنابة", "الجزائر", 36.9000, 7.7667, "Africa/Algiers", 23),
        PrayerCity("dz_24", "24 - قالمة", "الجزائر", 36.4621, 7.4261, "Africa/Algiers", 24),
        PrayerCity("dz_25", "25 - قسنطينة", "الجزائر", 36.3650, 6.6147, "Africa/Algiers", 25),
        PrayerCity("dz_26", "26 - المدية", "الجزائر", 36.2642, 2.7539, "Africa/Algiers", 26),
        PrayerCity("dz_27", "27 - مستغانم", "الجزائر", 35.9312, 0.0892, "Africa/Algiers", 27),
        PrayerCity("dz_28", "28 - المسيلة", "الجزائر", 35.7058, 4.5419, "Africa/Algiers", 28),
        PrayerCity("dz_29", "29 - معسكر", "الجزائر", 35.3966, 0.1403, "Africa/Algiers", 29),
        PrayerCity("dz_30", "30 - ورقلة", "الجزائر", 31.9493, 5.3250, "Africa/Algiers", 30),
        PrayerCity("dz_31", "31 - وهران", "الجزائر", 35.6971, -0.6308, "Africa/Algiers", 31),
        PrayerCity("dz_32", "32 - البيض", "الجزائر", 33.6832, 1.0193, "Africa/Algiers", 32),
        PrayerCity("dz_33", "33 - إليزي", "الجزائر", 26.4833, 8.4667, "Africa/Algiers", 33),
        PrayerCity("dz_34", "34 - برج بوعريريج", "الجزائر", 36.0732, 4.7611, "Africa/Algiers", 34),
        PrayerCity("dz_35", "35 - بومرداس", "الجزائر", 36.7594, 3.4772, "Africa/Algiers", 35),
        PrayerCity("dz_36", "36 - الطارف", "الجزائر", 36.7672, 8.3138, "Africa/Algiers", 36),
        PrayerCity("dz_37", "37 - تندوف", "الجزائر", 27.6711, -8.1474, "Africa/Algiers", 37),
        PrayerCity("dz_38", "38 - تيسمسيلت", "الجزائر", 35.6072, 1.8108, "Africa/Algiers", 38),
        PrayerCity("dz_39", "39 - الوادي", "الجزائر", 33.3561, 6.8632, "Africa/Algiers", 39),
        PrayerCity("dz_40", "40 - خنشلة", "الجزائر", 35.4358, 7.1433, "Africa/Algiers", 40),
        PrayerCity("dz_41", "41 - سوق أهراس", "الجزائر", 36.2864, 7.9511, "Africa/Algiers", 41),
        PrayerCity("dz_42", "42 - تيبازة", "الجزائر", 36.5897, 2.4475, "Africa/Algiers", 42),
        PrayerCity("dz_43", "43 - ميلة", "الجزائر", 36.4503, 6.2644, "Africa/Algiers", 43),
        PrayerCity("dz_44", "44 - عين الدفلى", "الجزائر", 36.2641, 1.9679, "Africa/Algiers", 44),
        PrayerCity("dz_45", "45 - النعامة", "الجزائر", 33.2667, -0.3167, "Africa/Algiers", 45),
        PrayerCity("dz_46", "46 - عين تموشنت", "الجزائر", 35.2975, -1.1404, "Africa/Algiers", 46),
        PrayerCity("dz_47", "47 - غرداية", "الجزائر", 32.4909, 3.6735, "Africa/Algiers", 47),
        PrayerCity("dz_48", "48 - غليزان", "الجزائر", 35.7373, 0.5560, "Africa/Algiers", 48),
        PrayerCity("dz_49", "49 - تيميمون", "الجزائر", 29.2639, 0.2306, "Africa/Algiers", 49),
        PrayerCity("dz_50", "50 - برج باجي مختار", "الجزائر", 21.3333, 0.9500, "Africa/Algiers", 50),
        PrayerCity("dz_51", "51 - أولاد جلال", "الجزائر", 34.4167, 5.0667, "Africa/Algiers", 51),
        PrayerCity("dz_52", "52 - بني عباس", "الجزائر", 30.1333, -2.1667, "Africa/Algiers", 52),
        PrayerCity("dz_53", "53 - عين صالح", "الجزائر", 27.1935, 2.4607, "Africa/Algiers", 53),
        PrayerCity("dz_54", "54 - عين قزام", "الجزائر", 19.5686, 5.7694, "Africa/Algiers", 54),
        PrayerCity("dz_55", "55 - تقرت", "الجزائر", 33.1053, 6.0580, "Africa/Algiers", 55),
        PrayerCity("dz_56", "56 - جانت", "الجزائر", 24.5542, 9.4847, "Africa/Algiers", 56),
        PrayerCity("dz_57", "57 - المغير", "الجزائر", 33.9500, 5.9242, "Africa/Algiers", 57),
        PrayerCity("dz_58", "58 - المنيعة", "الجزائر", 30.5833, 2.8833, "Africa/Algiers", 58)
    )

    val worldCities: List<PrayerCity> = listOf(
        PrayerCity("makkah", "مكة المكرمة", "السعودية", 21.4225, 39.8262, "Asia/Riyadh"),
        PrayerCity("madinah", "المدينة المنورة", "السعودية", 24.4672, 39.6112, "Asia/Riyadh"),
        PrayerCity("riyadh", "الرياض", "السعودية", 24.7136, 46.6753, "Asia/Riyadh"),
        PrayerCity("jeddah", "جدة", "السعودية", 21.4858, 39.1925, "Asia/Riyadh"),
        PrayerCity("cairo", "القاهرة", "مصر", 30.0444, 31.2357, "Africa/Cairo"),
        PrayerCity("rabat", "الرباط", "المغرب", 34.0209, -6.8416, "Africa/Casablanca"),
        PrayerCity("casablanca", "الدار البيضاء", "المغرب", 33.5731, -7.5898, "Africa/Casablanca"),
        PrayerCity("tunis", "تونس", "تونس", 36.8065, 10.1815, "Africa/Tunis"),
        PrayerCity("tripoli", "طرابلس", "ليبيا", 32.8872, 13.1913, "Africa/Tripoli"),
        PrayerCity("amman", "عمّان", "الأردن", 31.9454, 35.9284, "Asia/Amman"),
        PrayerCity("jerusalem", "القدس", "فلسطين", 31.7683, 35.2137, "Asia/Jerusalem"),
        PrayerCity("baghdad", "بغداد", "العراق", 33.3152, 44.3661, "Asia/Baghdad"),
        PrayerCity("damascus", "دمشق", "سوريا", 33.5138, 36.2765, "Asia/Damascus"),
        PrayerCity("beirut", "بيروت", "لبنان", 33.8938, 35.5018, "Asia/Beirut"),
        PrayerCity("doha", "الدوحة", "قطر", 25.2854, 51.5310, "Asia/Qatar"),
        PrayerCity("dubai", "دبي", "الإمارات", 25.2048, 55.2708, "Asia/Dubai"),
        PrayerCity("kuwait", "الكويت", "الكويت", 29.3759, 47.9774, "Asia/Kuwait"),
        PrayerCity("muscat", "مسقط", "عُمان", 23.5880, 58.3829, "Asia/Muscat"),
        PrayerCity("istanbul", "إسطنبول", "تركيا", 41.0082, 28.9784, "Europe/Istanbul"),
        PrayerCity("london", "لندن", "بريطانيا", 51.5072, -0.1276, "Europe/London"),
        PrayerCity("paris", "باريس", "فرنسا", 48.8566, 2.3522, "Europe/Paris"),
        PrayerCity("berlin", "برلين", "ألمانيا", 52.5200, 13.4050, "Europe/Berlin"),
        PrayerCity("jakarta", "جاكرتا", "إندونيسيا", -6.2088, 106.8456, "Asia/Jakarta"),
        PrayerCity("kuala_lumpur", "كوالالمبور", "ماليزيا", 3.1390, 101.6869, "Asia/Kuala_Lumpur")
    )

    val allCities: List<PrayerCity> = algerianWilayas + worldCities

    fun findById(id: String): PrayerCity {
        // Legacy mapping from old city ids
        val mapped = when (id) {
            "algiers" -> "dz_16"
            "oran" -> "dz_31"
            "constantine" -> "dz_25"
            else -> id
        }
        return allCities.firstOrNull { it.id == mapped } ?: algerianWilayas.first { it.id == "dz_16" }
    }
}
