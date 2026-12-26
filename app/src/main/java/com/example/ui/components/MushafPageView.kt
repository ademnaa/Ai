package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Ayah
import com.example.data.model.AyahWord
import com.example.data.model.RecitationMode
import com.example.data.model.SurahCatalog
import com.example.data.model.WordState
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.LocalRecitationColors

/**
 * Authentic Madani Mushaf-style continuous parchment page with ornate double gold frame,
 * Surah header ribbons, centered Bismillah, inline golden ayah rosettes ﴿١﴾,
 * live word-by-word coloring, and memorization mode blur.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MushafPageView(
    pageNumber: Int,
    ayahs: List<Ayah>,
    activeAyahIndex: Int,
    mode: RecitationMode,
    fontSizeSp: Float,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onAyahSelected: (Int) -> Unit,
    onWordClick: (ayahIndex: Int, wordIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val goldColor = MaterialTheme.colorScheme.secondary
    val leadAyah = ayahs.firstOrNull()
    val leadSurahName = leadAyah?.let { SurahCatalog.findByNumber(it.surahNumber).nameArabic } ?: "الفاتحة"
    val juzNumber = leadAyah?.juz ?: 1

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        border = BorderStroke(2.dp, goldColor.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth()
    ) {
        // Inner delicate ornamental border
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp)
                .border(
                    width = 0.9.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f),
                    shape = RoundedCornerShape(17.dp)
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Mushaf page top running header: Juz | Surah name
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الجزء ${juzNumber.toArabicDigits()}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "سورة $leadSurahName",
                        fontFamily = AmiriFontFamily,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = goldColor.copy(alpha = 0.35f)
                )

                // Continuous Mushaf page flow grouped by Surah headers when a new surah begins
                val groupedIndices = buildList {
                    var i = 0
                    while (i < ayahs.size) {
                        val surahNum = ayahs[i].surahNumber
                        val start = i
                        while (i < ayahs.size && ayahs[i].surahNumber == surahNum) {
                            i++
                        }
                        add(Triple(surahNum, start, i))
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    groupedIndices.forEach { (surahNum, startIdx, endIdx) ->
                        val firstInGroup = ayahs[startIdx]
                        val surahInfo = SurahCatalog.findByNumber(surahNum)

                        // Show ornamental surah title ribbon if Ayah 1 begins on this page
                        if (firstInGroup.number == 1) {
                            MushafSurahRibbon(nameArabic = surahInfo.nameArabic)
                            if (surahNum != 1 && surahNum != 9) {
                                Text(
                                    text = stringResource(R.string.bismillah),
                                    fontFamily = AmiriFontFamily,
                                    fontSize = (fontSizeSp * 0.92f).sp,
                                    lineHeight = (fontSizeSp * 1.55f).sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                )
                            }
                        }

                        // Continuous Quranic prose with inline golden ayah end rosettes
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (aIdx in startIdx until endIdx) {
                                val ayah = ayahs[aIdx]
                                val isActiveAyah = aIdx == activeAyahIndex

                                ayah.words.forEach { word ->
                                    MushafInlineWord(
                                        word = word,
                                        mode = mode,
                                        fontSizeSp = fontSizeSp,
                                        isActiveAyah = isActiveAyah,
                                        onClick = {
                                            if (word.state == WordState.MISSED || mode == RecitationMode.MEMORIZATION) {
                                                onWordClick(aIdx, word.index)
                                            } else {
                                                onAyahSelected(aIdx)
                                            }
                                        }
                                    )
                                }

                                // Ornate inline Ayah End Medallion ﴿١﴾
                                AyahEndRosette(
                                    number = ayah.number,
                                    isCompleted = ayah.isCompleted,
                                    isActive = isActiveAyah,
                                    onClick = { onAyahSelected(aIdx) }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = goldColor.copy(alpha = 0.35f)
                )

                // Mushaf page footer & flip controls (RTL: previous page is right, next page is left)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPreviousPage,
                        enabled = pageNumber > 1
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "الصفحة السابقة",
                            tint = if (pageNumber > 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, goldColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "صفحة ${pageNumber.toArabicDigits()} من ٦٠٤",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    IconButton(
                        onClick = onNextPage,
                        enabled = pageNumber < 604
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "الصفحة التالية",
                            tint = if (pageNumber < 604) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MushafSurahRibbon(nameArabic: String) {
    val gold = MaterialTheme.colorScheme.secondary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    )
                )
            )
            .border(1.dp, gold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "سُورَةُ $nameArabic",
            fontFamily = AmiriFontFamily,
            fontSize = 24.sp,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun MushafInlineWord(
    word: AyahWord,
    mode: RecitationMode,
    fontSizeSp: Float,
    isActiveAyah: Boolean,
    onClick: () -> Unit
) {
    val semantic = LocalRecitationColors.current
    val isHidden = mode == RecitationMode.MEMORIZATION &&
        (word.state == WordState.PENDING || word.state == WordState.CURRENT)

    val textColor by animateColorAsState(
        targetValue = when (word.state) {
            WordState.MATCHED -> semantic.matchedWord
            WordState.MISSED -> semantic.missedWord
            WordState.HINTED -> semantic.hintedWord
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(200),
        label = "mushaf_word_fg"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isHidden && word.state == WordState.CURRENT -> semantic.currentWordBg
            isHidden -> semantic.hiddenPill
            word.state == WordState.MATCHED -> semantic.matchedBg.copy(alpha = 0.45f)
            word.state == WordState.MISSED -> semantic.missedBg
            word.state == WordState.HINTED -> semantic.hintedBg
            word.state == WordState.CURRENT && isActiveAyah -> semantic.currentWordBg
            else -> Color.Transparent
        },
        animationSpec = tween(200),
        label = "mushaf_word_bg"
    )
    val underline = when {
        word.state == WordState.MISSED -> semantic.missedWord
        word.state == WordState.CURRENT && isActiveAyah -> semantic.currentUnderline
        else -> Color.Transparent
    }
    val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .drawBehind {
                if (underline != Color.Transparent) {
                    val y = size.height - 2.dp.toPx()
                    drawLine(
                        color = underline,
                        start = Offset(4.dp.toPx(), y),
                        end = Offset(size.width - 4.dp.toPx(), y),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = if (word.state == WordState.MISSED) {
                            PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                        } else null
                    )
                }
            }
            .clickable(onClick = onClick)
            .padding(horizontal = if (isHidden) 8.dp else 3.dp, vertical = 1.dp)
            .widthIn(min = if (isHidden) 42.dp else 0.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = word.text,
            fontFamily = AmiriFontFamily,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.65f).sp,
            color = textColor,
            modifier = when {
                isHidden && supportsBlur -> Modifier
                    .blur(11.dp)
                    .alpha(0.32f)
                isHidden -> Modifier.alpha(0f)
                else -> Modifier
            }
        )
    }
}

@Composable
private fun AyahEndRosette(
    number: Int,
    isCompleted: Boolean,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val gold = MaterialTheme.colorScheme.secondary
    val bg = when {
        isCompleted -> MaterialTheme.colorScheme.primaryContainer
        isActive -> MaterialTheme.colorScheme.secondaryContainer
        else -> gold.copy(alpha = 0.14f)
    }
    val fg = when {
        isCompleted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    Box(
        modifier = Modifier
            .padding(top = 6.dp, start = 2.dp, end = 2.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, if (isCompleted) MaterialTheme.colorScheme.primary else gold.copy(alpha = 0.65f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "﴿${number.toArabicDigits()}﴾",
            fontFamily = AmiriFontFamily,
            fontSize = 15.sp,
            color = fg
        )
    }
}
