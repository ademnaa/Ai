package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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
    val lastSurahNumber: Int = 1,
    val darkModeOverride: Boolean? = null,
    val fontSizeSp: Float = 28f
)

class ProgressPreferences(private val context: Context) {

    private object Keys {
        val LAST_DATE = stringPreferencesKey("last_active_date")
        val DAILY_AYAHS_READ = intPreferencesKey("daily_ayahs_read")
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val TOTAL_AYAHS_READ = intPreferencesKey("total_ayahs_read")
        val STREAK_DAYS = intPreferencesKey("streak_days")
        val LAST_SURAH = intPreferencesKey("last_surah_number")
        val DARK_MODE_SET = booleanPreferencesKey("dark_mode_set")
        val DARK_MODE_VALUE = booleanPreferencesKey("dark_mode_value")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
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

        UserProgressData(
            dailyAyahsRead = if (isToday) prefs[Keys.DAILY_AYAHS_READ] ?: 0 else 0,
            dailyGoal = prefs[Keys.DAILY_GOAL] ?: 20,
            totalAyahsRead = prefs[Keys.TOTAL_AYAHS_READ] ?: 0,
            streakDays = when {
                isToday || isYesterday -> prefs[Keys.STREAK_DAYS] ?: 0
                else -> 0
            },
            lastSurahNumber = prefs[Keys.LAST_SURAH] ?: 1,
            darkModeOverride = darkOverride,
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 28f).coerceIn(22f, 38f)
        )
    }

    suspend fun recordAyahCompleted() {
        val today = currentDateKey()
        val yesterday = yesterdayDateKey()
        context.recitationDataStore.edit { prefs ->
            val storedDate = prefs[Keys.LAST_DATE]
            val currentStreak = prefs[Keys.STREAK_DAYS] ?: 0
            val newDaily = if (storedDate == today) {
                (prefs[Keys.DAILY_AYAHS_READ] ?: 0) + 1
            } else {
                1
            }
            val newStreak = when {
                storedDate == today -> maxOf(1, currentStreak)
                storedDate == yesterday -> currentStreak + 1
                else -> 1
            }
            prefs[Keys.LAST_DATE] = today
            prefs[Keys.DAILY_AYAHS_READ] = newDaily
            prefs[Keys.TOTAL_AYAHS_READ] = (prefs[Keys.TOTAL_AYAHS_READ] ?: 0) + 1
            prefs[Keys.STREAK_DAYS] = newStreak
        }
    }

    suspend fun setDailyGoal(goal: Int) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.DAILY_GOAL] = goal.coerceIn(5, 200)
        }
    }

    suspend fun setLastSurah(surahNumber: Int) {
        context.recitationDataStore.edit { prefs ->
            prefs[Keys.LAST_SURAH] = surahNumber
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
            prefs[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(22f, 38f)
        }
    }

    private fun currentDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun yesterdayDateKey(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }
}
