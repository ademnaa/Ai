package com.example.data.model

import com.example.data.local.UserProgressData

data class LevelInfo(
    val level: Int,
    val titleArabic: String,
    val minXp: Int,
    val nextLevelXp: Int
)

data class ChallengeItem(
    val id: String,
    val titleArabic: String,
    val descriptionArabic: String,
    val rewardXp: Int,
    val current: Int,
    val target: Int,
    val isClaimed: Boolean
) {
    val isCompleted: Boolean get() = current >= target
    val progressFraction: Float get() = (current.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
}

data class BadgeItem(
    val id: String,
    val titleArabic: String,
    val requirementArabic: String,
    val isUnlocked: Boolean
)

object GamificationCatalog {

    private val levels = listOf(
        LevelInfo(1, "طالب نور", 0, 100),
        LevelInfo(2, "قارئ مثابر", 100, 250),
        LevelInfo(3, "رفيق المصحف", 250, 500),
        LevelInfo(4, "مُتقِن التلاوة", 500, 900),
        LevelInfo(5, "حافظ متميز", 900, 1500),
        LevelInfo(6, "نجم ورتّل", 1500, 2500)
    )

    fun resolveLevel(xp: Int): LevelInfo =
        levels.lastOrNull { xp >= it.minXp } ?: levels.first()

    fun buildChallenges(progress: UserProgressData): List<ChallengeItem> {
        val claimed = progress.claimedChallengeIds
        return listOf(
            ChallengeItem(
                id = "daily_5_ayahs",
                titleArabic = "ورد البداية اليومي",
                descriptionArabic = "اتلُ 5 آيات اليوم بتتبع أو حفظ",
                rewardXp = 30,
                current = progress.dailyAyahsRead.coerceAtMost(5),
                target = 5,
                isClaimed = "daily_5_ayahs" in claimed
            ),
            ChallengeItem(
                id = "complete_fatiha",
                titleArabic = "إتقان الفاتحة",
                descriptionArabic = "أتمم تلاوة سورة الفاتحة كاملةً",
                rewardXp = 40,
                current = if (1 in progress.completedSurahs) 1 else 0,
                target = 1,
                isClaimed = "complete_fatiha" in claimed
            ),
            ChallengeItem(
                id = "quiz_5_correct",
                titleArabic = "تحدي الحافظ",
                descriptionArabic = "أجب بشكل صحيح عن 5 أسئلة في الاختبارات",
                rewardXp = 50,
                current = progress.quizQuestionsCorrect.coerceAtMost(5),
                target = 5,
                isClaimed = "quiz_5_correct" in claimed
            ),
            ChallengeItem(
                id = "fix_3_mistakes",
                titleArabic = "مصحّح الأخطاء",
                descriptionArabic = "راجع وصحّح 3 أخطاء تلاوة أو تشكيل",
                rewardXp = 45,
                current = progress.mistakesFixed.coerceAtMost(3),
                target = 3,
                isClaimed = "fix_3_mistakes" in claimed
            ),
            ChallengeItem(
                id = "read_30_total",
                titleArabic = "تحدي الثلاثين آية",
                descriptionArabic = "اتلُ 30 آية إجمالاً",
                rewardXp = 80,
                current = progress.totalAyahsRead.coerceAtMost(30),
                target = 30,
                isClaimed = "read_30_total" in claimed
            ),
            ChallengeItem(
                id = "streak_3_days",
                titleArabic = "مواظبة 3 أيام",
                descriptionArabic = "حافظ على سلسلة التلاوة 3 أيام متتالية",
                rewardXp = 100,
                current = progress.bestStreak.coerceAtMost(3),
                target = 3,
                isClaimed = "streak_3_days" in claimed
            ),
            ChallengeItem(
                id = "perfect_quiz",
                titleArabic = "العلامة الكاملة",
                descriptionArabic = "احصل على نتيجة كاملة في اختبار قرآني",
                rewardXp = 90,
                current = progress.perfectQuizzes.coerceAtMost(1),
                target = 1,
                isClaimed = "perfect_quiz" in claimed
            ),
            ChallengeItem(
                id = "complete_3_surahs",
                titleArabic = "ختم 3 سور",
                descriptionArabic = "أتمم تلاوة 3 سور مختلفة من المصحف",
                rewardXp = 120,
                current = progress.completedSurahs.size.coerceAtMost(3),
                target = 3,
                isClaimed = "complete_3_surahs" in claimed
            )
        )
    }

    fun buildBadges(progress: UserProgressData): List<BadgeItem> = listOf(
        BadgeItem(
            id = "first_ayah",
            titleArabic = "بداية مباركة",
            requirementArabic = "إتمام أول آية",
            isUnlocked = progress.totalAyahsRead >= 1
        ),
        BadgeItem(
            id = "fatiha_master",
            titleArabic = "وسام الفاتحة",
            requirementArabic = "إتمام سورة الفاتحة",
            isUnlocked = 1 in progress.completedSurahs
        ),
        BadgeItem(
            id = "quiz_star",
            titleArabic = "نجم الاختبار",
            requirementArabic = "نتيجة كاملة في اختبار",
            isUnlocked = progress.perfectQuizzes >= 1
        ),
        BadgeItem(
            id = "streak_badge",
            titleArabic = "فارس المواظبة",
            requirementArabic = "3 أيام تلاوة متتالية",
            isUnlocked = progress.bestStreak >= 3
        ),
        BadgeItem(
            id = "error_fixer",
            titleArabic = "صقر الإتقان",
            requirementArabic = "تصحيح 10 أخطاء",
            isUnlocked = progress.mistakesFixed >= 10
        ),
        BadgeItem(
            id = "century_reader",
            titleArabic = "عشير المصحف",
            requirementArabic = "تلاوة 100 آية",
            isUnlocked = progress.totalAyahsRead >= 100
        ),
        BadgeItem(
            id = "five_surahs",
            titleArabic = "حافظ السور",
            requirementArabic = "إتمام 5 سور كاملة",
            isUnlocked = progress.completedSurahs.size >= 5
        ),
        BadgeItem(
            id = "crown_xp",
            titleArabic = "تاج الرتّل",
            requirementArabic = "جمع 500 نقطة خبرة",
            isUnlocked = progress.xp >= 500
        )
    )
}
