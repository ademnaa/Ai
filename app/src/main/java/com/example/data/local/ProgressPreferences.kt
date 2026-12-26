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
import com.example.data.model.RecitationViewMode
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
    val viewMode: RecitationViewMode = RecitationViewMode.MUSHAF,
    val darkModeOverride: Boolean? = null,
    val fontSizeSp: Float = 26f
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
            if (modeName != null) RecitationViewMode.valueOf(modeName) else RecitationViewMode.MUSHAF
        }.getOrDefault(RecitationViewMode.MUSHAF)

        val completedSurahs = prefs[Keys.COMPLETED_SURAHS]
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()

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
            completedSurahs = completedSurahs,
            claimedChallengeIds = prefs[Keys.CLAIMED_CHALLENGES].orEmpty(),
            lastSurahNumber = prefs[Keys.LAST_SURAH] ?: 1,
            lastMushafPage = (prefs[Keys.LAST_PAGE] ?: 1).coerceIn(1, 604),
            viewMode = viewMode,
            darkModeOverride = darkOverride,
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 26f).coerceIn(20f, 38f)
        )
    }

    suspend fun recordAyahCompleted(xpBonus: Int = 5) {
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
            prefs[Keys.DAILY_AYAHS_READ] = newDaily
            prefs[Keys.TOTAL_AYAHS_READ] = (prefs[Keys.TOTAL_AYAHS_READ] ?: 0) + 1
            prefs[Keys.STREAK_DAYS] = newStreak
            prefs[Keys.BEST_STREAK] = maxOf(newStreak, prefs[Keys.BEST_STREAK] ?: 0)
            prefs[Keys.XP] = (prefs[Keys.XP] ?: 0) + xpBonus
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

    private fun currentDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun yesterdayDateKey(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }
}
