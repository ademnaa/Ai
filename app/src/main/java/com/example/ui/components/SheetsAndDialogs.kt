package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.RevelationType
import com.example.data.model.SurahCatalog
import com.example.data.model.SurahInfo
import com.example.speech.ArabicNormalizer
import com.example.ui.HintTarget
import com.example.ui.theme.AmiriFontFamily

private enum class SurahFilter {
    ALL, MECCAN, MEDINAN, JUZ_AMMA, OFFLINE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurahPickerSheet(
    currentSurahNumber: Int,
    cachedSurahNumbers: Set<Int>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSurahSelected: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedFilter by remember { mutableStateOf(SurahFilter.ALL) }

    val filteredSurahs = remember(searchQuery, selectedFilter, cachedSurahNumbers) {
        val base = when (selectedFilter) {
            SurahFilter.ALL -> SurahCatalog.allSurahs
            SurahFilter.MECCAN -> SurahCatalog.allSurahs.filter { it.revelationType == RevelationType.MECCAN }
            SurahFilter.MEDINAN -> SurahCatalog.allSurahs.filter { it.revelationType == RevelationType.MEDINAN }
            SurahFilter.JUZ_AMMA -> SurahCatalog.allSurahs.filter { it.number >= 78 }
            SurahFilter.OFFLINE -> SurahCatalog.allSurahs.filter { it.number in cachedSurahNumbers }
        }
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            base
        } else {
            val normalizedQ = ArabicNormalizer.normalize(q).removePrefix("ال")
            base.filter { info ->
                val normalizedName = ArabicNormalizer.normalize(info.nameArabic)
                normalizedName.contains(ArabicNormalizer.normalize(q)) ||
                    (normalizedQ.isNotEmpty() && normalizedName.removePrefix("ال").contains(normalizedQ)) ||
                    info.nameArabic.contains(q) ||
                    info.number.toString() == q
            }
        }
    }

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
                Column {
                    Text(
                        text = stringResource(R.string.picker_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.picker_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close)
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.picker_search_hint),
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("surah_search_input")
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = selectedFilter == SurahFilter.ALL,
                        onClick = { selectedFilter = SurahFilter.ALL },
                        label = { Text(stringResource(R.string.filter_all)) },
                        modifier = Modifier.testTag("filter_all_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == SurahFilter.JUZ_AMMA,
                        onClick = { selectedFilter = SurahFilter.JUZ_AMMA },
                        label = { Text(stringResource(R.string.filter_juz_amma)) },
                        modifier = Modifier.testTag("filter_juz_amma_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == SurahFilter.MECCAN,
                        onClick = { selectedFilter = SurahFilter.MECCAN },
                        label = { Text(stringResource(R.string.filter_meccan)) },
                        modifier = Modifier.testTag("filter_meccan_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == SurahFilter.MEDINAN,
                        onClick = { selectedFilter = SurahFilter.MEDINAN },
                        label = { Text(stringResource(R.string.filter_medinan)) },
                        modifier = Modifier.testTag("filter_medinan_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == SurahFilter.OFFLINE,
                        onClick = { selectedFilter = SurahFilter.OFFLINE },
                        label = { Text(stringResource(R.string.filter_offline)) },
                        modifier = Modifier.testTag("filter_offline_chip")
                    )
                }
            }

            if (filteredSurahs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.picker_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredSurahs, key = { it.number }) { surah ->
                        SurahPickerRow(
                            surah = surah,
                            isSelected = surah.number == currentSurahNumber,
                            isOfflineAvailable = surah.number in cachedSurahNumbers,
                            onClick = {
                                onSurahSelected(surah.number)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SurahPickerRow(
    surah: SurahInfo,
    isSelected: Boolean,
    isOfflineAvailable: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("surah_item_${surah.number}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = surah.number.toArabicDigits(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }

                Column {
                    Text(
                        text = "سورة ${surah.nameArabic}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val rev = if (surah.revelationType == RevelationType.MECCAN) {
                        stringResource(R.string.revelation_meccan)
                    } else {
                        stringResource(R.string.revelation_medinan)
                    }
                    val verseLabel = if (surah.verseCount in 3..10) {
                        stringResource(R.string.surah_verses_count, surah.verseCount)
                    } else {
                        stringResource(R.string.surah_verses_count_singular, surah.verseCount)
                    }
                    Text(
                        text = "$rev • $verseLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            } else if (isOfflineAvailable) {
                Icon(
                    imageVector = Icons.Rounded.OfflinePin,
                    contentDescription = stringResource(R.string.badge_offline),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.CloudDownload,
                    contentDescription = stringResource(R.string.badge_online),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun WordHintDialog(
    target: HintTarget,
    onRevealWord: () -> Unit,
    onMarkMatched: () -> Unit,
    onReportCorrectReading: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val firstLetter = remember(target.word.text) {
        ArabicNormalizer.firstLetterHint(target.word.text)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lightbulb,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        },
        title = {
            Text(
                text = stringResource(R.string.word_hint_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.word_first_letter_hint, firstLetter),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = target.word.text,
                        fontFamily = AmiriFontFamily,
                        fontSize = 30.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                    )
                }
                if (onReportCorrectReading != null && (target.word.state == com.example.data.model.WordState.MISSED ||
                    target.word.state == com.example.data.model.WordState.HINTED)) {
                    TextButton(
                        onClick = onReportCorrectReading,
                        modifier = Modifier.testTag("hint_report_correct_button")
                    ) {
                        Text(
                            text = "قراءتي كانت صحيحة (حفظ للتحسين)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onMarkMatched,
                modifier = Modifier.testTag("hint_skip_word_button")
            ) {
                Text(text = stringResource(R.string.action_mark_correct))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onRevealWord,
                modifier = Modifier.testTag("hint_reveal_word_button")
            ) {
                Text(text = stringResource(R.string.action_reveal_word))
            }
        }
    )
}

@Composable
fun DailyGoalDialog(
    currentGoal: Int,
    totalRead: Int,
    fontSizeSp: Float,
    onSaveGoal: (Int) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedGoal by remember(currentGoal) { mutableIntStateOf(currentGoal) }
    val presets = listOf(10, 20, 30, 50)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.daily_goal_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = stringResource(R.string.daily_goal_dialog_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { goalOption ->
                        FilterChip(
                            selected = selectedGoal == goalOption,
                            onClick = { selectedGoal = goalOption },
                            label = {
                                Text(
                                    text = "$goalOption",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.font_size_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "${fontSizeSp.toInt()} pt",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = fontSizeSp,
                        onValueChange = onFontSizeChange,
                        valueRange = 22f..36f,
                        steps = 6
                    )
                }

                Text(
                    text = stringResource(R.string.daily_goal_total_read, totalRead),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveGoal(selectedGoal)
                    onDismiss()
                },
                modifier = Modifier.testTag("save_daily_goal_button")
            ) {
                Text(text = stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
fun SurahCompletedBanner(
    surahName: String,
    onReplaySurah: () -> Unit,
    onNextSurah: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = stringResource(R.string.surah_completed_title, surahName),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.surah_completed_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                OutlinedButton(
                    onClick = onReplaySurah,
                    modifier = Modifier.testTag("replay_surah_button")
                ) {
                    Text(text = stringResource(R.string.surah_replay_action))
                }
                FilledTonalButton(
                    onClick = onNextSurah,
                    modifier = Modifier.testTag("next_surah_button")
                ) {
                    Text(text = stringResource(R.string.surah_next_action))
                }
            }
        }
    }
}

@Composable
fun MicPermissionRationaleDialog(
    onGrantClick: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = stringResource(R.string.mic_permission_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = stringResource(R.string.mic_permission_message),
                style = MaterialTheme.typography.bodyLarge
            )
        },
        confirmButton = {
            Button(
                onClick = onGrantClick,
                modifier = Modifier.testTag("grant_mic_permission_button")
            ) {
                Text(text = stringResource(R.string.action_allow_mic))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_close))
            }
        }
    )
}
