package com.example.speech

import com.example.data.model.ErrorCategory
import kotlin.math.min

data class TashkeelSummary(
    val hasFatha: Boolean = false,
    val hasDamma: Boolean = false,
    val hasKasra: Boolean = false,
    val hasSukun: Boolean = false,
    val hasShaddah: Boolean = false,
    val hasTanween: Boolean = false,
    val hasMadd: Boolean = false
) {
    fun describeArabic(): String {
        val tags = mutableListOf<String>()
        if (hasShaddah) tags.add("شدّة")
        if (hasMadd) tags.add("مدّ")
        if (hasTanween) tags.add("تنوين")
        if (hasFatha) tags.add("فتحة")
        if (hasDamma) tags.add("ضمة")
        if (hasKasra) tags.add("كسرة")
        if (hasSukun) tags.add("سكون")
        return if (tags.isEmpty()) "بدون تشكيل خاص" else tags.joinToString(" • ")
    }
}

data class ErrorAnalysis(
    val category: ErrorCategory,
    val explanationArabic: String
)

/**
 * Smart Arabic & Uthmani Quranic text normalizer, phonetic matcher,
 * and multi-category error & tashkeel analyzer.
 */
object ArabicNormalizer {

    private const val DAGGER_ALEF = '\u0670'
    private const val TATWEEL = '\u0640'
    private const val MADDAH_ABOVE = '\u0653'
    private const val SHADDAH = '\u0651'
    private const val SUKUN = '\u0652'
    private const val FATHA = '\u064E'
    private const val DAMMA = '\u064F'
    private const val KASRA = '\u0650'
    private const val FATHATAN = '\u064B'
    private const val DAMMATAN = '\u064C'
    private const val KASRATAN = '\u064D'

    private val DIACRITICS_AND_MARKS = Regex(
        "[\u0610-\u061A\u064B-\u065F\u06D6-\u06DC\u06DF-\u06E4\u06E7-\u06E8\u06EA-\u06ED\u06DD\u06DE\u06E9]"
    )

    private val NON_ARABIC_LETTERS = Regex("[^\u0621-\u063A\u0641-\u064A]")

    // Frequently confused Arabic letter pairs in Quranic recitation
    private val CONFUSABLE_PAIRS = mapOf(
        setOf('ص', 'س') to "حرف الصاد المفخّم والسين المرقّق",
        setOf('ض', 'د') to "حرف الضاد المفخّم والدال المرقّق",
        setOf('ض', 'ظ') to "حرف الضاد والظاء",
        setOf('ط', 'ت') to "حرف الطاء المفخّم والتاء المرقّق",
        setOf('ق', 'ك') to "حرف القاف المفخّم والكاف المرقّق",
        setOf('ذ', 'ز') to "حرف الذال اللثوي والزاي",
        setOf('ذ', 'د') to "حرف الذال اللثوي والدال",
        setOf('ث', 'س') to "حرف الثاء اللثوي والسين",
        setOf('ث', 'ت') to "حرف الثاء اللثوي والتاء",
        setOf('ح', 'ه') to "حرف الحاء الحلقي والهاء",
        setOf('ع', 'ا') to "حرف العين والهمزة/الألف",
        setOf('غ', 'خ') to "حرف الغين والخاء"
    )

    // Common Huroof Muqatta'at spellings from SpeechRecognizer
    private val MUQATTAAT_ALIASES = mapOf(
        "الم" to listOf("الم", "الف لام ميم"),
        "المص" to listOf("المص", "الف لام ميم صاد"),
        "الر" to listOf("الر", "الف لام را"),
        "المر" to listOf("المر", "الف لام ميم را"),
        "كهيعص" to listOf("كهيعص", "كاف ها يا عين صاد"),
        "طه" to listOf("طه", "طا ها"),
        "طسم" to listOf("طسم", "طا سين ميم"),
        "طس" to listOf("طس", "طا سين"),
        "يس" to listOf("يس", "ياسين", "يا سين"),
        "ص" to listOf("ص", "صاد"),
        "حم" to listOf("حم", "حاميم", "حا ميم"),
        "ق" to listOf("ق", "قاف"),
        "ن" to listOf("ن", "نون")
    )

    fun isPureOrnament(token: String): Boolean {
        val stripped = token
            .replace(DIACRITICS_AND_MARKS, "")
            .replace(TATWEEL.toString(), "")
            .replace(DAGGER_ALEF.toString(), "")
            .trim()
        return stripped.none { it in '\u0621'..'\u064A' || it == '\u0671' }
    }

    fun normalize(input: String): String = normalizeInternal(input, expandDaggerAlef = false)

    fun normalizeCandidates(input: String): List<String> {
        val stripped = normalizeInternal(input, expandDaggerAlef = false)
        val expanded = normalizeInternal(input, expandDaggerAlef = true)
        val candidates = LinkedHashSet<String>()
        if (stripped.isNotEmpty()) candidates.add(stripped)
        if (expanded.isNotEmpty()) candidates.add(expanded)

        // Uthmani waw/ya carrying dagger alef (e.g. الصلوة -> الصلاه, الزكوة -> الزكاه)
        if (input.contains("و$DAGGER_ALEF") || input.contains("و$MADDAH_ABOVE$DAGGER_ALEF")) {
            candidates.add(stripped.replace("وه", "اه").replace("و", "ا"))
        }
        if (input.contains("ى$DAGGER_ALEF") || input.contains("ي$DAGGER_ALEF")) {
            candidates.add(
                input.replace(TATWEEL.toString(), "")
                    .replace("ى$DAGGER_ALEF", "ا")
                    .replace("ي$DAGGER_ALEF", "ا")
                    .let { normalizeInternal(it, expandDaggerAlef = false) }
            )
        }
        if (stripped == "لله" || stripped == "الله") {
            candidates.add("لله")
            candidates.add("الله")
        }
        // Silent terminal alef in plural verbs
        if (stripped.length >= 4 && stripped.endsWith("وا")) {
            candidates.add(stripped.dropLast(1))
        }
        // Huroof Muqatta'at
        MUQATTAAT_ALIASES[stripped]?.forEach { alias ->
            val normAlias = normalize(alias)
            if (normAlias.isNotEmpty()) candidates.add(normAlias)
        }
        return candidates.toList()
    }

    private fun normalizeInternal(input: String, expandDaggerAlef: Boolean): String {
        if (input.isBlank()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                TATWEEL -> Unit
                DAGGER_ALEF -> if (expandDaggerAlef) sb.append('ا')
                '\u0622', '\u0623', '\u0625', '\u0671', '\u0672', '\u0673' -> sb.append('ا')
                '\u0649' -> sb.append('ي')
                '\u0629' -> sb.append('ه')
                '\u0624' -> sb.append('و')
                '\u0626' -> sb.append('ي')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
            .replace(DIACRITICS_AND_MARKS, "")
            .replace(NON_ARABIC_LETTERS, "")
    }

    fun extractDiacritics(word: String): TashkeelSummary = TashkeelSummary(
        hasFatha = word.contains(FATHA),
        hasDamma = word.contains(DAMMA),
        hasKasra = word.contains(KASRA),
        hasSukun = word.contains(SUKUN),
        hasShaddah = word.contains(SHADDAH),
        hasTanween = word.contains(FATHATAN) || word.contains(DAMMATAN) || word.contains(KASRATAN),
        hasMadd = word.contains(DAGGER_ALEF) || word.contains(MADDAH_ABOVE)
    )

    fun firstLetterHint(word: String): String {
        val cleaned = word
            .replace(DIACRITICS_AND_MARKS, "")
            .replace(TATWEEL.toString(), "")
            .replace(DAGGER_ALEF.toString(), "")
            .replace('ٱ', 'ا')
        return cleaned.firstOrNull { it in '\u0621'..'\u064A' }?.toString() ?: word.take(1)
    }

    fun tokenizeTranscript(transcript: String): List<String> =
        transcript
            .split(Regex("\\s+"))
            .map { normalize(it) }
            .filter { it.isNotEmpty() }

    fun wordsMatch(spokenNormalized: String, targetCandidates: List<String>): Boolean {
        if (spokenNormalized.isEmpty() || targetCandidates.isEmpty()) return false
        val spokenFolded = foldPhoneticConfusables(spokenNormalized)

        for (candidate in targetCandidates) {
            if (spokenNormalized == candidate) return true
            val candidateFolded = foldPhoneticConfusables(candidate)
            if (spokenFolded == candidateFolded) return true

            val maxLen = maxOf(spokenNormalized.length, candidate.length)
            val dist = levenshtein(spokenFolded, candidateFolded)
            val allowed = when {
                maxLen <= 2 -> 0
                maxLen <= 4 -> if (candidate.startsWith(spokenNormalized.first())) 1 else 0
                maxLen <= 7 -> 1
                else -> 2
            }
            if (dist <= allowed) return true
        }
        return false
    }

    /**
     * Classifies the recitation difference between expected Quranic word and spoken word,
     * including letter substitution diffs, madd/elongation checks, and tashkeel guidance.
     */
    fun analyzeWordDifference(expectedRaw: String, spokenRaw: String): ErrorAnalysis {
        val tashkeel = extractDiacritics(expectedRaw)
        val expectedNorm = normalize(expectedRaw)
        val spokenNorm = normalize(spokenRaw)

        if (spokenNorm.isBlank()) {
            val extraNote = if (tashkeel.hasShaddah || tashkeel.hasMadd) {
                " • انتبه إلى ${tashkeel.describeArabic()}"
            } else ""
            return ErrorAnalysis(
                category = ErrorCategory.SKIPPED,
                explanationArabic = "تم تخطي الكلمة أثناء التلاوة$extraNote"
            )
        }

        // Check madd / elongation letter difference (ا / و / ي / dagger alef)
        val expectedNoMadd = expectedNorm.replace(Regex("[اوي]"), "")
        val spokenNoMadd = spokenNorm.replace(Regex("[اوي]"), "")
        if (expectedNoMadd == spokenNoMadd && expectedNorm != spokenNorm) {
            return ErrorAnalysis(
                category = ErrorCategory.HARAKAH_OR_MADD,
                explanationArabic = "اختلاف في حروف المدّ أو التشكيل — اضبط ${tashkeel.describeArabic()} في «$expectedRaw»"
            )
        }

        // Check letter-by-letter emphatic/interdental substitutions
        val minLen = min(expectedNorm.length, spokenNorm.length)
        for (i in 0 until minLen) {
            val eChar = expectedNorm[i]
            val sChar = spokenNorm[i]
            if (eChar != sChar) {
                val pairDesc = CONFUSABLE_PAIRS[setOf(eChar, sChar)]
                if (pairDesc != null) {
                    return ErrorAnalysis(
                        category = ErrorCategory.LETTER_SUBSTITUTION,
                        explanationArabic = "التبس عليك $pairDesc: الكلمة الصحيحة «$expectedRaw» (${tashkeel.describeArabic()})"
                    )
                }
            }
        }

        // Check if expected word contains rich tashkeel/shaddah/madd and distance is small
        val dist = levenshtein(expectedNorm, spokenNorm)
        if (dist <= 2 && (tashkeel.hasShaddah || tashkeel.hasMadd || tashkeel.hasTanween)) {
            return ErrorAnalysis(
                category = ErrorCategory.HARAKAH_OR_MADD,
                explanationArabic = "انتبه لنطق التشكيل (${tashkeel.describeArabic()}) في كلمة «$expectedRaw»"
            )
        }

        if (dist <= 1) {
            return ErrorAnalysis(
                category = ErrorCategory.NEAR_MISS,
                explanationArabic = "نطق قريب جداً من «$expectedRaw» — راجع مخارج الحروف وتشكيلها: ${tashkeel.describeArabic()}"
            )
        }

        return ErrorAnalysis(
            category = ErrorCategory.LETTER_SUBSTITUTION,
            explanationArabic = "الكلمة المتوقعة «$expectedRaw» وليست «$spokenRaw» (التشكيل: ${tashkeel.describeArabic()})"
        )
    }

    private fun foldPhoneticConfusables(value: String): String {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            sb.append(
                when (ch) {
                    'ة' -> 'ه'
                    'ى' -> 'ي'
                    'ث' -> 'س'
                    'ذ' -> 'ز'
                    'ظ' -> 'ض'
                    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    internal fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)

        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
