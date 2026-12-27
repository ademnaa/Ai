package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioPlaybackState
import com.example.audio.RecitersCatalog
import com.example.data.model.WordMeaningsCatalog
import com.example.ui.TafsirSheetState
import com.example.ui.theme.AmiriFontFamily

@Composable
fun MiniAudioPlayerBar(
    audioState: AudioPlaybackState,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible = audioState !is AudioPlaybackState.Idle) {
        val label = when (audioState) {
            is AudioPlaybackState.Loading -> "جاري التحميل: ${audioState.label}"
            is AudioPlaybackState.Playing -> {
                val rep = when {
                    audioState.remainingRepeats < 0 -> " • تكرار"
                    audioState.remainingRepeats > 0 -> " • متبقي ${audioState.remainingRepeats}"
                    else -> ""
                }
                val spd = if (audioState.speed != 1.0f) " • ${audioState.speed}×" else ""
                audioState.label + rep + spd
            }
            is AudioPlaybackState.WaitingForRecite -> "${audioState.label} (${audioState.secondsRemaining}ث)"
            is AudioPlaybackState.Paused -> "متوقف مؤقتاً: ${audioState.label}"
            is AudioPlaybackState.Error -> audioState.message
            AudioPlaybackState.Idle -> ""
        }

        val isWaiting = audioState is AudioPlaybackState.WaitingForRecite
        val isError = audioState is AudioPlaybackState.Error
        val isOfflineLocal = (audioState as? AudioPlaybackState.Playing)?.isOfflineLocal == true

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = when {
                isError -> MaterialTheme.colorScheme.tertiary
                isWaiting -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.surfaceContainerLowest
            },
            border = BorderStroke(
                1.2.dp,
                when {
                    isError -> MaterialTheme.colorScheme.tertiary
                    isWaiting -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.primary
                }
            ),
            shadowElevation = 0.dp,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("mini_audio_player_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val contentTint = when {
                    isError -> MaterialTheme.colorScheme.onTertiary
                    isWaiting -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }

                when (audioState) {
                    is AudioPlaybackState.Loading -> CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    is AudioPlaybackState.WaitingForRecite -> Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    else -> Icon(
                        imageVector = if (isOfflineLocal) Icons.Rounded.OfflinePin else Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = if (isError) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = contentTint,
                    modifier = Modifier.weight(1f)
                )

                if (audioState is AudioPlaybackState.Playing ||
                    audioState is AudioPlaybackState.Paused ||
                    audioState is AudioPlaybackState.WaitingForRecite
                ) {
                    IconButton(onClick = onTogglePause) {
                        Icon(
                            imageVector = if (audioState is AudioPlaybackState.Playing) {
                                Icons.Rounded.Pause
                            } else {
                                Icons.Rounded.PlayArrow
                            },
                            contentDescription = "تشغيل / إيقاف مؤقت",
                            tint = contentTint
                        )
                    }
                }
                IconButton(onClick = onStop) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "إيقاف الصوت",
                        tint = contentTint
                    )
                }
            }
        }
    }
}

/**
 * Clean Tafsir & Word Meanings Drawer that opens smoothly over the Mushaf page without leaving it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TafsirBottomSheet(
    state: TafsirSheetState,
    onPlayAyah: (Int, String, Int) -> Unit,
    onRetry: () -> Unit,
    onPreviousAyah: (() -> Unit)? = null,
    onNextAyah: (() -> Unit)? = null,
    onSaveNoteBookmark: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeSubTab by remember { mutableIntStateOf(0) }
    val wordMeanings = remember(state.surahNumber, state.ayahNumber) {
        WordMeaningsCatalog.meaningsForAyah(state.surahNumber, state.ayahNumber)
    }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "التفسير ومعاني الكلمات",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "سورة ${state.surahName} • آية ${state.ayahNumber.toArabicDigits()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Row {
                    if (onPreviousAyah != null) {
                        IconButton(onClick = onPreviousAyah) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "الآية السابقة")
                        }
                    }
                    if (onNextAyah != null) {
                        IconButton(onClick = onNextAyah) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "الآية التالية")
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                    }
                }
            }

            if (state.ayahText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.ayahText,
                        fontFamily = AmiriFontFamily,
                        fontSize = 22.sp,
                        lineHeight = 36.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            SecondaryTabRow(selectedTabIndex = activeSubTab) {
                Tab(
                    selected = activeSubTab == 0,
                    onClick = { activeSubTab = 0 },
                    text = { Text("التفسير الميسّر") }
                )
                Tab(
                    selected = activeSubTab == 1,
                    onClick = { activeSubTab = 1 },
                    text = {
                        Text(
                            if (wordMeanings.isNotEmpty()) {
                                "معاني الكلمات (${wordMeanings.size.toArabicDigits()})"
                            } else {
                                "معاني الكلمات"
                            }
                        )
                    }
                )
            }

            if (activeSubTab == 0) {
                when {
                    state.isLoading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.size(10.dp))
                            Text("جاري جلب التفسير...")
                        }
                    }

                    state.errorMessage != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(state.errorMessage, color = MaterialTheme.colorScheme.tertiary)
                            OutlinedButton(onClick = onRetry) { Text("إعادة المحاولة") }
                        }
                    }

                    state.result != null -> {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.height(190.dp)
                        ) {
                            item {
                                Text(
                                    text = state.result.tafsirText,
                                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            item {
                                Text(
                                    text = "المصدر: ${state.result.sourceName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                if (wordMeanings.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "معاني الكلمات المفردة المدمجة تغطي حالياً الفاتحة، آية الكرسي، وقصار السور الشائعة.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "يمكنك الاطلاع على المعنى الكامل للآية من تبويب التفسير الميسّر.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(190.dp)
                    ) {
                        items(wordMeanings) { entry ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = entry.wordArabic,
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = entry.meaningArabic,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onPlayAyah(state.surahNumber, state.surahName, state.ayahNumber) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Headphones, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("استماع للآية")
                }
                if (onSaveNoteBookmark != null) {
                    OutlinedButton(
                        onClick = onSaveNoteBookmark,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("حفظ")
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewReferencesSheet(
    surahName: String,
    activeAyahNumber: Int,
    selectedReciterId: String,
    speechSensitivityLevel: Int,
    onSelectReciter: (String) -> Unit,
    onSelectSensitivity: (Int) -> Unit,
    onPlayCurrentAyah: (Int) -> Unit,
    onPlayFullSurah: () -> Unit,
    onOpenTafsir: () -> Unit,
    onOpenTrainer: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var repeatChoice by remember { mutableIntStateOf(3) }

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
                    Text("مراجع المراجعة والسمع", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "سورة $surahName • الآية ${activeAyahNumber.toArabicDigits()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                }
            }

            // Speech hearing sensitivity
            Text("حساسية سمع الميكروفون أثناء التسميع", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = listOf(1 to "مرن للمدّ والوقف", 0 to "متوازن", 2 to "سريع ودقيق")
                options.forEach { (level, title) ->
                    FilterChip(
                        selected = speechSensitivityLevel == level,
                        onClick = { onSelectSensitivity(level) },
                        label = { Text(title, maxLines = 1) }
                    )
                }
            }

            // Reciter selection
            Text("اختر القارئ المرجعي", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RecitersCatalog.reciters, key = { it.id }) { reciter ->
                    FilterChip(
                        selected = reciter.id == selectedReciterId,
                        onClick = { onSelectReciter(reciter.id) },
                        label = { Text(reciter.nameArabic) }
                    )
                }
            }

            // Repeat counter for memorization
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("تكرار الآية للحفظ:", style = MaterialTheme.typography.labelLarge)
                listOf(1 to "١×", 3 to "٣×", 5 to "٥×", 0 to "مستمر").forEach { (count, label) ->
                    FilterChip(
                        selected = repeatChoice == count,
                        onClick = { repeatChoice = count },
                        label = { Text(label) }
                    )
                }
            }

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onPlayCurrentAyah(repeatChoice)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("play_current_ayah_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("استمع للآية", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onPlayFullSurah()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("play_full_surah_button")
                ) {
                    Icon(Icons.Rounded.Headphones, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("السورة كاملة", maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenTrainer()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_trainer_button")
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("مدرّب التكرار الذكي", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenTafsir()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_tafsir_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("التفسير والمعاني", maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
