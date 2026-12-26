package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.QuranRadioCatalog
import com.example.audio.QuranRadioStation
import com.example.audio.RecitersCatalog
import com.example.data.local.UserProgressData
import com.example.data.model.FortyHadithCatalog
import com.example.data.model.IslamicExtrasCatalog
import com.example.data.model.NamesOfAllahCatalog
import com.example.data.model.QuizScope
import com.example.data.model.QuizType
import com.example.data.model.SurahCatalog
import com.example.data.model.WorshipLogic
import com.example.ui.QuizSessionState
import com.example.ui.components.toArabicDigits
import com.example.ui.theme.AmiriFontFamily
import java.util.Locale

private enum class LibraryDestination {
    HOME,
    AUDIO_RADIO,
    KHATMAH,
    RUQYAH,
    TAJWEED,
    NAMES_99,
    FORTY_HADITH,
    ZAKAT,
    QUIZ
}

@Composable
fun LibraryScreen(
    progress: UserProgressData,
    quiz: QuizSessionState,
    currentSurahName: String,
    onOpenDuaKhatm: () -> Unit,
    onJumpToMushafPage: (Int) -> Unit,
    onToggleMemorizedJuz: (Int) -> Unit,
    onStartNewKhatmah: () -> Unit,
    onSelectReciter: (String) -> Unit,
    onPlaySurahAudio: (Int, String) -> Unit,
    onPlayRadioStation: (QuranRadioStation) -> Unit,
    onQuizSelectType: (QuizType) -> Unit,
    onQuizSelectScope: (QuizScope) -> Unit,
    onQuizStart: () -> Unit,
    onQuizSelectOption: (Int) -> Unit,
    onQuizNextQuestion: () -> Unit,
    onQuizExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    var destination by remember { mutableStateOf(LibraryDestination.HOME) }

    if (destination != LibraryDestination.HOME) {
        BackHandler { destination = LibraryDestination.HOME }
    }

    when (destination) {
        LibraryDestination.HOME -> LibraryHubHome(
            progress = progress,
            onOpenDuaKhatm = onOpenDuaKhatm,
            onOpen = { destination = it },
            modifier = modifier
        )

        LibraryDestination.AUDIO_RADIO -> AudioAndRadioSubScreen(
            selectedReciterId = progress.selectedReciterId,
            onSelectReciter = onSelectReciter,
            onPlaySurah = onPlaySurahAudio,
            onPlayRadio = onPlayRadioStation,
            onBack = { destination = LibraryDestination.HOME },
            modifier = modifier
        )

        LibraryDestination.KHATMAH -> KhatmahTrackerSubScreen(
            progress = progress,
            onBack = { destination = LibraryDestination.HOME },
            onToggleJuz = onToggleMemorizedJuz,
            onOpenJuzPage = { juz -> onJumpToMushafPage(WorshipLogic.startPageForJuz(juz)) },
            onStartNewKhatmah = onStartNewKhatmah,
            modifier = modifier
        )

        LibraryDestination.RUQYAH -> RuqyahSubScreen(
            onBack = { destination = LibraryDestination.HOME },
            modifier = modifier
        )

        LibraryDestination.TAJWEED -> TajweedSubScreen(
            onBack = { destination = LibraryDestination.HOME },
            modifier = modifier
        )

        LibraryDestination.NAMES_99 -> NamesOfAllahSubScreen(
            onBack = { destination = LibraryDestination.HOME },
            modifier = modifier
        )

        LibraryDestination.FORTY_HADITH -> FortyHadithSubScreen(
            onBack = { destination = LibraryDestination.HOME },
            modifier = modifier
        )

        LibraryDestination.ZAKAT -> ZakatCalculatorSubScreen(
            onBack = { destination = LibraryDestination.HOME },
            modifier = modifier
        )

        LibraryDestination.QUIZ -> Column(modifier = modifier.fillMaxSize()) {
            SubScreenHeader("اختبارات القرآن", onBack = { destination = LibraryDestination.HOME })
            QuizScreen(
                quiz = quiz,
                currentSurahName = currentSurahName,
                onSelectType = onQuizSelectType,
                onSelectScope = onQuizSelectScope,
                onStartQuiz = onQuizStart,
                onSelectOption = onQuizSelectOption,
                onNextQuestion = onQuizNextQuestion,
                onExitQuiz = onQuizExit,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LibraryHubHome(
    progress: UserProgressData,
    onOpenDuaKhatm: () -> Unit,
    onOpen: (LibraryDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("library_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "المكتبة الإسلامية الشاملة",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "مراجع المراجعة الصوتية والإذاعة + علوم شرعية بلا إنترنت",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Featured Khatmah & Hifz Banner
        item {
            val pct = (progress.readPages.size / 604f).coerceIn(0f, 1f)
            Surface(
                onClick = { onOpen(LibraryDestination.KHATMAH) },
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_open_khatmah")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "متتبع الختمة والحفظ",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "صفحات: ${progress.readPages.size.toArabicDigits()} / ٦٠٤  •  أجزاء: ${progress.memorizedJuz.size.toArabicDigits()} / ٣٠",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondary) {
                                Text(
                                    text = "${progress.khatmahCount.toArabicDigits()} ختمة",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { pct },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    }
                }
            }
        }

        item {
            LibraryItemCard(
                title = "مراجع التلاوة وإذاعة القرآن (مباشر)",
                subtitle = "استمع لـ 114 سورة بصوت كبار القراء + 5 إذاعات مباشرة عبر النت",
                icon = Icons.Rounded.Radio,
                testTag = "library_open_audio_radio",
                onClick = { onOpen(LibraryDestination.AUDIO_RADIO) }
            )
        }

        item {
            LibraryItemCard(
                title = "دعاء ختم القرآن الكريم",
                subtitle = "الدعاء الكامل بالتشكيل مع تكبير الخط والمشاركة",
                icon = Icons.Rounded.AutoAwesome,
                testTag = "library_open_dua_khatm",
                onClick = onOpenDuaKhatm
            )
        }

        item {
            LibraryItemCard(
                title = "أحكام التجويد المبسّطة",
                subtitle = "الإظهار والإدغام والإقلاب والإخفاء والقلقلة والمدود بأمثلة",
                icon = Icons.Rounded.RecordVoiceOver,
                testTag = "library_open_tajweed",
                onClick = { onOpen(LibraryDestination.TAJWEED) }
            )
        }

        item {
            LibraryItemCard(
                title = "الرقية الشرعية الكاملة",
                subtitle = "آيات الشفاء والأدعية النبوية الصحيحة للحفظ والتحصين",
                icon = Icons.Rounded.Healing,
                testTag = "library_open_ruqyah",
                onClick = { onOpen(LibraryDestination.RUQYAH) }
            )
        }

        item {
            LibraryItemCard(
                title = "أسماء الله الحسنى (٩٩)",
                subtitle = "الأسماء التسعة والتسعون مع المعنى والبحث الفوري",
                icon = Icons.Rounded.Stars,
                testTag = "library_open_names99",
                onClick = { onOpen(LibraryDestination.NAMES_99) }
            )
        }

        item {
            LibraryItemCard(
                title = "الأربعون النووية",
                subtitle = "مختارات صحيحة من جوامع الكلم مع الفائدة والمصدر",
                icon = Icons.Rounded.LibraryBooks,
                testTag = "library_open_hadith",
                onClick = { onOpen(LibraryDestination.FORTY_HADITH) }
            )
        }

        item {
            LibraryItemCard(
                title = "حاسبة الزكاة الشرعية",
                subtitle = "احسب زكاة المال والذهب والفضة وعروض التجارة بدقة",
                icon = Icons.Rounded.Calculate,
                testTag = "library_open_zakat",
                onClick = { onOpen(LibraryDestination.ZAKAT) }
            )
        }

        item {
            LibraryItemCard(
                title = "اختبارات القرآن والتثبيت",
                subtitle = "أكمل الكلمة، الآية التالية، وتعرّف على السورة",
                icon = Icons.Rounded.Quiz,
                testTag = "library_open_quiz",
                onClick = { onOpen(LibraryDestination.QUIZ) }
            )
        }
    }
}

@Composable
private fun AudioAndRadioSubScreen(
    selectedReciterId: String,
    onSelectReciter: (String) -> Unit,
    onPlaySurah: (Int, String) -> Unit,
    onPlayRadio: (QuranRadioStation) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    val surahs = remember(search) {
        if (search.isBlank()) SurahCatalog.allSurahs
        else SurahCatalog.allSurahs.filter { it.nameArabic.contains(search) || it.number.toString() == search.trim() }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SubScreenHeader("التلاوات وإذاعة القرآن", onBack = onBack)

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            item {
                Text("الإذاعات المباشرة (عبر الإنترنت)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            items(QuranRadioCatalog.stations, key = { it.id }) { station ->
                Surface(
                    onClick = { onPlayRadio(station) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(station.titleArabic, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(station.subtitleArabic, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "تشغيل", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text("اختر القارئ للاستماع للسور", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RecitersCatalog.reciters, key = { it.id }) { reciter ->
                        FilterChip(
                            selected = reciter.id == selectedReciterId,
                            onClick = { onSelectReciter(reciter.id) },
                            label = { Text(reciter.nameArabic) }
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("ابحث عن سورة للاستماع...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            items(surahs, key = { it.number }) { surah ->
                Surface(
                    onClick = { onPlaySurah(surah.number, surah.nameArabic) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(34.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(surah.number.toArabicDigits(), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Column {
                                Text("سورة ${surah.nameArabic}", fontFamily = AmiriFontFamily, fontSize = 19.sp)
                                Text("${surah.verseCount.toArabicDigits()} آية", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "تشغيل السورة", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun TajweedSubScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        SubScreenHeader("أحكام التجويد المبسّطة", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(IslamicExtrasCatalog.tajweedLessons, key = { it.id }) { lesson ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(lesson.titleArabic, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                        Text(lesson.summaryArabic, style = MaterialTheme.typography.bodyMedium)
                        Text(lesson.lettersOrRule, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
                            Text(
                                text = lesson.exampleArabic,
                                fontFamily = AmiriFontFamily,
                                fontSize = 22.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuqyahSubScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        SubScreenHeader("الرقية الشرعية الكاملة", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(IslamicExtrasCatalog.ruqyahItems, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(item.titleArabic, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                        Text(item.textArabic, fontFamily = AmiriFontFamily, fontSize = 22.sp, lineHeight = 38.sp)
                        Text(item.repeatHint, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryItemCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SubScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("library_sub_back")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
        }
        Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun KhatmahTrackerSubScreen(
    progress: UserProgressData,
    onBack: () -> Unit,
    onToggleJuz: (Int) -> Unit,
    onOpenJuzPage: (Int) -> Unit,
    onStartNewKhatmah: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allJuz = remember { (1..30).toList() }
    Column(modifier = modifier.fillMaxSize()) {
        SubScreenHeader("متتبع الختمة والحفظ", onBack = onBack)
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("الصفحات: ${progress.readPages.size.toArabicDigits()} / ٦٠٤", style = MaterialTheme.typography.titleMedium)
                        Text("الختمات: ${progress.khatmahCount.toArabicDigits()} • المحفوظ: ${progress.memorizedJuz.size.toArabicDigits()}/٣٠", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = onStartNewKhatmah, modifier = Modifier.height(48.dp)) { Text("إتمام ختمة") }
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(allJuz, key = { it }) { juz ->
                val isMemorized = juz in progress.memorizedJuz
                Surface(
                    onClick = { onOpenJuzPage(juz) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isMemorized) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, if (isMemorized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("الجزء ${juz.toArabicDigits()}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text("ص ${WorshipLogic.startPageForJuz(juz).toArabicDigits()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        IconButton(onClick = { onToggleJuz(juz) }, modifier = Modifier.testTag("juz_toggle_$juz")) {
                            Icon(
                                imageVector = if (isMemorized) Icons.Rounded.CheckCircle else Icons.Rounded.TaskAlt,
                                contentDescription = if (isMemorized) "إلغاء حفظ الجزء $juz" else "تحديد الجزء $juz كمحفوظ",
                                tint = if (isMemorized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NamesOfAllahSubScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        if (query.isBlank()) NamesOfAllahCatalog.all99
        else NamesOfAllahCatalog.all99.filter { it.arabic.contains(query) || it.meaning.contains(query) }
    }
    Column(modifier = modifier.fillMaxSize()) {
        SubScreenHeader("أسماء الله الحسنى (٩٩)", onBack = onBack)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("ابحث بالاسم أو المعنى...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(filtered, key = { it.number }) { name ->
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(name.number.toArabicDigits(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text(name.arabic, fontFamily = AmiriFontFamily, fontSize = 24.sp, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                        Text(name.meaning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun FortyHadithSubScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        if (query.isBlank()) FortyHadithCatalog.items
        else FortyHadithCatalog.items.filter { it.title.contains(query) || it.textArabic.contains(query) || it.benefit.contains(query) }
    }
    Column(modifier = modifier.fillMaxSize()) {
        SubScreenHeader("الأربعون النووية", onBack = onBack)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("ابحث في الأحاديث...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
        )
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
            items(filtered, key = { it.number }) { hadith ->
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("الحديث ${hadith.number.toArabicDigits()}: ${hadith.title}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                        Text(hadith.textArabic, fontFamily = AmiriFontFamily, fontSize = 21.sp, lineHeight = 36.sp)
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("الفائدة: ${hadith.benefit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                Text(hadith.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZakatCalculatorSubScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var cash by remember { mutableStateOf("") }
    var goldGrams by remember { mutableStateOf("") }
    var goldPrice by remember { mutableStateOf("11000") }
    var silverGrams by remember { mutableStateOf("") }
    var silverPrice by remember { mutableStateOf("130") }
    var tradeGoods by remember { mutableStateOf("") }
    var debts by remember { mutableStateOf("") }
    var useGoldNisab by remember { mutableStateOf(true) }

    val result = remember(cash, goldGrams, goldPrice, silverGrams, silverPrice, tradeGoods, debts, useGoldNisab) {
        WorshipLogic.calculateZakat(
            cash = cash.toDoubleOrNull() ?: 0.0,
            goldGrams = goldGrams.toDoubleOrNull() ?: 0.0,
            goldPricePerGram = goldPrice.toDoubleOrNull() ?: 0.0,
            silverGrams = silverGrams.toDoubleOrNull() ?: 0.0,
            silverPricePerGram = silverPrice.toDoubleOrNull() ?: 0.0,
            tradeGoods = tradeGoods.toDoubleOrNull() ?: 0.0,
            debts = debts.toDoubleOrNull() ?: 0.0,
            useGoldNisab = useGoldNisab
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        SubScreenHeader("حاسبة الزكاة", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = useGoldNisab, onClick = { useGoldNisab = true }, label = { Text("نصاب الذهب (٨٥ غ)") })
                    FilterChip(selected = !useGoldNisab, onClick = { useGoldNisab = false }, label = { Text("نصاب الفضة (٥٩٥ غ)") })
                }
            }
            item { NumericField("النقد والمدخرات البنكية", cash) { cash = it } }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumericField("جرامات الذهب", goldGrams, Modifier.weight(1f)) { goldGrams = it }
                    NumericField("سعر جرام الذهب", goldPrice, Modifier.weight(1f)) { goldPrice = it }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumericField("جرامات الفضة", silverGrams, Modifier.weight(1f)) { silverGrams = it }
                    NumericField("سعر جرام الفضة", silverPrice, Modifier.weight(1f)) { silverPrice = it }
                }
            }
            item { NumericField("قيمة عروض التجارة", tradeGoods) { tradeGoods = it } }
            item { NumericField("الديون المستحقة عليك", debts) { debts = it } }
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (result.isDue) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, if (result.isDue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (result.isDue) "تجب عليك الزكاة (٢.٥٪)" else "لم يبلغ المال النصاب بعد", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = if (result.isDue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        Text("مقدار الزكاة الواجب: ${"%.2f".format(Locale.US, result.zakatAmount)}", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                        Text("صافي المال: ${"%.2f".format(Locale.US, result.netZakatable)} • النصاب: ${"%.2f".format(Locale.US, result.nisabValue)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Button(onClick = { cash = ""; goldGrams = ""; silverGrams = ""; tradeGoods = ""; debts = "" }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("مسح الحقول") }
            }
        }
    }
}

@Composable
private fun NumericField(label: String, value: String, modifier: Modifier = Modifier, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) onValueChange(input) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    )
}
