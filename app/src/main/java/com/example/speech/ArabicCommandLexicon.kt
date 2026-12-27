package com.example.speech

import com.example.data.model.SurahCatalog
import kotlin.math.max
import kotlin.math.min

/**
 * Domain-specific Quranic & Arabic command lexicon with fuzzy matching and dialect awareness.
 *
 * Strictly scoped to app/navigation/playback commands so that acoustically similar single words
 * bias toward valid Quran commands instead of random words — WITHOUT relaxing Quranic recitation
 * error detection inside [ArabicNormalizer.wordsMatch].
 */
object ArabicCommandLexicon {

    private data class CommandTemplate(
        val command: VoiceCommand,
        val labelArabic: String,
        val phrases: List<String>,
        val singleWordTriggers: Set<String> = emptySet(),
        val isActionCritical: Boolean = false
    )

    private val ACTION_TEMPLATES: List<CommandTemplate> = listOf(
        CommandTemplate(
            command = VoiceCommand.StopPlayback,
            labelArabic = "إيقاف التشغيل",
            phrases = listOf("ايقاف", "وقف", "قف", "اسكت", "توقف", "ستوب", "اطفي", "اقفل الصوت", "وقف الصوت", "وقف القراءه", "بطل"),
            singleWordTriggers = setOf("ايقاف", "وقف", "قف", "اسكت", "توقف", "ستوب", "بطل"),
            isActionCritical = true
        ),
        CommandTemplate(
            command = VoiceCommand.RepeatAyah,
            labelArabic = "تكرار الآية",
            phrases = listOf("تكرار", "كرر", "عيد", "اعاده", "اعد", "عيد الايه", "كرر الايه", "من الاول", "عاود", "رجع الايه"),
            singleWordTriggers = setOf("تكرار", "كرر", "عيد", "اعاده", "اعد", "عاود")
        ),
        CommandTemplate(
            command = VoiceCommand.NextAyah,
            labelArabic = "الآية التالية",
            phrases = listOf("التالي", "الايه التاليه", "الي بعدها", "اللي بعدها", "بعدها", "كمّل", "كمل", "امشي"),
            singleWordTriggers = setOf("التالي", "بعدها", "كمل", "قدام")
        ),
        CommandTemplate(
            command = VoiceCommand.PreviousAyah,
            labelArabic = "الآية السابقة",
            phrases = listOf("السابق", "الايه السابقه", "الي قبلها", "اللي قبلها", "قبلها", "ارجع", "ورى", "ورا"),
            singleWordTriggers = setOf("السابق", "قبلها", "ارجع")
        ),
        CommandTemplate(
            command = VoiceCommand.SaveBookmark,
            labelArabic = "حفظ علامة",
            phrases = listOf("حفظ علامه", "احفظ علامه", "علامه", "حط علامه", "سجل علامه", "احفظ الصفحة", "احفظ المكان", "علم"),
            singleWordTriggers = setOf("علامه", "احفظ", "علم"),
            isActionCritical = true
        ),
        CommandTemplate(
            command = VoiceCommand.OpenTafsir,
            labelArabic = "فتح التفسير",
            phrases = listOf("تفسير", "التفسير", "معنى", "معاني الكلمات", "افتح التفسير", "اشرح", "شرح الايه", "وش معنى"),
            singleWordTriggers = setOf("تفسير", "التفسير", "معنى", "اشرح")
        ),
        CommandTemplate(
            command = VoiceCommand.OpenNotes,
            labelArabic = "العلامات والملاحظات",
            phrases = listOf("ملاحظات", "الملاحظات", "العلامات", "مجلداتي", "دفتر الملاحظات", "افتح العلامات"),
            singleWordTriggers = setOf("ملاحظات", "الملاحظات", "العلامات")
        ),
        CommandTemplate(
            command = VoiceCommand.OpenTrainer,
            labelArabic = "مدرّب التلاوة",
            phrases = listOf("مدرب التلاوه", "التكرار الذكي", "تدريب", "تسميع متكرر", "مدرب"),
            singleWordTriggers = setOf("مدرب", "تدريب")
        ),
        CommandTemplate(
            command = VoiceCommand.StartAudio,
            labelArabic = "تشغيل التلاوة",
            phrases = listOf("شغل", "تشغيل", "استمع", "اسمعني", "شغل القارئ", "اقرا لي", "قراءه"),
            singleWordTriggers = setOf("شغل", "تشغيل", "استمع")
        )
    )

    // Common Egyptian / Gulf / Levantine / Maghrebi prefixes & filler words for navigation
    private val NAVIGATION_VERBS = setOf(
        "افتح", "افتحلي", "روح", "اذهب", "انتقل", "وديني", "خذني", "هات",
        "طلع", "اعرض", "جب", "جيب", "اقرا", "نروح", "ابي", "عايز", "اريد", "بغيت", "وريني"
    )

    private val SURAH_KEYWORDS = setOf("سوره", "سورة", "صوره", "صورة", "سور")
    private val PAGE_KEYWORDS = setOf("صفحه", "صفحة", "صحفه", "الصحفه", "الصفحه", "بيج")
    private val AYAH_KEYWORDS = setOf("ايه", "آيه", "أيه", "إيه", "اية", "الايه", "الآيه", "رقم")

    private val ARABIC_TO_WESTERN_DIGITS = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9'
    )

    private val SURAH_ALIASES: Map<Int, List<String>> = mapOf(
        1 to listOf("ام الكتاب", "الحمد", "السبع المثاني"),
        18 to listOf("الكهف", "اهل الكهف"),
        36 to listOf("ياسين", "يا سين", "يس"),
        55 to listOf("الرحمان", "الرحمن"),
        56 to listOf("الواقعه", "الواكعه"),
        67 to listOf("تبارك", "الملك"),
        78 to listOf("عم", "النبأ", "النبا"),
        108 to listOf("الكوثر", "الكوسر"),
        109 to listOf("الكافرون", "الكافرين"),
        112 to listOf("الاخلاص", "قل هو الله احد", "الاحد", "الصمد"),
        113 to listOf("الفلق", "المعوذتين"),
        114 to listOf("الناس", "برب الناس")
    )

    private val NUMBER_WORDS: Map<String, Int> = mapOf(
        "واحد" to 1, "واحده" to 1, "الاولى" to 1, "الاول" to 1, "اول" to 1,
        "اثنين" to 2, "اتنين" to 2, "اثنان" to 2, "الثانيه" to 2, "الثاني" to 2,
        "ثلاثه" to 3, "تلاته" to 3, "ثلاث" to 3, "تلات" to 3, "الثالثه" to 3, "الثالث" to 3,
        "اربعه" to 4, "اربع" to 4, "الرابعه" to 4, "الرابع" to 4,
        "خمسه" to 5, "خمس" to 5, "الخامسه" to 5, "الخامس" to 5,
        "سته" to 6, "ست" to 6, "السادسه" to 6, "السادس" to 6,
        "سبعه" to 7, "سبع" to 7, "السابعه" to 7, "السابع" to 7,
        "ثمانيه" to 8, "تمانيه" to 8, "ثمان" to 8, "تمان" to 8, "الثامنه" to 8,
        "تسعه" to 9, "تسع" to 9, "التاسعه" to 9,
        "عشره" to 10, "عشر" to 10, "العاشره" to 10,
        "احد عشر" to 11, "حداشر" to 11, "اثنا عشر" to 12, "اتناشر" to 12,
        "ثلاثه عشر" to 13, "تلاتاشر" to 13, "اربعه عشر" to 14, "اربعتاشر" to 14,
        "خمسه عشر" to 15, "خمستاشر" to 15, "سته عشر" to 16, "ستاشر" to 16,
        "سبعه عشر" to 17, "سبعتاشر" to 17, "ثمانيه عشر" to 18, "تمانتاشر" to 18,
        "تسعه عشر" to 19, "تسعتاشر" to 19,
        "عشرين" to 20, "عشرون" to 20, "ثلاثين" to 30, "تلاتين" to 30, "ثلاثون" to 30,
        "اربعين" to 40, "اربعون" to 40, "خمسين" to 50, "خمسون" to 50,
        "ستين" to 60, "ستون" to 60, "سبعين" to 70, "سبعون" to 70,
        "ثمانين" to 80, "تمانين" to 80, "تسعين" to 90, "تسعون" to 90,
        "مئه" to 100, "مايه" to 100, "ميه" to 100, "مئتين" to 200, "ميتين" to 200,
        "ثلاثمئه" to 300, "اربعمائه" to 400, "خمسمئه" to 500, "ستمئه" to 600
    )

    // Precomputed normalized + dialect-folded surah names for fast lookup
    private val normalizedSurahs = SurahCatalog.allSurahs.map { info ->
        val baseNorm = normalizeForCommand(info.nameArabic)
        val bare = stripDefiniteArticle(baseNorm)
        val aliases = SURAH_ALIASES[info.number].orEmpty().map { normalizeForCommand(it) }
        val allForms = (listOf(baseNorm, bare) + aliases).filter { it.isNotEmpty() }.distinct()
        IndexedSurah(info.number, info.nameArabic, allForms)
    }

    private data class IndexedSurah(
        val number: Int,
        val nameArabic: String,
        val forms: List<String>
    )

    /**
     * Ranks top 3 candidate commands for a raw Arabic speech phrase.
     */
    fun matchCandidates(rawText: String, asrConfidence: Float? = null): List<CommandCandidate> {
        val cleaned = normalizeForCommand(rawText)
        if (cleaned.isEmpty()) return emptyList()

        val tokens = cleaned.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()

        val scored = mutableListOf<CommandCandidate>()
        val hasNavVerb = tokens.any { foldDialect(it) in NAVIGATION_VERBS.map(::foldDialect) }
        val hasSurahKeyword = tokens.any { it in SURAH_KEYWORDS || foldDialect(it) == "صوره" || foldDialect(it) == "سوره" }
        val hasPageKeyword = tokens.any { it in PAGE_KEYWORDS }
        val hasAyahKeyword = tokens.any { it in AYAH_KEYWORDS }

        // 1. Page number navigation (e.g., "صفحة 5", "روح لصفحه خمسه", "صفحه ميه")
        val extractedNum = extractNumber(rawText, tokens)
        if (hasPageKeyword && extractedNum != null && extractedNum in 1..604) {
            val score = blendConfidence(if (hasNavVerb) 0.96f else 0.90f, asrConfidence)
            scored += CommandCandidate(
                command = VoiceCommand.GoToPage(extractedNum),
                labelArabic = "الذهاب إلى صفحة $extractedNum",
                confidence = score,
                matchedText = rawText.trim()
            )
        }

        // 2. Ayah number navigation (e.g., "آية 3", "ايه خمسه")
        if (hasAyahKeyword && extractedNum != null && extractedNum in 1..286) {
            val score = blendConfidence(if (hasNavVerb) 0.95f else 0.88f, asrConfidence)
            scored += CommandCandidate(
                command = VoiceCommand.GoToAyah(extractedNum),
                labelArabic = "الانتقال إلى آية $extractedNum",
                confidence = score,
                matchedText = rawText.trim()
            )
        }

        // 3. Action / Playback commands (fuzzy + dialect tolerant)
        val phraseFolded = foldDialect(cleaned)
        for (template in ACTION_TEMPLATES) {
            var bestScore = 0f
            for (phrase in template.phrases) {
                val pNorm = normalizeForCommand(phrase)
                val pFold = foldDialect(pNorm)
                val sim = when {
                    cleaned == pNorm || phraseFolded == pFold -> 0.96f
                    tokens.size == 1 && pNorm.split(" ").size == 1 -> {
                        val s = fuzzySimilarity(phraseFolded, pFold)
                        if (s >= 0.68f) s * 0.92f else 0f
                    }
                    phraseFolded.contains(pFold) && pFold.length >= 3 -> 0.89f
                    else -> {
                        val s = fuzzySimilarity(phraseFolded, pFold)
                        if (s >= 0.72f) s * 0.90f else 0f
                    }
                }
                if (sim > bestScore) bestScore = sim
            }
            if (bestScore >= 0.58f) {
                val isSingleWord = tokens.size == 1 && !hasNavVerb
                val adjusted = if (isSingleWord && template.isActionCritical) {
                    min(bestScore, 0.80f) // Keep critical single-word hits in suggestion-confirm zone if borderline
                } else bestScore
                scored += CommandCandidate(
                    command = template.command,
                    labelArabic = template.labelArabic,
                    confidence = blendConfidence(adjusted, asrConfidence),
                    matchedText = rawText.trim()
                )
            }
        }

        // 4. Surah name matching (strip nav verbs / dialect "لـ" / "على" / "سورة")
        val surahQueryTokens = tokens.filterNot { tok ->
            val f = foldDialect(tok)
            f in NAVIGATION_VERBS.map(::foldDialect) ||
                tok in SURAH_KEYWORDS ||
                tok in PAGE_KEYWORDS ||
                tok in AYAH_KEYWORDS ||
                tok == "علي" || tok == "على" || tok == "الي" || tok == "الى" || tok == "لي" || tok == "من" || tok == "في"
        }.map { tok ->
            // Strip Arabic preposition 'ل' when attached to surah name e.g., "للفاتحه" -> "الفاتحه", "لياسين" -> "ياسين"
            when {
                tok.startsWith("لل") && tok.length > 3 -> "ال" + tok.removePrefix("لل")
                tok.startsWith("ل") && tok.length > 4 && !tok.startsWith("لق") -> tok.removePrefix("ل")
                else -> tok
            }
        }

        val surahQuery = surahQueryTokens.joinToString(" ").trim()
        val queryToScore = if (surahQuery.isNotEmpty()) surahQuery else cleaned
        val queryBare = stripDefiniteArticle(queryToScore)
        val queryFold = foldDialect(queryBare)

        if (queryFold.isNotEmpty() && !hasPageKeyword && !hasAyahKeyword) {
            for (surah in normalizedSurahs) {
                var bestSurahScore = 0f
                for (form in surah.forms) {
                    val formBare = stripDefiniteArticle(form)
                    val formFold = foldDialect(formBare)
                    val sim = when {
                        queryToScore == form || queryBare == formBare -> {
                            when {
                                hasSurahKeyword || hasNavVerb -> 0.96f
                                tokens.size >= 2 -> 0.91f
                                else -> 0.80f // Single word bare surah name -> suggests confirmation!
                            }
                        }
                        queryFold == formFold && formFold.isNotEmpty() -> {
                            if (hasSurahKeyword || hasNavVerb) 0.91f else 0.77f
                        }
                        else -> {
                            // Avoid noisy short-name collisions like "ص" / "ق" / "ن" unless explicitly requested with "سورة"
                            if (formBare.length <= 2 && !hasSurahKeyword && queryBare != formBare) {
                                0f
                            } else {
                                val rawSim = fuzzySimilarity(queryFold, formFold)
                                if (rawSim >= 0.64f) {
                                    rawSim * if (hasSurahKeyword || hasNavVerb) 0.92f else 0.78f
                                } else 0f
                            }
                        }
                    }
                    if (sim > bestSurahScore) bestSurahScore = sim
                }
                if (bestSurahScore >= 0.50f) {
                    scored += CommandCandidate(
                        command = VoiceCommand.OpenSurah(surah.number, surah.nameArabic),
                        labelArabic = "سورة ${surah.nameArabic}",
                        confidence = blendConfidence(bestSurahScore, asrConfidence),
                        matchedText = rawText.trim()
                    )
                }
            }
        }

        // Deduplicate by command identity, keep highest score per command, return top 3
        return scored
            .groupBy { commandKey(it.command) }
            .values
            .map { group -> group.maxBy { it.confidence } }
            .sortedByDescending { it.confidence }
            .take(3)
    }

    /**
     * Quick check whether a raw transcript looks like an intentional command phrase
     * (used to decide between routing to command suggestions vs live Quranic recitation).
     */
    fun looksLikeExplicitCommand(rawText: String): Boolean {
        val cleaned = normalizeForCommand(rawText)
        val tokens = cleaned.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return false
        val firstFold = foldDialect(tokens.first())
        if (firstFold in NAVIGATION_VERBS.map(::foldDialect)) return true
        if (tokens.any { it in SURAH_KEYWORDS || it in PAGE_KEYWORDS || it in AYAH_KEYWORDS }) return true
        if (tokens.size <= 2) {
            val singleTriggers = ACTION_TEMPLATES.flatMap { it.singleWordTriggers }.map(::foldDialect).toSet()
            if (tokens.any { foldDialect(it) in singleTriggers }) return true
        }
        return false
    }

    fun commandKey(command: VoiceCommand): String = when (command) {
        is VoiceCommand.OpenSurah -> "surah_${command.surahNumber}"
        is VoiceCommand.GoToPage -> "page_${command.pageNumber}"
        is VoiceCommand.GoToAyah -> "ayah_${command.ayahNumber}"
        VoiceCommand.StopPlayback -> "stop"
        VoiceCommand.RepeatAyah -> "repeat"
        VoiceCommand.NextAyah -> "next"
        VoiceCommand.PreviousAyah -> "prev"
        VoiceCommand.SaveBookmark -> "bookmark"
        VoiceCommand.OpenTafsir -> "tafsir"
        VoiceCommand.OpenNotes -> "notes"
        VoiceCommand.OpenTrainer -> "trainer"
        VoiceCommand.StartAudio -> "audio"
    }

    private fun extractNumber(rawText: String, normalizedTokens: List<String>): Int? {
        val western = buildString(rawText.length) {
            rawText.forEach { ch -> append(ARABIC_TO_WESTERN_DIGITS[ch] ?: ch) }
        }
        val digitsMatch = Regex("\\d+").find(western)?.value?.toIntOrNull()
        if (digitsMatch != null) return digitsMatch

        // Compound number words e.g. "خمسة وعشرين" -> 25
        var sum = 0
        var found = false
        for (i in normalizedTokens.indices) {
            val tok = normalizedTokens[i].removePrefix("و")
            val next = normalizedTokens.getOrNull(i + 1)
            val pairKey = if (next != null) "$tok $next" else null
            val pairVal = pairKey?.let { NUMBER_WORDS[it] }
            if (pairVal != null) {
                sum += pairVal
                found = true
                continue
            }
            val singleVal = NUMBER_WORDS[tok] ?: NUMBER_WORDS[foldDialect(tok)]
            if (singleVal != null) {
                sum += singleVal
                found = true
            }
        }
        return if (found && sum > 0) sum else null
    }

    private fun blendConfidence(lexiconScore: Float, asrConfidence: Float?): Float {
        if (asrConfidence == null || asrConfidence <= 0f) return lexiconScore.coerceIn(0f, 1f)
        // Weight lexicon heavily for short Quran words since generic ASR confidence underestimates them
        return ((lexiconScore * 0.72f) + (asrConfidence.coerceIn(0f, 1f) * 0.28f)).coerceIn(0f, 1f)
    }

    internal fun normalizeForCommand(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ة' -> sb.append('ه')
                'ى' -> sb.append('ي')
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                '\u0640' -> Unit // tatweel
                in '\u064B'..'\u065F', '\u0670', in '\u06D6'..'\u06ED' -> Unit // tashkeel & Quran signs
                in '٠'..'٩' -> sb.append(ARABIC_TO_WESTERN_DIGITS[ch] ?: ch)
                in '0'..'9', in '\u0621'..'\u064A', ' ' -> sb.append(ch)
                else -> sb.append(' ')
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    /**
     * Dialect phonetic folding strictly for COMMAND matching (e.g., ج/ق/ك, ص/س, ث/ت/س, ذ/ز/د).
     */
    private fun foldDialect(value: String): String {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            sb.append(
                when (ch) {
                    'ق', 'ك' -> 'ك'
                    'ص', 'ث' -> 'س'
                    'ذ', 'ض', 'ظ' -> 'ز'
                    'ط' -> 'ت'
                    'ة' -> 'ه'
                    'ى' -> 'ي'
                    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    private fun stripDefiniteArticle(value: String): String =
        if (value.startsWith("ال") && value.length > 3) value.removePrefix("ال") else value

    private fun fuzzySimilarity(a: String, b: String): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        if (a == b) return 1f
        val dist = ArabicNormalizer.levenshtein(a, b)
        val maxLen = max(a.length, b.length)
        return (1f - (dist.toFloat() / maxLen.toFloat())).coerceIn(0f, 1f)
    }
}
