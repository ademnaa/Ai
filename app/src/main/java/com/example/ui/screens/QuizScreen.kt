package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.UserProgressData
import com.example.data.model.QuizScope
import com.example.data.model.QuizType
import com.example.data.model.SurahCatalog
import com.example.ui.QuizSessionState
import com.example.ui.components.toArabicDigits
import com.example.ui.theme.AmiriFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    quiz: QuizSessionState,
    progress: UserProgressData,
    currentSurahNumber: Int,
    currentSurahName: String,
    onSelectType: (QuizType) -> Unit,
    onSelectScope: (QuizScope) -> Unit,
    onStartQuiz: () -> Unit,
    onSelectOption: (Int) -> Unit,
    onNextQuestion: () -> Unit,
    onExitQuiz: () -> Unit,
    onToggleMemorizedSurah: (Int) -> Unit,
    onToggleMemorizedJuz: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showMemorizedPicker by remember { mutableStateOf(false) }

    val totalMemorizedSurahs = remember(progress.completedSurahs, progress.memorizedSurahs) {
        (progress.completedSurahs + progress.memorizedSurahs).size
    }
    val hasAnyMemorized = totalMemorizedSurahs > 0 ||
        progress.memorizedJuz.isNotEmpty() ||
        progress.memorizedAyahKeys.isNotEmpty()

    val hasCurrentSurahMemorized = remember(progress, currentSurahNumber) {
        currentSurahNumber in progress.completedSurahs ||
            currentSurahNumber in progress.memorizedSurahs ||
            progress.memorizedJuz.isNotEmpty() ||
            progress.memorizedAyahKeys.any { it.startsWith("$currentSurahNumber:") }
    }

    val scopeHasContent = when (quiz.scope) {
        QuizScope.ALL_MEMORIZED -> hasAnyMemorized
        QuizScope.MEMORIZED_JUZS -> progress.memorizedJuz.isNotEmpty()
        QuizScope.CURRENT_SURAH_MEMORIZED -> hasCurrentSurahMemorized
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!quiz.isActive) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "اختبارات الحفظ الشخصية",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "تُنشأ الأسئلة حصرياً من الآيات والسور والأجزاء التي حفظتَها",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Memorized bank summary & selector trigger
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdded,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "رصيدك المحفوظ للاختبار",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Text(
                                text = "${totalMemorizedSurahs.toArabicDigits()} سورة • ${progress.memorizedJuz.size.toArabicDigits()} جزء • ${progress.memorizedAyahKeys.size.toArabicDigits()} آية",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        OutlinedButton(
                            onClick = { showMemorizedPicker = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("manage_memorized_scope_button")
                        ) {
                            Text("تحديد السور والأجزاء التي أحفظها")
                        }
                    }
                }
            }

            if (!scopeHasContent || quiz.emptyScopeNotice) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("empty_memorized_quiz_notice")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = when (quiz.scope) {
                                    QuizScope.MEMORIZED_JUZS ->
                                        "لم تحدّد أي جزء محفوظ بعد. اضغط «تحديد السور والأجزاء التي أحفظها» لاختيار الأجزاء التي تحفظها."
                                    QuizScope.CURRENT_SURAH_MEMORIZED ->
                                        "لم تحفظ آيات من سورة $currentSurahName بعد. سمّعها في المصحف أو حدّدها من القائمة أعلاه."
                                    QuizScope.ALL_MEMORIZED ->
                                        "لا توجد آيات أو سور محفوظة بعد. سمّع في المصحف أو حدّد السور والأجزاء التي تحفظها لتُختبر فيها فقط."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "اختر نوع الاختبار",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuizTypeCard(
                        title = "أكمل الكلمة الناقصة",
                        subtitle = "اختر الكلمة الصحيحة لإتمام الآية من محفوظك",
                        icon = Icons.Rounded.Quiz,
                        selected = quiz.type == QuizType.COMPLETE_WORD,
                        onClick = { onSelectType(QuizType.COMPLETE_WORD) }
                    )
                    QuizTypeCard(
                        title = "ما الآية التالية؟",
                        subtitle = "اختبر تسلسل حفظك باختيار الآية التي تليها",
                        icon = Icons.Rounded.FormatListBulleted,
                        selected = quiz.type == QuizType.NEXT_VERSE,
                        onClick = { onSelectType(QuizType.NEXT_VERSE) }
                    )
                    QuizTypeCard(
                        title = "من أي سورة هذه الآية؟",
                        subtitle = "تعرّف على السورة التي وردت فيها الآية المحفوظة",
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        selected = quiz.type == QuizType.IDENTIFY_SURAH,
                        onClick = { onSelectType(QuizType.IDENTIFY_SURAH) }
                    )
                }
            }

            item {
                Text(
                    text = "نطاق المحفوظ",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = quiz.scope == QuizScope.ALL_MEMORIZED,
                        onClick = { onSelectScope(QuizScope.ALL_MEMORIZED) },
                        label = { Text("كل ما حفظتُه") }
                    )
                    FilterChip(
                        selected = quiz.scope == QuizScope.MEMORIZED_JUZS,
                        onClick = { onSelectScope(QuizScope.MEMORIZED_JUZS) },
                        label = { Text("الأجزاء المحفوظة") }
                    )
                    FilterChip(
                        selected = quiz.scope == QuizScope.CURRENT_SURAH_MEMORIZED,
                        onClick = { onSelectScope(QuizScope.CURRENT_SURAH_MEMORIZED) },
                        label = { Text("سورة $currentSurahName") }
                    )
                }
            }

            item {
                Button(
                    onClick = onStartQuiz,
                    enabled = scopeHasContent,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("start_quiz_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("بدء اختبار من محفوظي", style = MaterialTheme.typography.titleMedium)
                }
            }
        } else if (quiz.isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else if (quiz.isFinished) {
            item {
                val total = quiz.questions.size.coerceAtLeast(1)
                val isPerfect = quiz.correctCount == total
                val earnedXp = (quiz.correctCount * 10) + if (isPerfect) 25 else 0

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .size(width = 7.dp, height = 250.dp)
                                .background(MaterialTheme.colorScheme.secondary)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = if (isPerfect) "ما شاء الله! علامة كاملة!" else "أحسنت! نتيجة رائعة",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${quiz.correctCount.toArabicDigits()} من ${total.toArabicDigits()} إجابات صحيحة",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondary
                            ) {
                                Text(
                                    text = "+$earnedXp XP",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 6.dp)
                            ) {
                                OutlinedButton(onClick = onExitQuiz) {
                                    Text("رجوع", color = MaterialTheme.colorScheme.onPrimary)
                                }
                                Button(onClick = onStartQuiz) {
                                    Text("إعادة الاختبار")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val question = quiz.currentQuestion
            if (question != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "سؤال ${(quiz.currentIndex + 1).toArabicDigits()} من ${quiz.questions.size.toArabicDigits()}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "النقاط الصحيحة: ${quiz.correctCount.toArabicDigits()}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (quiz.currentIndex + 1).toFloat() / quiz.questions.size.coerceAtLeast(1) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = when (question.type) {
                                    QuizType.COMPLETE_WORD -> "أكمل الكلمة الناقصة في الآية:"
                                    QuizType.NEXT_VERSE -> "اختر الآية التي تلي:"
                                    QuizType.IDENTIFY_SURAH -> "في أي سورة وردت هذه الآية؟"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = question.promptText,
                                fontFamily = AmiriFontFamily,
                                fontSize = 26.sp,
                                lineHeight = 46.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        question.options.forEachIndexed { idx, option ->
                            val answered = quiz.selectedOptionIndex != null
                            val isSelected = quiz.selectedOptionIndex == idx
                            val isCorrect = idx == question.correctIndex

                            val bg by animateColorAsState(
                                targetValue = when {
                                    !answered -> MaterialTheme.colorScheme.surfaceContainerLowest
                                    isCorrect -> MaterialTheme.colorScheme.primaryContainer
                                    isSelected && !isCorrect -> MaterialTheme.colorScheme.tertiaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                label = "quiz_opt_bg"
                            )
                            val border = when {
                                !answered -> MaterialTheme.colorScheme.outlineVariant
                                isCorrect -> MaterialTheme.colorScheme.primary
                                isSelected && !isCorrect -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = bg,
                                border = BorderStroke(if (answered && (isCorrect || isSelected)) 1.5.dp else 1.dp, border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !answered) { onSelectOption(idx) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = option,
                                        fontFamily = if (question.type != QuizType.IDENTIFY_SURAH) AmiriFontFamily else null,
                                        fontSize = if (question.type != QuizType.IDENTIFY_SURAH) 22.sp else 16.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (answered && isCorrect) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    } else if (answered && isSelected && !isCorrect) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (quiz.selectedOptionIndex != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = question.referenceNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = onNextQuestion,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Text(
                                    if (quiz.currentIndex < quiz.questions.lastIndex) "السؤال التالي" else "عرض النتيجة"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMemorizedPicker) {
        MemorizedScopePickerSheet(
            completedSurahs = progress.completedSurahs,
            memorizedSurahs = progress.memorizedSurahs,
            memorizedJuz = progress.memorizedJuz,
            onToggleSurah = onToggleMemorizedSurah,
            onToggleJuz = onToggleMemorizedJuz,
            onDismiss = { showMemorizedPicker = false }
        )
    }
}

@Composable
private fun QuizTypeCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemorizedScopePickerSheet(
    completedSurahs: Set<Int>,
    memorizedSurahs: Set<Int>,
    memorizedJuz: Set<Int>,
    onToggleSurah: (Int) -> Unit,
    onToggleJuz: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }

    val filteredSurahs = remember(search) {
        if (search.isBlank()) SurahCatalog.allSurahs
        else SurahCatalog.allSurahs.filter {
            it.nameArabic.contains(search) || it.number.toString() == search.trim()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تحديد ما تحفظه للاختبار",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                }
            }

            TabRow(selectedTabIndex = tab) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text("السور (${(completedSurahs + memorizedSurahs).size.toArabicDigits()})") }
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text("الأجزاء (${memorizedJuz.size.toArabicDigits()})") }
                )
            }

            if (tab == 0) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("ابحث عن سورة...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.height(360.dp)
                ) {
                    items(filteredSurahs, key = { it.number }) { surah ->
                        val isCompletedByVoice = surah.number in completedSurahs
                        val isChecked = isCompletedByVoice || surah.number in memorizedSurahs
                        Surface(
                            onClick = { if (!isCompletedByVoice) onToggleSurah(surah.number) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isChecked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = surah.number.toArabicDigits(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = "سورة ${surah.nameArabic}",
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 20.sp
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (isCompletedByVoice) {
                                        Text(
                                            text = "بالتسميع",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        contentDescription = null,
                                        tint = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val allJuz = remember { (1..30).toList() }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.height(400.dp)
                ) {
                    items(allJuz, key = { it }) { juz ->
                        val isChecked = juz in memorizedJuz
                        Surface(
                            onClick = { onToggleJuz(juz) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isChecked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "الجزء ${juz.toArabicDigits()}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Icon(
                                    imageVector = if (isChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
