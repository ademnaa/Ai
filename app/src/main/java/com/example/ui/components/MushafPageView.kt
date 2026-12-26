package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Ayah
import com.example.data.model.RecitationMode
import com.example.data.model.SurahCatalog
import com.example.data.model.WordState
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.LocalRecitationColors

private data class MushafWordSpan(
    val ayahIndex: Int,
    val wordIndex: Int,
    val start: Int,
    val end: Int,
    val state: WordState,
    val isHidden: Boolean,
    val isActiveAyah: Boolean
)

private data class MushafMarkerSpan(
    val ayahIndex: Int,
    val start: Int,
    val end: Int
)

private data class MushafBlockContent(
    val text: AnnotatedString,
    val wordSpans: List<MushafWordSpan>,
    val markerSpans: List<MushafMarkerSpan>,
    val totalWords: Int
)

/**
 * Authentic continuous Madani Mushaf reading page.
 * Renders connected Arabic calligraphy in a single AnnotatedString flow per surah block
 * (no boxy per-word chips), supports tapping ANY word to jump straight there, hides words
 * smoothly in Memorization mode without breaking Arabic line flow, and flips pages by swipe.
 */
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
    val activeAyah = ayahs.getOrNull(activeAyahIndex) ?: ayahs.firstOrNull()
    val headerSurahName = activeAyah?.let { SurahCatalog.findByNumber(it.surahNumber).nameArabic } ?: "الفاتحة"
    val juzNumber = activeAyah?.juz ?: ayahs.firstOrNull()?.juz ?: 1

    val currentOnPrev by rememberUpdatedState(onPreviousPage)
    val currentOnNext by rememberUpdatedState(onNextPage)
    val swipeThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, goldColor.copy(alpha = 0.28f)),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(pageNumber) {
                var dragDelta = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragDelta = 0f },
                    onHorizontalDrag = { _, amount -> dragDelta += amount },
                    onDragEnd = {
                        // RTL Mushaf page turn: swipe finger left→right to go to next page
                        if (dragDelta > swipeThresholdPx && pageNumber < 604) {
                            currentOnNext()
                        } else if (dragDelta < -swipeThresholdPx && pageNumber > 1) {
                            currentOnPrev()
                        }
                        dragDelta = 0f
                    }
                )
            }
            .testTag("mushaf_page_surface")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Subtle authentic Mushaf running header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الجزء ${juzNumber.toArabicDigits()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = goldColor
                )
                Text(
                    text = "سورة $headerSurahName",
                    fontFamily = AmiriFontFamily,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = pageNumber.toArabicDigits(),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(
                thickness = 0.7.dp,
                color = goldColor.copy(alpha = 0.22f)
            )

            // Split page ayahs into contiguous surah blocks (important for shared pages like p.592!)
            val groupedBlocks = remember(ayahs) {
                buildList {
                    var i = 0
                    while (i < ayahs.size) {
                        val sNum = ayahs[i].surahNumber
                        val start = i
                        while (i < ayahs.size && ayahs[i].surahNumber == sNum) i++
                        add(Triple(sNum, start, i))
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                groupedBlocks.forEach { (surahNum, startIdx, endIdx) ->
                    val firstAyah = ayahs[startIdx]
                    val surahInfo = SurahCatalog.findByNumber(surahNum)
                    val isBlockActive = activeAyahIndex in startIdx until endIdx
                    val bringIntoViewRequester = remember(pageNumber, surahNum) { BringIntoViewRequester() }

                    LaunchedEffect(isBlockActive, pageNumber, startIdx) {
                        if (isBlockActive && startIdx > 0) {
                            bringIntoViewRequester.bringIntoView()
                        }
                    }

                    if (firstAyah.number == 1) {
                        MushafSurahRibbon(
                            nameArabic = surahInfo.nameArabic,
                            isActive = isBlockActive,
                            onClick = { onAyahSelected(startIdx) },
                            modifier = Modifier.bringIntoViewRequester(bringIntoViewRequester)
                        )
                        if (surahNum != 1 && surahNum != 9) {
                            Text(
                                text = stringResource(R.string.bismillah),
                                fontFamily = AmiriFontFamily,
                                fontSize = (fontSizeSp * 0.88f).sp,
                                lineHeight = (fontSizeSp * 1.55f).sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAyahSelected(startIdx) }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }

                    MushafContinuousBlock(
                        ayahs = ayahs,
                        startIdx = startIdx,
                        endIdx = endIdx,
                        activeAyahIndex = activeAyahIndex,
                        mode = mode,
                        fontSizeSp = fontSizeSp,
                        isShortSurah = surahInfo.verseCount <= 7 && firstAyah.number == 1,
                        onAyahSelected = onAyahSelected,
                        onWordClick = onWordClick
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            HorizontalDivider(
                thickness = 0.7.dp,
                color = goldColor.copy(alpha = 0.22f)
            )

            // Clean footer page flip controls (RTL: Right = previous page, Left = next page)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPreviousPage,
                    enabled = pageNumber > 1,
                    modifier = Modifier.testTag("mushaf_prev_page")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "الصفحة السابقة",
                        tint = if (pageNumber > 1) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                        }
                    )
                }

                Text(
                    text = "صفحة ${pageNumber.toArabicDigits()} من ٦٠٤",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                IconButton(
                    onClick = onNextPage,
                    enabled = pageNumber < 604,
                    modifier = Modifier.testTag("mushaf_next_page")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "الصفحة التالية",
                        tint = if (pageNumber < 604) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MushafContinuousBlock(
    ayahs: List<Ayah>,
    startIdx: Int,
    endIdx: Int,
    activeAyahIndex: Int,
    mode: RecitationMode,
    fontSizeSp: Float,
    isShortSurah: Boolean,
    onAyahSelected: (Int) -> Unit,
    onWordClick: (ayahIndex: Int, wordIndex: Int) -> Unit
) {
    val semantic = LocalRecitationColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val goldColor = MaterialTheme.colorScheme.secondary
    val primaryColor = MaterialTheme.colorScheme.primary

    val block = remember(ayahs, startIdx, endIdx, activeAyahIndex, mode, onSurface, semantic, goldColor, primaryColor) {
        val wordSpans = mutableListOf<MushafWordSpan>()
        val markerSpans = mutableListOf<MushafMarkerSpan>()
        var totalWords = 0

        val text = buildAnnotatedString {
            for (aIdx in startIdx until endIdx) {
                val ayah = ayahs[aIdx]
                val isActiveAyah = aIdx == activeAyahIndex

                ayah.words.forEachIndexed { wIdx, word ->
                    totalWords++
                    val isHidden = mode == RecitationMode.MEMORIZATION &&
                        (word.state == WordState.PENDING || word.state == WordState.CURRENT)

                    val fgColor = when {
                        isHidden -> Color.Transparent
                        word.state == WordState.MATCHED -> semantic.matchedWord
                        word.state == WordState.MISSED -> semantic.missedWord
                        word.state == WordState.HINTED -> semantic.hintedWord
                        word.state == WordState.CURRENT -> onSurface
                        else -> onSurface
                    }

                    val start = length
                    withStyle(SpanStyle(color = fgColor)) {
                        append(word.text)
                    }
                    val end = length

                    wordSpans.add(
                        MushafWordSpan(
                            ayahIndex = aIdx,
                            wordIndex = wIdx,
                            start = start,
                            end = end,
                            state = word.state,
                            isHidden = isHidden,
                            isActiveAyah = isActiveAyah
                        )
                    )
                    append(" ")
                }

                // Classic inline golden Ayah medallion ﴿١﴾ right in the flow of text
                val markerStart = length
                val markerColor = when {
                    ayah.isCompleted -> primaryColor
                    isActiveAyah -> goldColor
                    else -> goldColor.copy(alpha = 0.85f)
                }
                withStyle(
                    SpanStyle(
                        color = markerColor,
                        fontSize = (fontSizeSp * 0.78f).sp
                    )
                ) {
                    append("\uFD3F${ayah.number.toArabicDigits()}\uFD3E")
                }
                val markerEnd = length
                markerSpans.add(MushafMarkerSpan(aIdx, markerStart, markerEnd))

                if (aIdx < endIdx - 1) {
                    append(" ")
                }
            }
        }
        MushafBlockContent(text, wordSpans, markerSpans, totalWords)
    }

    var textLayoutResult by remember(block.text) { mutableStateOf<TextLayoutResult?>(null) }

    val textAlign = if (isShortSurah || block.totalWords < 18) {
        TextAlign.Center
    } else {
        TextAlign.Justify
    }

    val currentOnWordClick by rememberUpdatedState(onWordClick)
    val currentOnAyahSelected by rememberUpdatedState(onAyahSelected)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = block.text,
            style = TextStyle(
                fontFamily = AmiriFontFamily,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * 2.15f).sp,
                textAlign = textAlign,
                textDirection = TextDirection.Rtl,
                color = onSurface
            ),
            onTextLayout = { layout -> textLayoutResult = layout },
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val layout = textLayoutResult ?: return@drawBehind
                    val textLen = layout.layoutInput.text.length
                    if (textLen == 0) return@drawBehind

                    val hPad = 3.dp.toPx()
                    val vPad = 2.dp.toPx()
                    val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    val dashed = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)

                    for (span in block.wordSpans) {
                        val needsDraw = span.isHidden ||
                            span.state == WordState.CURRENT ||
                            span.state == WordState.MISSED ||
                            span.state == WordState.HINTED
                        if (!needsDraw) continue

                        val safeStart = span.start.coerceIn(0, textLen - 1)
                        val safeEnd = (span.end - 1).coerceIn(safeStart, textLen - 1)

                        // Group character boxes per line so wrapped words stay crisp in RTL
                        val lineBounds = mutableMapOf<Int, FloatArray>()
                        for (i in safeStart..safeEnd) {
                            val line = layout.getLineForOffset(i)
                            val box = layout.getBoundingBox(i)
                            val left = minOf(box.left, box.right)
                            val right = maxOf(box.left, box.right)
                            val top = minOf(box.top, box.bottom)
                            val bottom = maxOf(box.top, box.bottom)
                            val existing = lineBounds[line]
                            if (existing == null) {
                                lineBounds[line] = floatArrayOf(left, top, right, bottom)
                            } else {
                                existing[0] = minOf(existing[0], left)
                                existing[1] = minOf(existing[1], top)
                                existing[2] = maxOf(existing[2], right)
                                existing[3] = maxOf(existing[3], bottom)
                            }
                        }

                        for ((_, bounds) in lineBounds) {
                            val x = bounds[0] - hPad
                            val y = bounds[1] - vPad
                            val w = (bounds[2] - bounds[0]) + hPad * 2f
                            val h = (bounds[3] - bounds[1]) + vPad * 2f
                            if (w <= 2f || h <= 2f) continue

                            when {
                                span.isHidden -> {
                                    val pillColor = if (span.state == WordState.CURRENT) {
                                        semantic.currentWordBg
                                    } else {
                                        semantic.hiddenPill
                                    }
                                    val borderColor = if (span.state == WordState.CURRENT) {
                                        semantic.currentUnderline.copy(alpha = 0.7f)
                                    } else {
                                        semantic.hiddenPillBorder
                                    }
                                    // Slightly tighter vertical veil to match calm Tarteel look
                                    val veilTop = y + h * 0.14f
                                    val veilH = h * 0.72f
                                    drawRoundRect(
                                        color = pillColor,
                                        topLeft = Offset(x, veilTop),
                                        size = Size(w, veilH),
                                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = borderColor,
                                        topLeft = Offset(x, veilTop),
                                        size = Size(w, veilH),
                                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                                        style = Stroke(width = 0.8.dp.toPx())
                                    )
                                }

                                span.state == WordState.CURRENT -> {
                                    drawRoundRect(
                                        color = semantic.currentWordBg,
                                        topLeft = Offset(x, y + h * 0.1f),
                                        size = Size(w, h * 0.8f),
                                        cornerRadius = corner
                                    )
                                    val lineY = y + h * 0.9f
                                    drawLine(
                                        color = semantic.currentUnderline,
                                        start = Offset(x + 3.dp.toPx(), lineY),
                                        end = Offset(x + w - 3.dp.toPx(), lineY),
                                        strokeWidth = 2.dp.toPx()
                                    )
                                }

                                span.state == WordState.MISSED -> {
                                    drawRoundRect(
                                        color = semantic.missedBg,
                                        topLeft = Offset(x, y + h * 0.1f),
                                        size = Size(w, h * 0.8f),
                                        cornerRadius = corner
                                    )
                                    val lineY = y + h * 0.9f
                                    drawLine(
                                        color = semantic.missedWord,
                                        start = Offset(x + 2.dp.toPx(), lineY),
                                        end = Offset(x + w - 2.dp.toPx(), lineY),
                                        strokeWidth = 1.8.dp.toPx(),
                                        pathEffect = dashed
                                    )
                                }

                                span.state == WordState.HINTED -> {
                                    drawRoundRect(
                                        color = semantic.hintedBg,
                                        topLeft = Offset(x, y + h * 0.1f),
                                        size = Size(w, h * 0.8f),
                                        cornerRadius = corner
                                    )
                                }
                            }
                        }
                    }
                }
                .pointerInput(block) {
                    detectTapGestures { tapOffset ->
                        val layout = textLayoutResult ?: return@detectTapGestures
                        val rawOffset = layout.getOffsetForPosition(tapOffset)
                        val hitWord = block.wordSpans.firstOrNull { rawOffset in it.start..it.end }
                            ?: block.wordSpans.firstOrNull { (rawOffset - 1) in it.start until it.end }
                        if (hitWord != null) {
                            currentOnWordClick(hitWord.ayahIndex, hitWord.wordIndex)
                            return@detectTapGestures
                        }
                        val hitMarker = block.markerSpans.firstOrNull { rawOffset in it.start..it.end }
                            ?: block.markerSpans.firstOrNull { (rawOffset - 1) in it.start until it.end }
                        if (hitMarker != null) {
                            currentOnAyahSelected(hitMarker.ayahIndex)
                        }
                    }
                }
        )
    }
}

@Composable
private fun MushafSurahRibbon(
    nameArabic: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gold = MaterialTheme.colorScheme.secondary
    val primary = MaterialTheme.colorScheme.primary
    val borderColor = if (isActive) primary.copy(alpha = 0.65f) else gold.copy(alpha = 0.48f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isActive) 0.55f else 0.25f),
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.52f),
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isActive) 0.55f else 0.25f)
                    )
                )
            )
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        OrnamentDiamond(color = if (isActive) primary else gold)
        Text(
            text = "سُورَةُ $nameArabic",
            fontFamily = AmiriFontFamily,
            fontSize = 22.sp,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        OrnamentDiamond(color = if (isActive) primary else gold)
    }
}

@Composable
private fun OrnamentDiamond(color: Color) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .rotate(45f)
            .border(1.2.dp, color.copy(alpha = 0.75f), RoundedCornerShape(2.dp))
            .padding(2.dp)
            .background(color.copy(alpha = 0.45f), CircleShape)
    )
}
