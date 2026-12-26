package com.example.speech

import kotlin.math.min

/**
 * Smart Arabic & Uthmani Quranic text normalizer for real-time speech recognition matching.
 *
 * Strips diacritics (tashkeel/harakat), Quranic pause marks, and tatweel,
 * unifies Alef/Ya/Ta-Marbuta/Hamza forms, and produces candidate normalized forms
 * to handle Uthmani dagger Alef (e.g., ٱلرَّحْمَـٰنِ vs الرحمن and مَـٰلِكِ vs مالك).
 */
object ArabicNormalizer {

    private const val DAGGER_ALEF = '\u0670'
    private const val TATWEEL = '\u0640'

    private val DIACRITICS_AND_MARKS = Regex(
        "[\u0610-\u061A\u064B-\u065F\u06D6-\u06DC\u06DF-\u06E4\u06E7-\u06E8\u06EA-\u06ED\u06DD\u06DE\u06E9]"
    )

    private val NON_ARABIC_LETTERS = Regex("[^\u0621-\u063A\u0641-\u064A]")

    fun isPureOrnament(token: String): Boolean {
        val stripped = token
            .replace(DIACRITICS_AND_MARKS, "")
            .replace(TATWEEL.toString(), "")
            .replace(DAGGER_ALEF.toString(), "")
            .trim()
        return stripped.none { it in '\u0621'..'\u064A' || it == '\u0671' }
    }

    /**
     * Produces the primary normalized Arabic string (dagger alef stripped).
     */
    fun normalize(input: String): String = normalizeInternal(input, expandDaggerAlef = false)

    /**
     * Produces deduplicated candidate forms for matching Quranic Uthmani words against
     * standard modern Arabic transcripts returned by Android SpeechRecognizer.
     */
    fun normalizeCandidates(input: String): List<String> {
        val stripped = normalizeInternal(input, expandDaggerAlef = false)
        val expanded = normalizeInternal(input, expandDaggerAlef = true)
        val candidates = LinkedHashSet<String>()
        if (stripped.isNotEmpty()) candidates.add(stripped)
        if (expanded.isNotEmpty()) candidates.add(expanded)

        // Handle classic Uthmani waw/ya carrying dagger alef (e.g., الصلوة -> الصلاه, الزكوة -> الزكاه)
        if (input.contains("و$DAGGER_ALEF") || input.contains("و\u0653$DAGGER_ALEF")) {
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
        // Handle Quranic spelling of الله / لله / بالله
        if (stripped == "لله" || stripped == "الله") {
            candidates.add("لله")
            candidates.add("الله")
        }
        // Handle silent terminal alef in verbs like آمنوا / وعملوا / تواصوا
        if (stripped.length >= 4 && stripped.endsWith("وا")) {
            candidates.add(stripped.dropLast(1))
        }
        return candidates.toList()
    }

    private fun normalizeInternal(input: String, expandDaggerAlef: Boolean): String {
        if (input.isBlank()) return ""
        val sb = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when (ch) {
                TATWEEL -> Unit
                DAGGER_ALEF -> if (expandDaggerAlef) sb.append('ا')
                // Unify Alef forms including Alef Wasla (ٱ)
                '\u0622', '\u0623', '\u0625', '\u0671', '\u0672', '\u0673' -> sb.append('ا')
                // Unify Alef Maqsura to Ya
                '\u0649' -> sb.append('ي')
                // Unify Ta Marbuta to Ha
                '\u0629' -> sb.append('ه')
                // Unify Waw with Hamza
                '\u0624' -> sb.append('و')
                // Unify Ya with Hamza
                '\u0626' -> sb.append('ي')
                else -> sb.append(ch)
            }
            i++
        }
        return sb.toString()
            .replace(DIACRITICS_AND_MARKS, "")
            .replace(NON_ARABIC_LETTERS, "")
    }

    /**
     * Extracts the first Arabic letter of a word for a gentle memorization hint.
     */
    fun firstLetterHint(word: String): String {
        val cleaned = word
            .replace(DIACRITICS_AND_MARKS, "")
            .replace(TATWEEL.toString(), "")
            .replace(DAGGER_ALEF.toString(), "")
            .replace('ٱ', 'ا')
        return cleaned.firstOrNull { it in '\u0621'..'\u064A' }?.toString() ?: word.take(1)
    }

    /**
     * Tokenizes a spoken transcript into normalized Arabic words.
     */
    fun tokenizeTranscript(transcript: String): List<String> =
        transcript
            .split(Regex("\\s+"))
            .map { normalize(it) }
            .filter { it.isNotEmpty() }

    /**
     * Checks if a spoken normalized word matches any candidate form of the target Quranic word,
     * allowing small phonetic tolerance for Android SpeechRecognizer quirks.
     */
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
     * Folds commonly confused Arabic letters in automated speech recognition
     * (e.g., empathic/interdental pairs) strictly for comparison fallback.
     */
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
