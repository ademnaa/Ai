package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.SurahInfo
import com.example.data.model.WorshipLogic
import com.example.ui.theme.AmiriFontFamily
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Full-screen authentic scanned King Fahd Madani Mushaf viewer (604 pages, 100% offline from assets).
 * Supports RTL page turning, pinch-to-zoom & double-tap zoom, OLED dark-mode calligraphy inversion,
 * multiple bookmarks, Khatmah page-read tracking, and instant jump to live Voice Tracking mode.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RealMushafViewer(
    currentPage: Int,
    currentSurah: SurahInfo,
    bookmarkedPages: Set<Int>,
    readPages: Set<Int>,
    isDarkTheme: Boolean,
    onPageChanged: (Int) -> Unit,
    onToggleBookmark: (Int) -> Unit,
    onTogglePageRead: (Int) -> Unit,
    onOpenSurahPicker: () -> Unit,
    onSwitchToVoiceTracking: () -> Unit,
    onSwitchToCards: () -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeInitial = (currentPage.coerceIn(1, 604) - 1)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { 604 })
    val scope = rememberCoroutineScope()

    var showControls by remember { mutableStateOf(true) }
    var isZoomed by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var sliderPage by remember { mutableFloatStateOf(currentPage.toFloat()) }
    var isDraggingSlider by remember { mutableStateOf(false) }

    // Keep pager aligned when user jumps via Surah Picker, Juz tracker, or Bookmark sheet
    LaunchedEffect(currentPage) {
        val target = (currentPage.coerceIn(1, 604) - 1)
        if (pagerState.currentPage != target) {
            pagerState.scrollToPage(target)
        }
        if (!isDraggingSlider) {
            sliderPage = currentPage.toFloat()
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage + 1 }
            .distinctUntilChanged()
            .collect { page ->
                if (!isDraggingSlider) sliderPage = page.toFloat()
                onPageChanged(page)
            }
    }

    val activePage = pagerState.currentPage + 1
    val activeJuz = remember(activePage) { WorshipLogic.juzForPage(activePage) }
    val isBookmarked = activePage in bookmarkedPages
    val isRead = activePage in readPages

    // Warm authentic cream parchment in light mode; crisp OLED charcoal in dark mode
    val pageBackground = if (isDarkTheme) Color(0xFF0E1113) else Color(0xFFF9F4E8)
    val gold = MaterialTheme.colorScheme.secondary

    // Invert black calligraphy PNG into warm soft ivory (#ECE6D9) in OLED Dark Mode
    val darkInvertFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.92f, 0f, 0f, 0f, 236f,
                    0f, -0.90f, 0f, 0f, 231f,
                    0f, 0f, -0.86f, 0f, 220f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackground)
            .testTag("real_mushaf_viewer")
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isZoomed,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { pageIdx ->
            val pageNum = pageIdx + 1
            val fileName = remember(pageNum) { "page%03d.png".format(pageNum) }
            val assetUri = remember(fileName) { "file:///android_asset/mushaf_pages/$fileName" }
            val context = LocalContext.current

            var scale by remember(pageNum) { mutableFloatStateOf(1f) }
            var offsetX by remember(pageNum) { mutableFloatStateOf(0f) }
            var offsetY by remember(pageNum) { mutableFloatStateOf(0f) }

            LaunchedEffect(scale, pageIdx == pagerState.currentPage) {
                if (pageIdx == pagerState.currentPage) {
                    isZoomed = scale > 1.04f
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(pageBackground)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Subtle authentic running header directly on the Mushaf sheet
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الجزء ${WorshipLogic.juzForPage(pageNum).toArabicDigits()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = gold.copy(alpha = 0.85f)
                    )
                    Text(
                        text = if (pageNum == activePage) "سورة ${currentSurah.nameArabic}" else "المصحف الشريف",
                        fontFamily = AmiriFontFamily,
                        fontSize = 16.sp,
                        color = if (isDarkTheme) Color(0xFFDCD6C9) else Color(0xFF2B241A)
                    )
                    Text(
                        text = pageNum.toArabicDigits(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = gold.copy(alpha = 0.85f)
                    )
                }

                // Real King Fahd Madani Mushaf Calligraphy Image
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .pointerInput(pageNum) {
                            detectTapGestures(
                                onTap = { showControls = !showControls },
                                onDoubleTap = {
                                    if (scale > 1.2f) {
                                        scale = 1f
                                        offsetX = 0f
                                        offsetY = 0f
                                    } else {
                                        scale = 2.0f
                                    }
                                }
                            )
                        }
                        .pointerInput(pageNum) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 3f)
                                if (newScale > 1.02f) {
                                    val maxOffsetX = (size.width * (newScale - 1f)) / 2f
                                    val maxOffsetY = (size.height * (newScale - 1f)) / 2f
                                    offsetX = (offsetX + pan.x).coerceIn(-maxOffsetX, maxOffsetX)
                                    offsetY = (offsetY + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                    scale = newScale
                                } else {
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(assetUri)
                            .crossfade(120)
                            .build(),
                        contentDescription = "صفحة المصحف الشريف رقم $pageNum",
                        contentScale = ContentScale.Fit,
                        colorFilter = if (isDarkTheme) darkInvertFilter else null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offsetX
                                translationY = offsetY
                            }
                    )
                }

                // Tiny classic page indicator dot row at bottom
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (pageNum in readPages) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "صفحة مقروءة",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = "${pageNum.toArabicDigits()} / ٦٠٤",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDarkTheme) Color(0xFF9EA6A3) else Color(0xFF7B6F5B)
                    )
                }
            }
        }

        // Top floating translucent control bar (appears/hides on tap!)
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Surah & Page selector pill
                    Surface(
                        onClick = onOpenSurahPicker,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .height(48.dp)
                            .testTag("real_mushaf_surah_picker")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = currentSurah.nameArabic,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "• ج${activeJuz.toArabicDigits()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = gold
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "اختيار السورة",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onTogglePageRead(activePage) },
                            modifier = Modifier.testTag("mark_page_read_button")
                        ) {
                            Icon(
                                imageVector = if (isRead) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                                contentDescription = if (isRead) "إلغاء تحديد كمقروءة" else "تحديد الصفحة كمقروءة",
                                tint = if (isRead) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = { onToggleBookmark(activePage) },
                            modifier = Modifier.testTag("bookmark_page_button")
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isBookmarked) "إزالة العلامة" else "حفظ علامة مرجعية",
                                tint = if (isBookmarked) gold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("real_mushaf_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = "تبديل الوضع الليلي",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom floating scrubber & mode switch bar
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "ص ${sliderPage.toInt().toArabicDigits()}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Slider(
                            value = sliderPage,
                            onValueChange = {
                                isDraggingSlider = true
                                sliderPage = it
                            },
                            onValueChangeFinished = {
                                isDraggingSlider = false
                                val targetPage = sliderPage.toInt().coerceIn(1, 604)
                                scope.launch { pagerState.scrollToPage(targetPage - 1) }
                                onPageChanged(targetPage)
                            },
                            valueRange = 1f..604f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "٦٠٤",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Switch directly to live Voice Tracking Recitation!
                        Surface(
                            onClick = onSwitchToVoiceTracking,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("switch_to_voice_tracking_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "التسميع الصوتي",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showBookmarksSheet = true },
                                modifier = Modifier.testTag("open_bookmarks_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmarks,
                                    contentDescription = "العلامات المرجعية",
                                    tint = gold,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            IconButton(
                                onClick = onSwitchToCards,
                                modifier = Modifier.testTag("switch_to_cards_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ViewAgenda,
                                    contentDescription = "عرض البطاقات",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBookmarksSheet) {
        BookmarksBottomSheet(
            bookmarkedPages = bookmarkedPages.sorted(),
            readCount = readPages.size,
            onJumpToPage = { p ->
                showBookmarksSheet = false
                scope.launch { pagerState.scrollToPage((p - 1).coerceIn(0, 603)) }
                onPageChanged(p)
            },
            onRemoveBookmark = onToggleBookmark,
            onDismiss = { showBookmarksSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookmarksBottomSheet(
    bookmarkedPages: List<Int>,
    readCount: Int,
    onJumpToPage: (Int) -> Unit,
    onRemoveBookmark: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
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
                Column {
                    Text(
                        text = "العلامات المرجعية",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "المقروء في الختمة الحالية: ${readCount.toArabicDigits()} من ٦٠٤ صفحة",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                }
            }

            if (bookmarkedPages.isEmpty()) {
                Text(
                    text = "لا توجد علامات محفوظة بعد. اضغط على أيقونة العلامة أعلى الصفحة لحفظ موضع قراءتك.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 28.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    items(bookmarkedPages, key = { it }) { page ->
                        val juz = WorshipLogic.juzForPage(page)
                        Surface(
                            onClick = { onJumpToPage(page) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bookmark,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Column {
                                        Text(
                                            text = "صفحة ${page.toArabicDigits()}",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "الجزء ${juz.toArabicDigits()}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { onRemoveBookmark(page) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "حذف العلامة",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
