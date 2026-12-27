package com.example.data.model

/**
 * Concise built-in offline Arabic word-meanings glossary for frequently recited surahs & ayahs.
 * Works cleanly inside the Tafsir & Word Meanings bottom drawer even without internet access.
 */
object WordMeaningsCatalog {

    private val ENTRIES: Map<Pair<Int, Int>, List<WordMeaningEntry>> = mapOf(
        // Al-Fatihah
        (1 to 1) to listOf(
            WordMeaningEntry("بِسْمِ", "أبتدئ قراءتي مستعيناً باسم الله"),
            WordMeaningEntry("ٱلرَّحْمَٰنِ", "ذي الرحمة الواسعة التي شملت الخلائق"),
            WordMeaningEntry("ٱلرَّحِيمِ", "ذي الرحمة الخاصة بالمؤمنين")
        ),
        (1 to 2) to listOf(
            WordMeaningEntry("ٱلْحَمْدُ", "الثناء الكامل بجميع المحامد"),
            WordMeaningEntry("رَبِّ", "المالك والمدبّر والمصلح"),
            WordMeaningEntry("ٱلْعَٰلَمِينَ", "جميع المخلوقات")
        ),
        (1 to 4) to listOf(
            WordMeaningEntry("مَٰلِكِ", "المتصرّف وحده دون غيره"),
            WordMeaningEntry("يَوْمِ ٱلدِّينِ", "يوم الجزاء والحساب (القيامة)")
        ),
        (1 to 5) to listOf(
            WordMeaningEntry("إِيَّاكَ نَعْبُدُ", "نخصّك وحدك بالعبادة"),
            WordMeaningEntry("نَسْتَعِينُ", "نطلب منك وحدك العون والتوفيق")
        ),
        (1 to 6) to listOf(
            WordMeaningEntry("ٱلصِّرَٰطَ ٱلْمُسْتَقِيمَ", "الطريق الواضح المستقيم الذي لا اعوجاج فيه (الإسلام)")
        ),
        (1 to 7) to listOf(
            WordMeaningEntry("ٱلْمَغْضُوبِ عَلَيْهِمْ", "الذين عرفوا الحق ثم أعرضوا عنه"),
            WordMeaningEntry("ٱلضَّآلِّينَ", "الذين أخطأوا الطريق عن جهل")
        ),
        // Al-Baqarah - Ayat Al-Kursi (2:255)
        (2 to 255) to listOf(
            WordMeaningEntry("ٱلْحَيُّ", "الكامل الحياة الذي لا يموت"),
            WordMeaningEntry("ٱلْقَيُّومُ", "القائم بنفسه المقيم لغيره من خلقه"),
            WordMeaningEntry("سِنَةٌ", "نُعاس ومقدّمة النوم"),
            WordMeaningEntry("وَسِعَ كُرْسِيُّهُ", "أحاط كرسيه بعظمته السماوات والأرض"),
            WordMeaningEntry("يَـُٔودُهُۥ", "يثقله ويعجزه حفظهما")
        ),
        // Al-Mulk
        (67 to 1) to listOf(
            WordMeaningEntry("تَبَٰرَكَ", "تعاظم خيره وكثرت بركته"),
            WordMeaningEntry("ٱلْمُلْكُ", "السلطان والتدبير الكامل في الدنيا والآخرة")
        ),
        (67 to 2) to listOf(
            WordMeaningEntry("لِيَبْلُوَكُمْ", "ليختبركم ويمتحنكم"),
            WordMeaningEntry("ٱلْعَزِيزُ", "الغالب الذي لا يُقهر"),
            WordMeaningEntry("ٱلْغَفُورُ", "كثير المغفرة لذنوب التائبين")
        ),
        // Al-Ikhlas
        (112 to 1) to listOf(WordMeaningEntry("أَحَدٌ", "الواحد المتفرّد في كماله لا شريك له")),
        (112 to 2) to listOf(WordMeaningEntry("ٱلصَّمَدُ", "السيّد الكامل الذي تُقصد إليه جميع الحوائج")),
        (112 to 4) to listOf(WordMeaningEntry("كُفُوًا", "مماثلاً أو نظيراً أو مكافئاً")),
        // Al-Falaq
        (113 to 1) to listOf(WordMeaningEntry("ٱلْفَلَقِ", "الصبح الذي يُفلق عن ظلمة الليل")),
        (113 to 3) to listOf(WordMeaningEntry("غَاسِقٍ", "الليل إذا أقبل واشتدّ ظلامه"), WordMeaningEntry("وَقَبَ", "دخل وانتشر")),
        (113 to 4) to listOf(WordMeaningEntry("ٱلنَّفَّٰثَٰتِ", "الساحرات اللاتي ينفخن في عقد الخيوط")),
        // An-Nas
        (114 to 4) to listOf(
            WordMeaningEntry("ٱلْوَسْوَاسِ", "الشيطان الذي يلقي الوساوس الخفيّة"),
            WordMeaningEntry("ٱلْخَنَّاسِ", "الذي يتراجع ويختفي عند ذكر الله")
        ),
        // Al-Kawthar
        (108 to 1) to listOf(WordMeaningEntry("ٱلْكَوْثَرَ", "الخير الكثير ومنه نهر في الجنة")),
        (108 to 3) to listOf(WordMeaningEntry("شَانِئَكَ", "مبغضك وعدوّك"), WordMeaningEntry("ٱلْأَبْتَرُ", "المقطوع ذكره من كل خير")),
        // Ad-Duha
        (93 to 1) to listOf(WordMeaningEntry("وَٱلضُّحَىٰ", "وقت ارتفاع الشمس ووضوح النهار")),
        (93 to 2) to listOf(WordMeaningEntry("سَجَىٰ", "سكن وهدأ واشتدّ ظلامه")),
        (93 to 3) to listOf(WordMeaningEntry("وَدَّعَكَ", "تركك"), WordMeaningEntry("قَلَىٰ", "أبغضك")),
        // Ash-Sharh
        (94 to 1) to listOf(WordMeaningEntry("نَشْرَحْ", "نفتح ونوسّع بالإيمان والسكينة")),
        (94 to 2) to listOf(WordMeaningEntry("وِزْرَكَ", "الحِمل الثقيل والعبء")),
        (94 to 3) to listOf(WordMeaningEntry("أَنقَضَ ظَهْرَكَ", "أثقله وأجهده")),
        // Al-Qadr
        (97 to 1) to listOf(WordMeaningEntry("لَيْلَةِ ٱلْقَدْرِ", "ليلة الشرف والعظمة والتقدير في رمضان")),
        (97 to 5) to listOf(WordMeaningEntry("مَطْلَعِ ٱلْفَجْرِ", "وقت طلوع الفجر الصادق"))
    )

    fun meaningsForAyah(surahNumber: Int, ayahNumber: Int): List<WordMeaningEntry> =
        ENTRIES[surahNumber to ayahNumber].orEmpty()
}
