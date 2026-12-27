package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ErrorCategory
import com.example.data.model.RecitationMistake
import com.example.ui.theme.AmiriFontFamily

private val FathaColor = Color(0xFF0B6E4F)
private val DammaColor = Color(0xFFB57C14)
private val KasraColor = Color(0xFF1F6FA5)
private val ShaddahColor = Color(0xFFBE4A2D)
private val SukunColor = Color(0xFF6B7B74)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ErrorCorrectorSheet(
    mistakes: List<RecitationMistake>,
    onResolveMistake: (String) -> Unit,
    onClearResolved: () -> Unit,
    onClearAll: () -> Unit,
    onListenMistakeAyah: (Int, String, Int) -> Unit = { _, _, _ -> },
    onPracticeMistakeAyah: (Int, Int) -> Unit = { _, _ -> },
    onReportCorrectReading: (RecitationMistake) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCategory by remember { mutableStateOf<ErrorCategory?>(null) }
    var pendingConsentMistake by remember { mutableStateOf<RecitationMistake?>(null) }

    val filtered = remember(mistakes, selectedCategory) {
        if (selectedCategory == null) mistakes
        else mistakes.filter { it.categoryEnum() == selectedCategory }
    }
    val hasResolved = mistakes.any { it.resolved }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        imageVector = Icons.Rounded.Spellcheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "مصحّح الأخطاء والتشكيل",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "${mistakes.count { !it.resolved }} أخطاء بانتظار المراجعة",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (mistakes.isNotEmpty()) {
                        TextButton(
                            onClick = if (hasResolved) onClearResolved else onClearAll,
                            modifier = Modifier.testTag("clear_mistakes_button")
                        ) {
                            Text(if (hasResolved) "مسح المصحح" else "مسح الكل")
                        }
                    }
                    if (hasResolved) {
                        IconButton(onClick = onClearAll) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "مسح كل الأخطاء"
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "إغلاق"
                        )
                    }
                }
            }

            // Color-coded tashkeel legend
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        TashkeelLegendDot("فتحة", FathaColor)
                        TashkeelLegendDot("ضمة", DammaColor)
                        TashkeelLegendDot("كسرة", KasraColor)
                        TashkeelLegendDot("شدّة/مدّ", ShaddahColor)
                        TashkeelLegendDot("سكون", SukunColor)
                    }
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "محرك صوت أندرويد المجاني يلتقط الحروف دون حركات؛ لذلك نلوّن لك التشكيل العثماني الصحيح لمراجعته وضبطه بدقة.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Category filter chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("الكل") }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedCategory == ErrorCategory.LETTER_SUBSTITUTION,
                        onClick = { selectedCategory = ErrorCategory.LETTER_SUBSTITUTION },
                        label = { Text("حروف") }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedCategory == ErrorCategory.HARAKAH_OR_MADD,
                        onClick = { selectedCategory = ErrorCategory.HARAKAH_OR_MADD },
                        label = { Text("مدّ وتشكيل") }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedCategory == ErrorCategory.SKIPPED,
                        onClick = { selectedCategory = ErrorCategory.SKIPPED },
                        label = { Text("نسيان") }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedCategory == ErrorCategory.EXTRA_WORD,
                        onClick = { selectedCategory = ErrorCategory.EXTRA_WORD },
                        label = { Text("زيادة") }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "ما شاء الله! لا توجد أخطاء مسجلة في هذا التصنيف",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "ابدأ التلاوة بالميكروفون وسيقوم المصحّح بتحليل الأخطاء تلقائياً.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { mistake ->
                        MistakeCard(
                            mistake = mistake,
                            onResolve = { onResolveMistake(mistake.id) },
                            onReportCorrect = { pendingConsentMistake = mistake },
                            onListen = {
                                onListenMistakeAyah(mistake.surahNumber, mistake.surahName, mistake.ayahNumber)
                            },
                            onPractice = {
                                onPracticeMistakeAyah(mistake.surahNumber, mistake.ayahNumber)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }

    pendingConsentMistake?.let { mistake ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingConsentMistake = null },
            title = { Text("حفظ العينة لتحسين الدقة") },
            text = {
                Text(
                    text = "بإذنك الصريح، سيتم حفظ مرجع الكلمة «${mistake.expectedWord}» محلياً على جهازك فقط ضمن بنك العينات المصحّحة (Hard-Negative Bank) لتحسين التطابق واختبارات التراجع دون رفع أي صوت خارج الجهاز.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReportCorrectReading(mistake)
                        pendingConsentMistake = null
                    },
                    modifier = Modifier.testTag("confirm_hard_negative_consent_button")
                ) {
                    Text("أوافق، احفظ محلياً")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConsentMistake = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun MistakeCard(
    mistake: RecitationMistake,
    onResolve: () -> Unit,
    onReportCorrect: () -> Unit,
    onListen: () -> Unit,
    onPractice: () -> Unit
) {
    val categoryLabel = when (mistake.categoryEnum()) {
        ErrorCategory.SKIPPED -> "نسيان كلمة"
        ErrorCategory.LETTER_SUBSTITUTION -> "خطأ حرفي"
        ErrorCategory.HARAKAH_OR_MADD -> "مدّ وتشكيل"
        ErrorCategory.EXTRA_WORD -> "كلمة زائدة"
        ErrorCategory.NEAR_MISS -> "نطق مقارب"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (mistake.resolved) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            1.dp,
            if (mistake.resolved) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "سورة ${mistake.surahName} • آية ${mistake.ayahNumber.toArabicDigits()}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = CircleShape,
                    color = if (mistake.resolved) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    }
                ) {
                    Text(
                        text = if (mistake.resolved) "تمّ التصحيح" else categoryLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (mistake.resolved) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Expected word with color-coded tashkeel vs spoken word
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = "الكلمة الصحيحة (بالتشكيل):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = buildColoredTashkeelText(mistake.expectedWord),
                        fontFamily = AmiriFontFamily,
                        fontSize = 28.sp,
                        lineHeight = 42.sp
                    )
                }
                if (mistake.spokenWord != "—") {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "ما نُطق:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = mistake.spokenWord,
                            fontFamily = AmiriFontFamily,
                            fontSize = 22.sp,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }

            Text(
                text = mistake.explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (!mistake.resolved) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onListen) {
                                Icon(
                                    imageVector = Icons.Rounded.Headphones,
                                    contentDescription = "الاستماع إلى الآية الصحيحة",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = onPractice) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "إعادة التسميع من هذه الآية",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        Button(
                            onClick = onResolve,
                            modifier = Modifier.testTag("resolve_mistake_button")
                        ) {
                            Text("تمّ التصحيح (+5 XP)")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onReportCorrect,
                            modifier = Modifier.testTag("report_correct_reading_button")
                        ) {
                            Text(
                                text = "قراءتي كانت صحيحة",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {}, enabled = false) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(" تمت المراجعة")
                    }
                }
            }
        }
    }
}

@Composable
private fun TashkeelLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun buildColoredTashkeelText(word: String) = buildAnnotatedString {
    for (ch in word) {
        val color = when (ch) {
            '\u064E', '\u064B' -> FathaColor
            '\u064F', '\u064C' -> DammaColor
            '\u0650', '\u064D' -> KasraColor
            '\u0651', '\u0653', '\u0670' -> ShaddahColor
            '\u0652' -> SukunColor
            else -> Color.Unspecified
        }
        if (color != Color.Unspecified) {
            withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) {
                append(ch)
            }
        } else {
            append(ch)
        }
    }
}
