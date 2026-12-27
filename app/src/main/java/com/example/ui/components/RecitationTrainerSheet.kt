package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.RecitersCatalog

/**
 * Smart Recitation Trainer sheet:
 * - Repeat a single ayah or ayah range (`fromAyah..toAyah`)
 * - Playback speed selector (0.75x .. 1.5x)
 * - Pause-for-user-recitation interval between repeats
 * - Save current range as an Audio Clip in the user's study folders
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecitationTrainerSheet(
    surahNumber: Int,
    surahName: String,
    verseCount: Int,
    initialAyah: Int,
    selectedReciterId: String,
    initialSpeed: Float,
    initialPauseSec: Int,
    onSelectReciter: (String) -> Unit,
    onStartTraining: (startAyah: Int, endAyah: Int, repeatsPerAyah: Int, speed: Float, pauseSec: Int) -> Unit,
    onSaveAudioClip: (title: String, startAyah: Int, endAyah: Int, speed: Float, pauseSec: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var startAyah by remember { mutableIntStateOf(initialAyah.coerceIn(1, verseCount.coerceAtLeast(1))) }
    var endAyah by remember { mutableIntStateOf(initialAyah.coerceIn(1, verseCount.coerceAtLeast(1))) }
    var repeatsPerAyah by remember { mutableIntStateOf(3) }
    var speed by remember { mutableFloatStateOf(initialSpeed.coerceIn(0.75f, 1.5f)) }
    var pauseSec by remember { mutableIntStateOf(initialPauseSec.coerceIn(0, 12)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("مدرّب التلاوة والتكرار الذكي", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "سورة $surahName • ${verseCount.toArabicDigits()} آية",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                }
            }

            // Ayah range pickers
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("نطاق الآيات للتكرار", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AyahStepper(
                            label = "من آية",
                            value = startAyah,
                            min = 1,
                            max = verseCount,
                            onChange = { next ->
                                startAyah = next
                                if (endAyah < next) endAyah = next
                            }
                        )
                        AyahStepper(
                            label = "إلى آية",
                            value = endAyah,
                            min = startAyah,
                            max = verseCount,
                            onChange = { endAyah = it }
                        )
                    }
                }
            }

            // Reciter row
            Text("القارئ", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RecitersCatalog.reciters, key = { it.id }) { reciter ->
                    FilterChip(
                        selected = reciter.id == selectedReciterId,
                        onClick = { onSelectReciter(reciter.id) },
                        label = { Text(reciter.nameArabic) }
                    )
                }
            }

            // Repeat per ayah
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("تكرار كل آية:", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "١×", 3 to "٣×", 5 to "٥×", 7 to "٧×", 0 to "مفتوح").forEach { (count, label) ->
                    FilterChip(
                        selected = repeatsPerAyah == count,
                        onClick = { repeatsPerAyah = count },
                        label = { Text(label) }
                    )
                }
            }

            // Speed control
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("سرعة التلاوة:", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.75f to "٠.٧٥×", 1.0f to "١.٠×", 1.25f to "١.٢٥×", 1.5f to "١.٥×").forEach { (spd, label) ->
                    FilterChip(
                        selected = kotlin.math.abs(speed - spd) < 0.05f,
                        onClick = { speed = spd },
                        label = { Text(label) }
                    )
                }
            }

            // Pause-for-user-recitation mode
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("وقفة للترديد والتسميع بعد كل آية:", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "بدون", 3 to "٣ث", 5 to "٥ث", 8 to "٨ث", 12 to "١٢ث").forEach { (sec, label) ->
                    FilterChip(
                        selected = pauseSec == sec,
                        onClick = { pauseSec = sec },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onStartTraining(startAyah, endAyah, repeatsPerAyah, speed, pauseSec)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("start_trainer_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("بدء التدريب")
                }
                OutlinedButton(
                    onClick = {
                        val title = if (startAyah == endAyah) {
                            "سورة $surahName • آية $startAyah"
                        } else {
                            "سورة $surahName • $startAyah-$endAyah"
                        }
                        onSaveAudioClip(title, startAyah, endAyah, speed, pauseSec)
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("save_audio_clip_button")
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حفظ كمقطع")
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun AyahStepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onChange: (Int) -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = { if (value > min) onChange(value - 1) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(48.dp)
            ) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    Text("−", style = MaterialTheme.typography.titleLarge)
                }
            }
            Text(
                text = value.toArabicDigits(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Surface(
                onClick = { if (value < max) onChange(value + 1) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(48.dp)
            ) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    Text("+", style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
