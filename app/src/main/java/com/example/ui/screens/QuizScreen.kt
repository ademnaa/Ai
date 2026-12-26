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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.QuizScope
import com.example.data.model.QuizType
import com.example.ui.QuizSessionState
import com.example.ui.components.toArabicDigits
import com.example.ui.theme.AmiriFontFamily

@Composable
fun QuizScreen(
    quiz: QuizSessionState,
    currentSurahName: String,
    onSelectType: (QuizType) -> Unit,
    onSelectScope: (QuizScope) -> Unit,
    onStartQuiz: () -> Unit,
    onSelectOption: (Int) -> Unit,
    onNextQuestion: () -> Unit,
    onExitQuiz: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!quiz.isActive) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "اختبارات الحفظ والفهم",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "أسئلة فورية من القرآن الكريم كاملاً دون إنترنت",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Text(
                    text = "اختر نوع الاختبار",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuizTypeCard(
                        title = "أكمل الكلمة الناقصة",
                        subtitle = "اختر الكلمة الصحيحة لإتمام الآية الكريمة",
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
                        subtitle = "تعرّف على اسم السورة التي وردت فيها الآية",
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        selected = quiz.type == QuizType.IDENTIFY_SURAH,
                        onClick = { onSelectType(QuizType.IDENTIFY_SURAH) }
                    )
                }
            }

            item {
                Text(
                    text = "نطاق الأسئلة",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = quiz.scope == QuizScope.ALL_QURAN,
                        onClick = { onSelectScope(QuizScope.ALL_QURAN) },
                        label = { Text("القرآن كله") }
                    )
                    FilterChip(
                        selected = quiz.scope == QuizScope.JUZ_AMMA,
                        onClick = { onSelectScope(QuizScope.JUZ_AMMA) },
                        label = { Text("جزء عمّ") }
                    )
                    FilterChip(
                        selected = quiz.scope == QuizScope.CURRENT_SURAH,
                        onClick = { onSelectScope(QuizScope.CURRENT_SURAH) },
                        label = { Text(currentSurahName) }
                    )
                }
            }

            item {
                Button(
                    onClick = onStartQuiz,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_quiz_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("بدء اختبار من 5 أسئلة", style = MaterialTheme.typography.titleMedium)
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
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = if (isPerfect) "ما شاء الله! علامة كاملة!" else "أحسنت! نتيجة رائعة",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${quiz.correctCount.toArabicDigits()} من ${total.toArabicDigits()} إجابات صحيحة",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "+$earnedXp XP",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            OutlinedButton(onClick = onExitQuiz) {
                                Text("اختيار اختبار آخر")
                            }
                            Button(onClick = onStartQuiz) {
                                Text("إعادة الاختبار")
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
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "النقاط الصحيحة: ${quiz.correctCount.toArabicDigits()}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (quiz.currentIndex + 1).toFloat() / quiz.questions.size.coerceAtLeast(1) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                        )
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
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
                                    !answered -> MaterialTheme.colorScheme.surfaceContainerLow
                                    isCorrect -> MaterialTheme.colorScheme.primaryContainer
                                    isSelected && !isCorrect -> MaterialTheme.colorScheme.tertiaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f)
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
                                shape = RoundedCornerShape(16.dp),
                                color = bg,
                                border = BorderStroke(if (answered && (isCorrect || isSelected)) 1.5.dp else 1.dp, border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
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
                                shape = RoundedCornerShape(16.dp),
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
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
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
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
