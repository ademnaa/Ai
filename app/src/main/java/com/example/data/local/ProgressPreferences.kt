package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PrayerCalcMethod
import com.example.data.model.RecitationViewMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Context.recitationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "wa_rattil_progress"
)

data class UserProgressData(
    val dailyAyahsRead: Int = 0,
    val dailyGoal: Int = 20,
    val totalAyahsRead: Int = 0,
    val streakDays: Int = 0,
    val bestStreak: Int = 0,
    val xp: Int = 0,
    val quizzesCompleted: Int = 0,
    val perfectQuizzes: Int = 0,
    val quizQuestionsCorrect: Int = 0,
    val mistakesFixed: Int = 0,
    val completedSurahs: Set<Int> = emptySet(),
    val claimedChallengeIds: Set<String> = emptySet(),
    val lastSurahNumber: Int = 1,
    val lastMushafPage: Int = 1,
    val viewMode: RecitationViewMode = RecitationViewMode.REAL_MUSHAF,
    val darkModeOverride: Boolean? = null,
    val fontSizeSp: Float = 26f,
    // New comprehensive Islamic app state
    val bookmarkedPages: Set<Int> = emptySet(),
    val readPages: Set<Int> = emptySet(),
    val memorizedJuz: Set<Int> = emptySet(),
    val memorizedSurahs: Set<Int> = emptySet(),
    val memorizedAyahKeys: Set<String> = emptySet(),
    val khatmahCount: Int = 0,
    val tasbihTotal: Int = 0,
    val tasbihCycleCount: Int = 0,
    val tasbihTarget: Int = 33,
    val tasbihDhikrId: String = "subhanallah",
    val prayersCompletedToday: Set<String> = emptySet(),
    val selectedCityId: String = "dz_16",
    val prayerCalcMethodId: String = PrayerCalcMethod.ALGERIA.id,
    // Theme customization
    val themeColorId: String = "emerald",
    val customThemeHue: Float = 168f,
    // Smart notifications
    val prayerNotificationsEnabled: Boolean = true,
    val morningAzkarEnabled: Boolean = true,
    val morningAzkarHour: Int = 7,
    val morningAzkarMinute: Int = 0,
    val eveningAzkarEnabled: Boolean = true,
    val eveningAzkarHour: Int = 18,
    val eveningAzkarMinute: Int = 0,
    val wirdReminderEnabled: Boolean = true,
    val wirdReminderHour: Int = 20,
    val wirdReminderMinute: Int = 30,
    // Audio review & enhanced speech recognition
    val selectedReciterId: String = "husary",
    val speechSensitivityLevel: Int = 1, // 0 = balanced, 1 = tolerant (recommended), 2 = strict
    // Voice accuracy pipeline & study trainer (additive schema v3)
    val schemaVersion: Int = 4,
    val activeDateKeys: Set<String> = emptySet(),
    val voiceCaptureMode: String = "AUTO_CONTINUOUS",
    val voiceNoiseFilterEnabled: Boolean = true,
    val audioPlaybackSpeed: Float = 1.0f,
    val pauseForReciteSeconds: Int = 0,
    // Hybrid recitation engine (additive schema v4 — safe for existing users)
    val engineRoutePreference: String = "AUTO",
    val precisionMode: String = "FLEXIBLE_MEMORIZATION",
    val customQuranAsrUrl: String = ""
)

class ProgressPreferences(private val context: Context) {

    private object Keys {
        val LAST_DATE = stringPreferencesKey("last_active_date")
        val DAILY_AYAHS_READ = intPreferencesKey("daily_ayahs_read")
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val TOTAL_AYAHS_READ = intPreferencesKey("total_ayahs_read")
        val STREAK_DAYS = intPreferencesKey("streak_days")
        val BEST_STREAK = intPreferencesKey("best_streak")
        val XP = intPreferencesKey("xp_points")
        val QUIZZES_COMPLETED = intPreferencesKey("quizzes_completed")
        val PERFECT_QUIZZES = intPreferencesKey("perfect_quizzes")
        val QUIZ_CORRECT = intPreferencesKey("quiz_questions_correct")
        val MISTAKES_FIXED = intPreferencesKey("mistakes_fixed")
        val COMPLETED_SURAHS = stringSetPreferencesKey("completed_surahs")
        val CLAIMED_CHALLENGES = stringSetPreferencesKey("claimed_challenges")
        val LAST_SURAH = intPreferencesKey("last_surah_number")
        val LAST_PAGE = intPreferencesKey("last_mushaf_page")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val DARK_MODE_SET = booleanPreferencesKey("dark_mode_set")
        val DARK_MODE_VALUE = booleanPreferencesKey("dark_mode_value")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val BOOKMARKED_PAGES = stringSetPreferencesKey("bookmarked_pages")
        val READ_PAGES = stringSetPreferencesKey("read_pages")
        val MEMORIZED_JUZ = stringSetPreferencesKey("memorized_juz")
        val MEMORIZED_SURAHS = stringSetPreferencesKey("memorized_surahs")
        val MEMORIZED_AYAH_KEYS = stringSetPreferencesKey("memorized_ayah_keys")
        val KHATMAH_COUNT = intPreferencesKey("khatmah_count")
        val TASBIH_TOTAL = intPreferencesKey("tasbih_total")
        val TASBIH_CYCLE = intPreferencesKey("tasbih_cycle")
        val TASBIH_TARGET = intPreferencesKey("tasbih_target")
        val TASBIH_DHIKR_ID = stringPreferencesKey("tasbih_dhikr_id")
        val PRAYERS_DATE = stringPreferencesKey("prayers_date")
        val PRAYERS_DONE = stringSetPreferencesKey("prayers_done")
        val SELECTED_CITY_ID = stringPreferencesKey("selected_city_id")
        val PRAYER_CALC_METHOD = stringPreferencesKey("prayer_calc_method")
        val THEME_COLOR_ID = stringPreferencesKey("theme_color_id")
        val CUSTOM_THEME_HUE = floatPreferencesKey("custom_theme_hue")
        val PRAYER_NOTIF_ENABLED = booleanPreferencesKey("prayer_notif_enabled")
        val MORNING_AZKAR_ENABLED = booleanPreferencesKey("morning_azkar_enabled")
        val MORNING_AZKAR_HOUR = intPreferencesKey("morning_azkar_hour")
        val MORNING_AZKAR_MIN = intPreferencesKey("morning_azkar_min")
        val EVENING_AZKAR_ENABLED = booleanPreferencesKey("evening_azkar_enabled")
        val EVENING_AZKAR_HOUR = intPreferencesKey("evening_azkar_hour")
        val EVENING_AZKAR_MIN = intPreferencesKey("evening_azkar_min")
        val WIRD_REMINDER_ENABLED = booleanPreferencesKey("wird_reminder_enabled")
        val WIRD_REMINDER_HOUR = intPreferencesKey("wird_reminder_hour")
        val WIRD_REMINDER_MIN = intPreferencesKey("wird_reminder_min")
        val SELECTED_RECITER_ID = stringPreferencesKey("selected_reciter_id")
        val SPEECH_SENSITIVITY = intPreferencesKey("speech_sensitivity")
        // Additive schema v3 keys (safe for existing users)
        val SCHEMA_VERSION = intPreferencesKey("schema_version")
        val ACTIVE_DATE_KEYS = stringSetPreferencesKey("active_date_keys")
        val VOICE_CAPTURE_MODE = stringPreferencesKey("voice_capture_mode")
        val VOICE_NOISE_FILTER = booleanPreferencesKey("voice_noise_filter")
        val AUDIO_SPEED = floatPreferencesKey("audio_speed")
        val PAUSE_FOR_RECITE_SEC = intPreferencesKey("pause_for_recite_sec")
        // Additive schema v4 keys (Hybrid Quranic Engine)
        val ENGINE_ROUTE_PREF = stringPreferencesKey("engine_route_pref")
        val PRECISION_MODE = stringPreferencesKey("precision_mode")
        val CUSTOM_QURAN_ASR_URL = stringPreferencesKey("custom_quran_asr_url")
    }

    val progressFlow: Flow<UserProgressData> = context.recitationDataStore.data.map { prefs ->
        val today = currentDateKey()
        val storedDate = prefs[Keys.LAST_DATE]
        val isToday = storedDate == today
        val isYesterday = storedDate == yesterdayDateKey()

        val darkOverride = if (prefs[Keys.DARK_MODE_SET] == true) {
            prefs[Keys.DARK_MODE_VALUE] ?: false
        } else {
            null
        }
        val activeStreak = if (isToday || isYesterday) prefs[Keys.STREAK_DAYS] ?: 0 else 0
        val modeName = prefs[Keys.VIEW_MODE]
        val viewMode = runCatching {
            if (modeName != null) RecitationViewMode.valueOf(modeName) else RecitationViewMode.REAL_MUSHAF
        }.getOrDefault(RecitationViewMode.REAL_MUSHAF)

        val prayersDoneToday = if (prefs[Keys.PRAYERS_DATE] == today) {
            prefs[Keys.PRAYERS_DONE].orEmpty()
        } else {
            emptySet()
        }

        UserProgressData(
            dailyAyahsRead = if (isToday) prefs[Keys.DAILY_AYAHS_READ] ?: 0 else 0,
            dailyGoal = prefs[Keys.DAILY_GOAL] ?: 20,
            totalAyahsRead = prefs[Keys.TOTAL_AYAHS_READ] ?: 0,
            streakDays = activeStreak,
            bestStreak = maxOf(activeStreak, prefs[Keys.BEST_STREAK] ?: 0),
            xp = prefs[Keys.XP] ?: 0,
            quizzesCompleted = prefs[Keys.QUIZZES_COMPLETED] ?: 0,
            perfectQuizzes = prefs[Keys.PERFECT_QUIZZES] ?: 0,
            quizQuestionsCorrect = prefs[Keys.QUIZ_CORRECT] ?: 0,
            mistakesFixed = prefs[Keys.MISTAKES_FIXED] ?: 0,
            completedSurahs = prefs[Keys.COMPLETED_SURAHS].toIntSet(),
            claimedChallengeIds = prefs[Keys.CLAIMED_CHALLENGES].orEmpty(),
            lastSurahNumber = prefs[Keys.LAST_SURAH] ?: 1,
            lastMushafPage = (prefs[Keys.LAST_PAGE] ?: 1).coerceIn(1, 604),
            viewMode = viewMode,
            darkModeOverride = darkOverride,
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 26f).coerceIn(20f, 38f),
            bookmarkedPages = prefs[Keys.BOOKMARKED_PAGES].toIntSet(),
            readPages = prefs[Keys.READ_PAGES].toIntSet(),
            memorizedJuz = prefs[Keys.MEMORIZED_JUZ].toIntSet(),
            memorizedSurahs = prefs[Keys.MEMORIZED_SURAHS].toIntSet(),
            memorizedAyahKeys = prefs[Keys.MEMORIZED_AYAH_KEYS].orEmpty(),
            khatmahCount = prefs[Keys.KHATMAH_COUNT] ?: 0,
            tasbihTotal = prefs[Keys.TASBIH_TOTAL] ?: 0,
            tasbihCycleCount = prefs[Keys.TASBIH_CYCLE] ?: 0,
            tasbihTarget = prefs[Keys.TASBIH_TARGET] ?: 33,
            tasbihDhikrId = prefs[Keys.TASBIH_DHIKR_ID] ?: "subhanallah",
            prayersCompletedToday = prayersDoneToday,
            selectedCityId = prefs[Keys.SELECTED_CITY_ID] ?: "dz_16",
            prayerCalcMethodId = prefs[Keys.PRAYER_CALC_METHOD] ?: PrayerCalcMethod.ALGERIA.id,
            themeColorId = prefs[Keys.THEME_COLOR_ID] ?: "emerald",
            customThemeHue = prefs[Keys.CUSTOM_THEME_HUE] ?: 168f,
            prayerNotificationsEnabled = prefs[Keys.PRAYER_NOTIF_ENABLED] ?: true,
            morningAzkarEnabled = prefs[Keys.MORNING_AZKAR_ENABLED] ?: true,
            morningAzkarHour = prefs[Keys.MORNING_AZKAR_HOUR] ?: 7,
            morningAzkarMinute = prefs[Keys.MORNING_AZKAR_MIN] ?: 0,
            eveningAzkarEnabled = prefs[Keys.EVENING_AZKAR_ENABLED] ?: true,
            eveningAzkarHour = prefs[Keys.EVENING_AZKAR_HOUR] ?: 18,
            eveningAzkarMinute = prefs[Keys.EVENING_AZKAR_MIN] ?: 0,
            wirdReminderEnabled = prefs[Keys.WIRD_REMINDER_ENABLED] ?: true,
            wirdReminderHour = prefs[Keys.WIRD_REMINDER_HOUR] ?: 20,
            wirdReminderMinute = prefs[Keys.WIRD_REMINDER_MIN] ?: 30,
            selectedReciterId = prefs[Keys.SELECTED_RECITER_ID] ?: "husary",
            speechSensitivityLevel = prefs[Keys.SPEECH_SENSITIVITY] ?: 1,
            schemaVersion = maxOf(4, prefs[Keys.SCHEMA_VERSION] ?: 4),
            activeDateKeys = prefs[Keys.ACTIVE_DATE_KEYS].orEmpty().ifEmpty {
                // Non-destructive fallback: show last active date if already recorded before v3
                prefs[Keys.LAST_DATE]?.let { setOf(it) }.orEmpty()
            },
            voiceCaptureMode = prefs[Keys.VOICE_CAPTURE_MODE] ?: "AUTO_CONTINUOUS",
            voiceNoiseFilterEnabled = prefs[Keys.VOICE_NOISE_FILTER] ?: true,
            audioPlaybackSpeed = (prefs[Keys.AUDIO_SPEED] ?: 1.0f).coerceIn(0.75f, 1.5f),
            pauseForReciteSeconds = (prefs[Keys.PAUSE_FOR_RECITE_SEC] ?: 0).coerceIn(0, 20),
            engineRoutePreference = prefs[Keys.ENGINE_ROUTE_PREF] ?: "AUTO",
            precisionMode = prefs[Keys.PRECISION_MODE] ?: "FLEXIBLE_MEMORIZATION",
            customQuranAsrUrl = prefs[Keys.CUSTOM_QURAN_ASR_URL].orEmpty()
        )
    }

    suspend fun recordAyahCompleted(
        surahNumber: Int? = null,
        ayahNumber: Int? = null,
        xpBonus: Int = 5
    ) {
        val today = currentDateKey()
        val yesterday = yesterdayDateKey()
        context.recitationDataStore.edit { prefs ->
            val storedDate = prefs[Keys.LAST_DATE]
            val currentStreak = prefs[Keys.STREAK_DAYS] ?: 0
            val newDaily = if (storedDate == today) (prefs[Keys.DAILY_AYAHS_READ] ?: 0) + 1 else 1
            val newStreak = when {
                storedDate == today -> maxOf(1, currentStreak)
                storedDate == yesterday -> currentStreak + 1
                else -> 1
            }
            prefs[Keys.LAST_DATE] = today
            prefs[Keys.SCHEMA_VERSION] = 4
            val activeDates = prefs[Keys.ACTIVE_DATE_KEYS].orEmpty().toMutableSet()
            activeDates.add(today)
            prefs[Keys.ACTIVE_DATE_KEYS] = activeDates.sorted().takeLast(120).toSet()
            prefs[Keys.DAILY_AYAHS_READ] = newDaily
            prefs[Keys.TOTAL_AYAHS_READ] = (prefs[Keys.TOTAL_AYAHS_READ] ?: 0) + 1
            prefs[Keys.STREAK_DAYS] = newStreak
            prefs[Keys.BEST_STREAK] = maxOf(newStreak, prefs[Keys.BEST_STREAK] ?: 0)
            prefs[Keys.XP] = (prefs[Keys.XP] ?: 0) + xpBonus
            if (surahNumber != null && ayahNumber != null) {
                val memorized = prefs[Keys.MEMORIZED_AYAH_KEYS].orEmpty().toMutableSet()
                memorized.add("$surahNumber:$ayahNumber")
                prefs[Keys.MEMORIZED_AYAH_KEYS] = memorized
            }
        }
    }

    suspend fun recordSurahCompleted(surahNumber: Int) {
        context.recitationDataStore.edit { prefs ->
            val existing = prefs[Keys.COMPLETED_SURAHS].orEmpty().toMutableSet()
            val added = existing.add(surahNumber.toString())
            prefs[Keys.COMPLETED_SURAHS] = existing
            if (added) {
                prefs[Keys.XP] = (prefs[Keys.XP] ?: 0) + 25
            }
        }
    }

    suspend fun recordQuizFinished(correctCount: Int, totalCount: Int) {
        context.recitationDataStore.edit { prefs ->
            val isPerfect = totalCount > 0 && correctCount == totalCount
            val earnedXp = (correctCount * 10) + if (isPerfect) 25 else 0
            prefs[Keys.QUIZZES_COMPLETED] = (prefs[Keys.QUIZZES_COMPLETED] ?: 0) + 1
            prefs[Keys.QUIZ_CORRECT] = (prefs[Keys.QUIZ_CORRECT] ?: 0) + correctCount
            if (isPerfect) {
                prefs[Keys.PERFECT_QUIZZES] = (prefs[Keys.PERFECT_QUIZZES] ?: 0) + 1
            }
            prefs[Keys.XP] = (prefs[Keys.XP] ?: 0) + earnedXp
        }
    }

    suspend fun recordMistakeFixed() {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.MISTAKES_FIXED] = (prefs[Keys.MISTAKES_FIXED] ?: 0) + 1
            prefs[Keys.XP] = (prefs[Keys.XP] ?: 0) + 5
        }
    }

    suspend fun claimChallenge(challengeId: String, rewardXp: Int) {
        context.recitationDataStore.edit { prefs ->
            val claimed = prefs[Keys.CLAIMED_CHALLENGES].orEmpty().toMutableSet()
            if (claimed.add(challengeId)) {
                prefs[Keys.CLAIMED_CHALLENGES] = claimed
                prefs[Keys.XP] = (prefs[Keys.XP] ?: 0) + rewardXp
            }
        }
    }

    suspend fun toggleBookmarkPage(page: Int) {
        val safe = page.coerceIn(1, 604).toString()
        context.recitationDataStore.edit { prefs ->
            val set = prefs[Keys.BOOKMARKED_PAGES].orEmpty().toMutableSet()
            if (!set.add(safe)) set.remove(safe)
            prefs[Keys.BOOKMARKED_PAGES] = set
        }
    }

    suspend fun toggleReadPage(page: Int) {
        val safe = page.coerceIn(1, 604).toString()
        context.recitationDataStore.edit { prefs ->
            val set = prefs[Keys.READ_PAGES].orEmpty().toMutableSet()
            if (set.add(safe)) {
                prefs[Keys.XP] = (prefs[Keys.XP] ?: 0) + 3
                val activeDates = prefs[Keys.ACTIVE_DATE_KEYS].orEmpty().toMutableSet()
                activeDates.add(currentDateKey())
                prefs[Keys.ACTIVE_DATE_KEYS] = activeDates.sorted().takeLast(120).toSet()
                if (set.size >= 604) {
                    prefs[Keys.KHATMAH_COUNT] = (prefs[Keys.KHATMAH_COUNT] ?: 0) + 1
                    set.clear()
                }
            } else {
                set.remove(safe)
            }
            prefs[Keys.READ_PAGES] = set
        }
    }

    suspend fun toggleMemorizedJuz(juz: Int) {
        val safe = juz.coerceIn(1, 30).toString()
        context.recitationDataStore.edit { prefs ->
            val set = prefs[Keys.MEMORIZED_JUZ].orEmpty().toMutableSet()
            if (set.add(safe)) {
                prefs[Keys.XP] = (prefs[Keys.XP] ?: 0) + 50
            } else {
                set.remove(safe)
            }
            prefs[Keys.MEMORIZED_JUZ] = set
        }
    }

    suspend fun toggleMemorizedSurah(surahNumber: Int) {
        val safe = surahNumber.coerceIn(1, 114).toString()
        context.recitationDataStore.edit { prefs ->
            val set = prefs[Keys.MEMORIZED_SURAHS].orEmpty().toMutableSet()
            if (!set.add(safe)) {
                set.remove(safe)
            }
            prefs[Keys.MEMORIZED_SURAHS] = set
        }
    }

    suspend fun incrementKhatmahCount() {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.KHATMAH_COUNT] = (prefs[Keys.KHATMAH_COUNT] ?: 0) + 1
            prefs[Keys.READ_PAGES] = emptySet()
            prefs[Keys.XP] = (prefs[Keys.XP] ?: 0) + 150
        }
    }

    suspend fun incrementTasbih() {
        context.recitationDataStore.edit { prefs ->
            val target = prefs[Keys.TASBIH_TARGET] ?: 33
            val nextCycle = (prefs[Keys.TASBIH_CYCLE] ?: 0) + 1
            prefs[Keys.TASBIH_CYCLE] = if (target > 0 && nextCycle > target) 1 else nextCycle
            prefs[Keys.TASBIH_TOTAL] = (prefs[Keys.TASBIH_TOTAL] ?: 0) + 1
        }
    }

    suspend fun resetTasbihCycle() {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.TASBIH_CYCLE] = 0
        }
    }

    suspend fun setTasbihPreset(dhikrId: String) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.TASBIH_DHIKR_ID] = dhikrId
            prefs[Keys.TASBIH_CYCLE] = 0
        }
    }

    suspend fun setTasbihTarget(target: Int) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.TASBIH_TARGET] = target
            prefs[Keys.TASBIH_CYCLE] = 0
        }
    }

    suspend fun togglePrayerDone(prayerId: String) {
        val today = currentDateKey()
        context.recitationDataStore.edit { prefs ->
            val existing = if (prefs[Keys.PRAYERS_DATE] == today) {
                prefs[Keys.PRAYERS_DONE].orEmpty().toMutableSet()
            } else {
                mutableSetOf()
            }
            if (!existing.add(prayerId)) existing.remove(prayerId)
            prefs[Keys.PRAYERS_DATE] = today
            prefs[Keys.PRAYERS_DONE] = existing
        }
    }

    suspend fun setSelectedCity(cityId: String) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.SELECTED_CITY_ID] = cityId
        }
    }

    suspend fun setPrayerCalcMethod(methodId: String) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.PRAYER_CALC_METHOD] = methodId
        }
    }

    suspend fun setThemeColor(themeColorId: String, customHue: Float? = null) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.THEME_COLOR_ID] = themeColorId
            if (customHue != null) {
                prefs[Keys.CUSTOM_THEME_HUE] = ((customHue % 360f) + 360f) % 360f
            }
        }
    }

    suspend fun setPrayerNotificationsEnabled(enabled: Boolean) {
        context.recitationDataStore.edit { it[Keys.PRAYER_NOTIF_ENABLED] = enabled }
    }

    suspend fun setMorningAzkarReminder(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.MORNING_AZKAR_ENABLED] = enabled
            if (hour != null) prefs[Keys.MORNING_AZKAR_HOUR] = hour.coerceIn(0, 23)
            if (minute != null) prefs[Keys.MORNING_AZKAR_MIN] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setEveningAzkarReminder(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.EVENING_AZKAR_ENABLED] = enabled
            if (hour != null) prefs[Keys.EVENING_AZKAR_HOUR] = hour.coerceIn(0, 23)
            if (minute != null) prefs[Keys.EVENING_AZKAR_MIN] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setWirdReminder(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.WIRD_REMINDER_ENABLED] = enabled
            if (hour != null) prefs[Keys.WIRD_REMINDER_HOUR] = hour.coerceIn(0, 23)
            if (minute != null) prefs[Keys.WIRD_REMINDER_MIN] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setSelectedReciter(reciterId: String) {
        context.recitationDataStore.edit { it[Keys.SELECTED_RECITER_ID] = reciterId }
    }

    suspend fun setSpeechSensitivity(level: Int) {
        context.recitationDataStore.edit { it[Keys.SPEECH_SENSITIVITY] = level.coerceIn(0, 2) }
    }

    suspend fun setVoiceCaptureMode(mode: String) {
        context.recitationDataStore.edit { it[Keys.VOICE_CAPTURE_MODE] = mode }
    }

    suspend fun setVoiceNoiseFilterEnabled(enabled: Boolean) {
        context.recitationDataStore.edit { it[Keys.VOICE_NOISE_FILTER] = enabled }
    }

    suspend fun setAudioPlaybackSpeed(speed: Float) {
        context.recitationDataStore.edit { it[Keys.AUDIO_SPEED] = speed.coerceIn(0.75f, 1.5f) }
    }

    suspend fun setPauseForReciteSeconds(seconds: Int) {
        context.recitationDataStore.edit { it[Keys.PAUSE_FOR_RECITE_SEC] = seconds.coerceIn(0, 20) }
    }

    suspend fun setEngineRoutePreference(preference: String) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.SCHEMA_VERSION] = 4
            prefs[Keys.ENGINE_ROUTE_PREF] = preference
        }
    }

    suspend fun setPrecisionMode(mode: String) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.SCHEMA_VERSION] = 4
            prefs[Keys.PRECISION_MODE] = mode
        }
    }

    suspend fun setCustomQuranAsrUrl(url: String) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.SCHEMA_VERSION] = 4
            prefs[Keys.CUSTOM_QURAN_ASR_URL] = url.trim()
        }
    }

    suspend fun setDailyGoal(goal: Int) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.DAILY_GOAL] = goal.coerceIn(5, 200)
        }
    }

    suspend fun setLastSurah(surahNumber: Int) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.LAST_SURAH] = surahNumber.coerceIn(1, 114)
        }
    }

    suspend fun setLastMushafPage(page: Int) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.LAST_PAGE] = page.coerceIn(1, 604)
        }
    }

    suspend fun setViewMode(mode: RecitationViewMode) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.VIEW_MODE] = mode.name
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.DARK_MODE_SET] = true
            prefs[Keys.DARK_MODE_VALUE] = enabled
        }
    }

    suspend fun setFontSize(sizeSp: Float) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(20f, 38f)
        }
    }

    suspend fun exportBackupJson(): String {
        val data = progressFlow.first()
        return JSONObject().apply {
            put("app", "WaRattil")
            put("version", 4)
            put("exportedAt", System.currentTimeMillis())
            put("dailyGoal", data.dailyGoal)
            put("totalAyahsRead", data.totalAyahsRead)
            put("bestStreak", data.bestStreak)
            put("xp", data.xp)
            put("quizzesCompleted", data.quizzesCompleted)
            put("perfectQuizzes", data.perfectQuizzes)
            put("quizQuestionsCorrect", data.quizQuestionsCorrect)
            put("mistakesFixed", data.mistakesFixed)
            put("lastSurahNumber", data.lastSurahNumber)
            put("lastMushafPage", data.lastMushafPage)
            put("khatmahCount", data.khatmahCount)
            put("tasbihTotal", data.tasbihTotal)
            put("completedSurahs", JSONArray(data.completedSurahs.sorted()))
            put("claimedChallengeIds", JSONArray(data.claimedChallengeIds.sorted()))
            put("bookmarkedPages", JSONArray(data.bookmarkedPages.sorted()))
            put("readPages", JSONArray(data.readPages.sorted()))
            put("memorizedJuz", JSONArray(data.memorizedJuz.sorted()))
            put("memorizedSurahs", JSONArray(data.memorizedSurahs.sorted()))
            put("memorizedAyahKeys", JSONArray(data.memorizedAyahKeys.sorted()))
            put("selectedCityId", data.selectedCityId)
            put("prayerCalcMethodId", data.prayerCalcMethodId)
            put("themeColorId", data.themeColorId)
            put("customThemeHue", data.customThemeHue.toDouble())
            put("selectedReciterId", data.selectedReciterId)
            put("activeDateKeys", JSONArray(data.activeDateKeys.sorted()))
            put("voiceCaptureMode", data.voiceCaptureMode)
            put("voiceNoiseFilterEnabled", data.voiceNoiseFilterEnabled)
            put("audioPlaybackSpeed", data.audioPlaybackSpeed.toDouble())
            put("pauseForReciteSeconds", data.pauseForReciteSeconds)
            put("engineRoutePreference", data.engineRoutePreference)
            put("precisionMode", data.precisionMode)
            put("customQuranAsrUrl", data.customQuranAsrUrl)
        }.toString(2)
    }

    suspend fun importBackupJson(jsonString: String): Result<Unit> = runCatching {
        val root = JSONObject(jsonString)
        require(root.optString("app") == "WaRattil") { "Invalid backup file" }
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.DAILY_GOAL] = root.optInt("dailyGoal", 20).coerceIn(5, 200)
            prefs[Keys.TOTAL_AYAHS_READ] = root.optInt("totalAyahsRead", 0).coerceAtLeast(0)
            prefs[Keys.BEST_STREAK] = root.optInt("bestStreak", 0).coerceAtLeast(0)
            prefs[Keys.XP] = root.optInt("xp", 0).coerceAtLeast(0)
            prefs[Keys.QUIZZES_COMPLETED] = root.optInt("quizzesCompleted", 0).coerceAtLeast(0)
            prefs[Keys.PERFECT_QUIZZES] = root.optInt("perfectQuizzes", 0).coerceAtLeast(0)
            prefs[Keys.QUIZ_CORRECT] = root.optInt("quizQuestionsCorrect", 0).coerceAtLeast(0)
            prefs[Keys.MISTAKES_FIXED] = root.optInt("mistakesFixed", 0).coerceAtLeast(0)
            prefs[Keys.LAST_SURAH] = root.optInt("lastSurahNumber", 1).coerceIn(1, 114)
            prefs[Keys.LAST_PAGE] = root.optInt("lastMushafPage", 1).coerceIn(1, 604)
            prefs[Keys.KHATMAH_COUNT] = root.optInt("khatmahCount", 0).coerceAtLeast(0)
            prefs[Keys.TASBIH_TOTAL] = root.optInt("tasbihTotal", 0).coerceAtLeast(0)
            prefs[Keys.COMPLETED_SURAHS] = root.optJSONArray("completedSurahs").toStringSet()
            prefs[Keys.CLAIMED_CHALLENGES] = root.optJSONArray("claimedChallengeIds").toStringSet()
            prefs[Keys.BOOKMARKED_PAGES] = root.optJSONArray("bookmarkedPages").toStringSet()
            prefs[Keys.READ_PAGES] = root.optJSONArray("readPages").toStringSet()
            prefs[Keys.MEMORIZED_JUZ] = root.optJSONArray("memorizedJuz").toStringSet()
            prefs[Keys.MEMORIZED_SURAHS] = root.optJSONArray("memorizedSurahs").toStringSet()
            prefs[Keys.MEMORIZED_AYAH_KEYS] = root.optJSONArray("memorizedAyahKeys").toStringSet()
            root.optString("selectedCityId").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.SELECTED_CITY_ID] = it
            }
            root.optString("prayerCalcMethodId").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.PRAYER_CALC_METHOD] = it
            }
            root.optString("themeColorId").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.THEME_COLOR_ID] = it
            }
            if (root.has("customThemeHue")) {
                prefs[Keys.CUSTOM_THEME_HUE] = root.optDouble("customThemeHue", 168.0).toFloat()
            }
            root.optString("selectedReciterId").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.SELECTED_RECITER_ID] = it
            }
            root.optJSONArray("activeDateKeys")?.toStringSet()?.takeIf { it.isNotEmpty() }?.let {
                prefs[Keys.ACTIVE_DATE_KEYS] = it
            }
            root.optString("voiceCaptureMode").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.VOICE_CAPTURE_MODE] = it
            }
            if (root.has("voiceNoiseFilterEnabled")) {
                prefs[Keys.VOICE_NOISE_FILTER] = root.optBoolean("voiceNoiseFilterEnabled", true)
            }
            if (root.has("audioPlaybackSpeed")) {
                prefs[Keys.AUDIO_SPEED] = root.optDouble("audioPlaybackSpeed", 1.0).toFloat().coerceIn(0.75f, 1.5f)
            }
            if (root.has("pauseForReciteSeconds")) {
                prefs[Keys.PAUSE_FOR_RECITE_SEC] = root.optInt("pauseForReciteSeconds", 0).coerceIn(0, 20)
            }
            root.optString("engineRoutePreference").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.ENGINE_ROUTE_PREF] = it
            }
            root.optString("precisionMode").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.PRECISION_MODE] = it
            }
            if (root.has("customQuranAsrUrl")) {
                prefs[Keys.CUSTOM_QURAN_ASR_URL] = root.optString("customQuranAsrUrl", "").trim()
            }
            prefs[Keys.SCHEMA_VERSION] = 4
        }
    }

    private fun Set<String>?.toIntSet(): Set<Int> =
        this.orEmpty().mapNotNull { it.toIntOrNull() }.toSet()

    private fun JSONArray?.toStringSet(): Set<String> {
        if (this == null) return emptySet()
        return (0 until length()).mapNotNull { idx ->
            opt(idx)?.toString()?.takeIf { it.isNotBlank() }
        }.toSet()
    }

    private fun currentDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun yesterdayDateKey(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }
}
