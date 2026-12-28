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
 * High-accuracy Arabic & Uthmani Quranic text normalizer designed for Android SpeechRecognizer.
 * Handles Uthmani dagger alef, silent waw/ya, Quranic spelling variants, Huroof Muqatta'at,
 * and common emphatic/interdental ASR confusions without triggering false errors.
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

    // All tashkeel, tanween, Quranic stop/pause signs, small high letters, sukun & shaddah
    private val DIACRITICS_AND_MARKS = Regex(
        "[\u0610-\u061A\u064B-\u065F\u06D6-\u06ED\u06DD\u06DE\u06E9\u08D3-\u08FF]"
    )

    private val NON_ARABIC_LETTERS = Regex("[^\u0621-\u063A\u0641-\u064A]")

    // Well-known Uthmani vs standard modern Arabic spelling equivalents
    private val QURANIC_ASR_EQUIVALENTS = mapOf(
        "الرحمن" to listOf("الرحمان", "رحمن", "رحمان"),
        "السموات" to listOf("السماوات"),
        "سماوات" to listOf("سموات"),
        "ابرهيم" to listOf("ابراهيم"),
        "اسمعيل" to listOf("اسماعيل"),
        "اسحق" to listOf("اسحاق"),
        "سليمن" to listOf("سليمان"),
        "هرون" to listOf("هارون"),
        "الصلوه" to listOf("الصلاه", "صلاه", "صلوه"),
        "الزكوه" to listOf("الزكاه", "زكاه", "زكوه"),
        "الحيوه" to listOf("الحياه", "حياه", "حيوه"),
        "الغدوه" to listOf("الغداه"),
        "مشكوه" to listOf("مشكاه"),
        "اوليك" to listOf("اولئك", "اولائك"),
        "هولا" to listOf("هؤلاء", "هؤلا"),
        "هذا" to listOf("هاذا"),
        "هذه" to listOf("هاذه"),
        "ذلك" to listOf("ذالك"),
        "اولئك" to listOf("اوليك", "اولائك"),
        "لكن" to listOf("لاكن"),
        "لكنه" to listOf("لاكنه"),
        "اله" to listOf("الاه"),
        "الله" to listOf("الله"),
        "لله" to listOf("لله"),
        "يايها" to listOf("ياايها"),
        "ياايها" to listOf("يايها"),
        "هاانتم" to listOf("هانتم", "هاانتم"),
        "اتيك" to listOf("اتاك", "اتايك"),
        "راي" to listOf("راا", "راي"),
        "جاء" to listOf("جا", "جاء"),
        "شاي" to listOf("شي", "شئ"),
        "تصل" to listOf("تصلي", "تصلا"),
        "تسق" to listOf("تسقي", "تسقا"),
        "ان" to listOf("ان"),
        "عالمين" to listOf("علمين"),
        "العالمين" to listOf("العلمين"),
        "مالك" to listOf("مالك"),
        "الصراط" to listOf("الصراط", "صراط"),
        "صراط" to listOf("صراط", "الصراط"),
        "الم" to listOf("الفلامميم", "الم"),
        "المص" to listOf("الفلامميمصاد"),
        "الر" to listOf("الفلامرا"),
        "المر" to listOf("الفلامميمرا"),
        "كهيعص" to listOf("كافهايعينصاد"),
        "طه" to listOf("طاها", "طه"),
        "طسم" to listOf("طاسينميم"),
        "طس" to listOf("طاسين"),
        "يس" to listOf("ياسين", "يس"),
        "ص" to listOf("صاد", "ص"),
        "حم" to listOf("حاميم", "حم"),
        "ق" to listOf("قاف", "ق"),
        "ن" to listOf("نون", "ن")
    )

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

        // Uthmani waw/ya carrying dagger alef (الصلوة -> الصلاه, أتىٰك -> اتاك, تصلىٰ -> تصلي/تصلا)
        if (input.contains("و$DAGGER_ALEF") || input.contains("و$MADDAH_ABOVE$DAGGER_ALEF")) {
            // Only the waw that actually carries the dagger alef, never every waw in the word
            candidates.add(normalize(input.replace("و$MADDAH_ABOVE$DAGGER_ALEF", "ا").replace("و$DAGGER_ALEF", "ا")))
        }
        if (input.contains("ى$DAGGER_ALEF") || input.contains("ي$DAGGER_ALEF")) {
            val replaced = input.replace(TATWEEL.toString(), "")
                .replace("ى$DAGGER_ALEF", "ا")
                .replace("ي$DAGGER_ALEF", "ا")
            val normReplaced = normalizeInternal(replaced, expandDaggerAlef = false)
            if (normReplaced.isNotEmpty()) candidates.add(normReplaced)
            // Also keep final ya variant
            candidates.add(normReplaced.replace(Regex("ا$"), "ي"))
        }
        // Final alef maqsura spoken as alef or ya
        // (only a written ى, never a real ya such as «في»)
        if (input.contains('\u0649') && stripped.endsWith('ي') && stripped.length >= 3) {
            candidates.add(stripped.dropLast(1) + 'ا')
        }
        // Uthmani single-lam spelling: ٱلَّيْلِ is transcribed by ASR as «الليل»
        if (stripped.contains("اليل")) {
            candidates.add(stripped.replace("اليل", "الليل"))
        }
        // Silent terminal alef in plural verbs (آمنوا -> امنو)
        if (stripped.length >= 4 && stripped.endsWith("وا")) {
            candidates.add(stripped.dropLast(1))
        }
        // Terminal tanween fath occasionally emitted as extra alef
        if (input.contains(FATHATAN) && stripped.length >= 3) {
            candidates.add(stripped.trimEnd('ا'))
            candidates.add("${stripped.trimEnd('ا')}ا")
        }
        // Lookup known Quranic / ASR variants
        val seedList = candidates.toList()
        for (s in seedList) {
            QURANIC_ASR_EQUIVALENTS[s]?.forEach { eq ->
                val normEq = normalize(eq)
                if (normEq.isNotEmpty()) candidates.add(normEq)
            }
        }
        // Also support matching without standalone hamza 'ء'
        seedList.forEach { s ->
            val noHamza = s.replace("ء", "")
            if (noHamza.isNotEmpty()) candidates.add(noHamza)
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

    private val AYAH_NUMBER_MARKERS = Regex("[\uFD3E\uFD3F\u06DD\u0660-\u06690-9]+")

    fun tokenizeTranscript(transcript: String): List<String> =
        transcript
            .replace(AYAH_NUMBER_MARKERS, " ")
            .split(Regex("\\s+"))
            .map { normalize(it) }
            .filter { it.isNotEmpty() && !isPureOrnament(it) }

    /**
     * Checks if a spoken Arabic token matches a target Quranic word.
     *
     * strictnessLevel:
     * - 2 (strict): exact orthographic & Uthmani variants only; catches every letter/madd error.
     * - 0 (balanced, recommended): exact for short/medium words; rejects confusable consonant swaps.
     * - 1 (flexible pauses/madd): still catches distinct consonants & short-word errors, slightly
     *   more tolerant only on longer (5+ letter) non-confusable words.
     */
    fun wordsMatch(
        spokenNormalized: String,
        targetCandidates: List<String>,
        strictnessLevel: Int = 0
    ): Boolean {
        if (spokenNormalized.isEmpty() || targetCandidates.isEmpty()) return false
        val spokenOrtho = foldOrthographicOnly(spokenNormalized)
        val spokenNoHamza = spokenOrtho.replace("ء", "")

        for (candidate in targetCandidates) {
            val candOrtho = foldOrthographicOnly(candidate)
            val candNoHamza = candOrtho.replace("ء", "")
            if (spokenNormalized == candidate || spokenOrtho == candOrtho || spokenNoHamza == candNoHamza) {
                return true
            }

            // Reject single-letter swaps on well-known Quranic confusable consonant pairs
            // (e.g. ص/س, ض/د, ض/ظ, ط/ت, ق/ك, ذ/ز, ث/س, ح/ه, ع/ا, غ/خ)
            if (hasConfusableSwap(spokenNoHamza, candNoHamza)) {
                continue
            }

            val maxLen = maxOf(spokenNoHamza.length, candNoHamza.length)
            val minLen = min(spokenNoHamza.length, candNoHamza.length)
            val dist = levenshtein(spokenNoHamza, candNoHamza)

            // Reject vowel/madd changes that alter word length on short words (e.g. قال vs قل)
            if (minLen <= 3 && dist > 0) {
                continue
            }

            // Strict mode accepts no edit at all. Flexible mode tolerates one inner slip on long
            // words, but never at the start or ending (يعلمون/تعلمون، المؤمنون/المؤمنين).
            if (strictnessLevel != 2 && maxLen > 4 && dist == 1 &&
                spokenNoHamza.first() == candNoHamza.first() &&
                spokenNoHamza.takeLast(2) == candNoHamza.takeLast(2)
            ) {
                return true
            }
        }
        return false
    }

    /** True when the two words differ only by letters a text recognizer often swaps (ت/ط، ص/س …). */
    fun differsOnlyByConfusableLetters(spoken: String, targetCandidates: List<String>): Boolean {
        val s = foldOrthographicOnly(spoken)
        return targetCandidates.any { hasConfusableSwap(s, foldOrthographicOnly(it)) }
    }

    private fun hasConfusableSwap(a: String, b: String): Boolean {
        if (a.length != b.length || a.isEmpty()) return false
        var diffs = 0
        for (i in a.indices) {
            if (a[i] != b[i]) {
                diffs++
                if (!CONFUSABLE_PAIRS.containsKey(setOf(a[i], b[i])) || diffs > 2) return false
            }
        }
        return diffs in 1..2
    }

    /**
     * Classifies a genuine skipped/mispronounced word for the Error Corrector.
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
                explanationArabic = "تم تخطي هذه الكلمة أثناء التلاوة$extraNote"
            )
        }

        val expectedNoMadd = expectedNorm.replace(Regex("[اوي]"), "")
        val spokenNoMadd = spokenNorm.replace(Regex("[اوي]"), "")
        if (expectedNoMadd == spokenNoMadd && expectedNorm != spokenNorm) {
            return ErrorAnalysis(
                category = ErrorCategory.HARAKAH_OR_MADD,
                explanationArabic = "فرق في حروف المدّ أو التشكيل — اضبط ${tashkeel.describeArabic()} في «$expectedRaw»"
            )
        }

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

        val dist = levenshtein(expectedNorm, spokenNorm)
        if (dist <= 2 && (tashkeel.hasShaddah || tashkeel.hasMadd || tashkeel.hasTanween)) {
            return ErrorAnalysis(
                category = ErrorCategory.HARAKAH_OR_MADD,
                explanationArabic = "انتبه لنطق التشكيل (${tashkeel.describeArabic()}) في كلمة «$expectedRaw»"
            )
        }

        return ErrorAnalysis(
            category = ErrorCategory.NEAR_MISS,
            explanationArabic = "الكلمة المتوقعة «$expectedRaw» (${tashkeel.describeArabic()})"
        )
    }

    /**
     * Strictly orthographic folding only — never merges distinct Arabic consonants
     * like ث/س, ذ/ز, ظ/ض, غ/ع, ص/س, which are real Quranic pronunciation mistakes.
     */
    private fun foldOrthographicOnly(value: String): String {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            sb.append(
                when (ch) {
                    'ة' -> 'ه'
                    'ى' -> 'ي'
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
