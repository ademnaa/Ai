package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AzkarCatalog
import com.example.data.model.DhikrItem
import com.example.ui.components.drawIslamicMandalaRosette
import com.example.ui.components.toArabicDigits
import com.example.ui.theme.AmiriFontFamily

@Composable
fun AzkarScreen(
    openDuaKhatmInitially: Boolean = false,
    onDuaKhatmOpened: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedCategoryId by remember { mutableStateOf(AzkarCatalog.CAT_MORNING) }
    var showDuaKhatm by remember { mutableStateOf(openDuaKhatmInitially) }
    val counters = remember { mutableStateMapOf<String, Int>() }
    val context = LocalContext.current

    if (openDuaKhatmInitially && !showDuaKhatm) {
        showDuaKhatm = true
        onDuaKhatmOpened()
    }

    if (showDuaKhatm) {
        BackHandler { showDuaKhatm = false }
        DuaKhatmReaderScreen(
            onBack = { showDuaKhatm = false },
            onShare = {
                val fullText = buildString {
                    appendLine("دعاء ختم القرآن الكريم")
                    appendLine()
                    AzkarCatalog.duaKhatmAlQuranParagraphs.forEach {
                        appendLine(it)
                        appendLine()
                    }
                }
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, fullText)
                }
                context.startActivity(Intent.createChooser(share, "مشاركة دعاء ختم القرآن"))
            }
        )
        return
    }

    val items = remember(selectedCategoryId) {
        AzkarCatalog.itemsForCategory(selectedCategoryId)
    }
    val completedInCat = items.count { (counters[it.id] ?: 0) >= it.targetCount }
    val progress by animateFloatAsState(
        targetValue = if (items.isEmpty()) 0f else completedInCat.toFloat() / items.size.toFloat(),
        label = "azkar_progress"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("azkar_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "الأذكار والأدعية اليومية",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = "حصن المسلم الكامل • تعمل بلا إنترنت",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Luxury Emerald Gradient Hero Card: Full Dua Khatm Al-Quran
        item {
            val gold = MaterialTheme.colorScheme.secondary
            Surface(
                onClick = { showDuaKhatm = true },
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                border = BorderStroke(1.2.dp, gold.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1A664C), Color(0xFF0C3426))
                        ),
                        RoundedCornerShape(18.dp)
                    )
                    .drawBehind {
                        drawIslamicMandalaRosette(
                            center = Offset(size.width * 0.14f, size.height * 0.5f),
                            outerRadius = size.minDimension * 0.72f,
                            color = Color.White.copy(alpha = 0.08f),
                            strokePx = 1.dp.toPx()
                        )
                    }
                    .testTag("open_dua_khatm_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "دعاء ختم القرآن الكريم",
                            fontFamily = AmiriFontFamily,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "النص الكامل بالتشكيل • جاهز للقراءة والمشاركة",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.90f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = gold,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }

        // Category pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AzkarCatalog.categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.titleArabic) },
                        modifier = Modifier.testTag("azkar_cat_${cat.id}")
                    )
                }
            }
        }

        // Category completion bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "أتممت ${completedInCat.toArabicDigits()} من ${items.size.toArabicDigits()}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = { items.forEach { counters[it.id] = 0 } }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "إعادة تعيين العدادات",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainer
            )
        }

        items(items, key = { it.id }) { item ->
            DhikrCard(
                item = item,
                count = counters[item.id] ?: 0,
                onTap = {
                    val cur = counters[item.id] ?: 0
                    if (cur < item.targetCount) {
                        counters[item.id] = cur + 1
                    }
                },
                onReset = { counters[item.id] = 0 },
                onShare = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "${item.text}\n\n(${item.rewardOrSource})")
                    }
                    context.startActivity(Intent.createChooser(share, "مشاركة الذكر"))
                }
            )
        }
    }
}

@Composable
private fun DhikrCard(
    item: DhikrItem,
    count: Int,
    onTap: () -> Unit,
    onReset: () -> Unit,
    onShare: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isDone = count >= item.targetCount

    Surface(
        onClick = {
            if (!isDone) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onTap()
            }
        },
        shape = RoundedCornerShape(14.dp),
        color = if (isDone) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            if (isDone) 1.5.dp else 1.1.dp,
            if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = item.text,
                fontFamily = AmiriFontFamily,
                fontSize = 22.sp,
                lineHeight = 38.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Start
            )

            Text(
                text = item.rewardOrSource,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isDone) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "${count.toArabicDigits()} / ${item.targetCount.toArabicDigits()}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isDone) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (count > 0) {
                        IconButton(onClick = onReset) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "إعادة",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "مشاركة",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DuaKhatmReaderScreen(
    onBack: () -> Unit,
    onShare: () -> Unit
) {
    var fontSizeSp by remember { mutableFloatStateOf(24f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("dua_khatm_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
            }
            Text(
                text = "دعاء ختم القرآن",
                fontFamily = AmiriFontFamily,
                fontSize = 22.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { fontSizeSp = (fontSizeSp - 2f).coerceAtLeast(18f) }) {
                    Icon(Icons.Rounded.TextDecrease, contentDescription = "تصغير الخط")
                }
                IconButton(onClick = { fontSizeSp = (fontSizeSp + 2f).coerceAtMost(34f) }) {
                    Icon(Icons.Rounded.TextIncrease, contentDescription = "تكبير الخط")
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = "مشاركة الدعاء")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                    fontFamily = AmiriFontFamily,
                    fontSize = (fontSizeSp + 2f).sp,
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            items(AzkarCatalog.duaKhatmAlQuranParagraphs) { paragraph ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = paragraph,
                        fontFamily = AmiriFontFamily,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.85f).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
