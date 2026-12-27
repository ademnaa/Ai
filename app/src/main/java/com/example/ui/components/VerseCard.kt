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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Ayah
import com.example.data.model.AyahWord
import com.example.data.model.RecitationMode
import com.example.data.model.RevelationType
import com.example.data.model.SurahInfo
import com.example.data.model.WordState
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.LocalRecitationColors

@Composable
fun SurahOrnamentalBanner(
    surah: SurahInfo,
    isOffline: Boolean,
    showBismillah: Boolean,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_surah_banner)
    } else {
        null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primary,
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Bold architectural gold/secondary start stripe
                Box(
                    modifier = Modifier
                        .size(width = 7.dp, height = 112.dp)
                        .background(MaterialTheme.colorScheme.secondary)
                )
                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    AsyncImage(
                        model = R.drawable.img_surah_banner,
                        contentDescription = stringResource(R.string.cd_surah_banner),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.28f)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.Center
                    ) {
                        val revText = if (surah.revelationType == RevelationType.MECCAN) {
                            stringResource(R.string.revelation_meccan)
                        } else {
                            stringResource(R.string.revelation_medinan)
                        }
                        val countText = if (surah.verseCount in 3..10) {
                            stringResource(R.string.surah_verses_count, surah.verseCount)
                        } else {
                            stringResource(R.string.surah_verses_count_singular, surah.verseCount)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "سُورَةُ ${surah.nameArabic}",
                                fontFamily = AmiriFontFamily,
                                fontSize = 31.sp,
                                lineHeight = 40.sp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            if (isOffline) {
                                Icon(
                                    imageVector = Icons.Rounded.OfflinePin,
                                    contentDescription = stringResource(R.string.badge_offline),
                                    tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondary
                            ) {
                                Text(
                                    text = revText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }
        }

        if (showBismillah) {
            Text(
                text = stringResource(R.string.bismillah),
                fontFamily = AmiriFontFamily,
                fontSize = 26.sp,
                lineHeight = 44.sp,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AyahCard(
    ayah: Ayah,
    ayahIndex: Int,
    isActive: Boolean,
    mode: RecitationMode,
    fontSizeSp: Float,
    onAyahClick: () -> Unit,
    onWordClick: (wordIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalRecitationColors.current
    val borderColor by animateColorAsState(
        targetValue = when {
            ayah.isCompleted -> semanticColors.matchedWord.copy(alpha = 0.55f)
            isActive -> semanticColors.activeCardBorder
            else -> semanticColors.cardBorder
        },
        animationSpec = tween(260),
        label = "ayah_card_border"
    )

    Surface(
        onClick = onAyahClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(if (isActive) 1.6.dp else 1.dp, borderColor),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                if (isActive || ayah.isCompleted) {
                    val accent = if (ayah.isCompleted) semanticColors.matchedWord else semanticColors.currentUnderline
                    drawRect(
                        color = accent,
                        topLeft = Offset(size.width - 5.dp.toPx(), 0f),
                        size = androidx.compose.ui.geometry.Size(5.dp.toPx(), size.height)
                    )
                }
            }
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card header: ayah ornamental number badge + completion/hint chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AyahNumberMedallion(
                    number = ayah.number,
                    isCompleted = ayah.isCompleted,
                    isActive = isActive
                )

                if (ayah.isCompleted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = semanticColors.matchedWord,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "مكتملة",
                            style = MaterialTheme.typography.labelMedium,
                            color = semanticColors.matchedWord
                        )
                    }
                } else if (isActive && mode == RecitationMode.MEMORIZATION) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.memorization_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quranic word stream with natural RTL FlowRow wrapping
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.Start),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ayah.words.forEach { word ->
                    RecitationWordChip(
                        word = word,
                        mode = mode,
                        fontSizeSp = fontSizeSp,
                        isActiveAyah = isActive,
                        onClick = { onWordClick(word.index) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AyahNumberMedallion(
    number: Int,
    isCompleted: Boolean,
    isActive: Boolean
) {
    val bgColor = when {
        isCompleted -> MaterialTheme.colorScheme.primary
        isActive -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val textColor = when {
        isCompleted -> MaterialTheme.colorScheme.onPrimary
        isActive -> MaterialTheme.colorScheme.onSecondary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(
                width = 1.dp,
                color = if (isCompleted || isActive) bgColor else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = number.toArabicDigits(),
            style = MaterialTheme.typography.labelLarge,
            color = textColor
        )
    }
}

@Composable
private fun RecitationWordChip(
    word: AyahWord,
    mode: RecitationMode,
    fontSizeSp: Float,
    isActiveAyah: Boolean,
    onClick: () -> Unit
) {
    val semantic = LocalRecitationColors.current

    val isHidden = mode == RecitationMode.MEMORIZATION &&
        (word.state == WordState.PENDING || word.state == WordState.CURRENT)
    val isCurrentHidden = isHidden && word.state == WordState.CURRENT && isActiveAyah

    val textColor by animateColorAsState(
        targetValue = when (word.state) {
            WordState.MATCHED -> semantic.matchedWord
            WordState.MISSED -> semantic.missedWord
            WordState.HINTED -> semantic.hintedWord
            WordState.CURRENT -> MaterialTheme.colorScheme.onSurface
            WordState.PENDING -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(220),
        label = "word_color"
    )

    val bgColor by animateColorAsState(
        targetValue = when {
            isCurrentHidden -> semantic.currentWordBg.copy(alpha = 0.16f)
            isHidden -> Color.Transparent
            word.state == WordState.MATCHED -> semantic.matchedBg
            word.state == WordState.MISSED -> semantic.missedBg
            word.state == WordState.HINTED -> semantic.hintedBg
            word.state == WordState.CURRENT && isActiveAyah -> semantic.currentWordBg
            else -> Color.Transparent
        },
        animationSpec = tween(220),
        label = "word_bg"
    )

    val isClickable = isHidden || word.state == WordState.MISSED || word.state == WordState.HINTED

    val underlineColor = when {
        word.state == WordState.MISSED -> semantic.missedWord
        isCurrentHidden -> semantic.currentUnderline
        isHidden && isActiveAyah -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.42f)
        isHidden -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        word.state == WordState.CURRENT && isActiveAyah -> semantic.currentUnderline
        else -> Color.Transparent
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .drawBehind {
                if (underlineColor != Color.Transparent) {
                    val strokePx = when {
                        word.state == WordState.MISSED -> 2.2.dp.toPx()
                        word.state == WordState.CURRENT && isActiveAyah -> 2.4.dp.toPx()
                        else -> 1.3.dp.toPx()
                    }
                    val y = if (isHidden) size.height * 0.78f else size.height - 2.dp.toPx()
                    drawLine(
                        color = underlineColor,
                        start = Offset(4.dp.toPx(), y),
                        end = Offset(size.width - 4.dp.toPx(), y),
                        strokeWidth = strokePx,
                        pathEffect = if (word.state == WordState.MISSED) {
                            PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        } else {
                            null
                        }
                    )
                }
            }
            .then(
                if (isClickable) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(horizontal = if (isHidden) 6.dp else 5.dp, vertical = 2.dp)
            .widthIn(min = if (isHidden) 44.dp else 0.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = word.text,
            fontFamily = AmiriFontFamily,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.65f).sp,
            color = textColor,
            modifier = when {
                isCurrentHidden -> Modifier.alpha(0.08f)
                isHidden -> Modifier.alpha(0f)
                else -> Modifier
            }
        )
    }
}

fun Int.toArabicDigits(): String = toString().toArabicDigits()

fun String.toArabicDigits(): String {
    val arabic = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    return map { ch ->
        if (ch in '0'..'9') arabic[ch - '0'] else ch
    }.joinToString("")
}
