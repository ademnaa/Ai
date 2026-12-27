package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.RecitersCatalog
import com.example.data.model.OfflinePackDescriptor
import com.example.data.model.OfflinePackState
import com.example.data.model.OfflinePackStatus
import com.example.data.model.StorageSummary
import com.example.ui.components.toArabicDigits
import java.util.Locale

/**
 * Real Offline Packs Manager screen backed by `filesDir/offline_packs/` and OkHttpClient.
 * Shows real disk usage, bundled assets readiness, and resumable per-surah audio downloads.
 */
@Composable
fun OfflinePacksScreen(
    selectedReciterId: String,
    packs: List<OfflinePackDescriptor>,
    packStates: Map<String, OfflinePackState>,
    storageSummary: StorageSummary,
    onSelectReciter: (String) -> Unit,
    onStartOrResume: (OfflinePackDescriptor) -> Unit,
    onPause: (String) -> Unit,
    onDelete: (OfflinePackDescriptor) -> Unit,
    modifier: Modifier = Modifier
) {
    val usedMb = remember(storageSummary.offlinePacksBytes) {
        String.format(Locale.US, "%.1f", storageSummary.offlinePacksBytes / (1024f * 1024f))
    }
    val freeGb = remember(storageSummary.availableDeviceBytes) {
        String.format(Locale.US, "%.1f", storageSummary.availableDeviceBytes / (1024f * 1024f * 1024f))
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("offline_packs_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Real storage summary
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("مساحة الحزم المحمّلة", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "حزم الصوت: $usedMb MB",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "المتاح بالجهاز: $freeGb GB",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Bundled offline assets readiness
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.OfflinePin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "المصحف والنص العثماني مدمجان بالكامل",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "٦٠٤ صفحة مصوّرة • ١١٤ سورة • الأذكار ومعاني الكلمات جاهزة بدون إنترنت",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Reciter selector
        item {
            Text(
                text = "حزم التلاوة الصوتية دون إنترنت",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RecitersCatalog.reciters, key = { it.id }) { reciter ->
                    FilterChip(
                        selected = reciter.id == selectedReciterId,
                        onClick = { onSelectReciter(reciter.id) },
                        label = { Text(reciter.nameArabic) }
                    )
                }
            }
        }

        items(packs, key = { it.id }) { pack ->
            val st = packStates[pack.id] ?: OfflinePackState(pack.id, totalAyahs = pack.ayahCount)
            OfflinePackRow(
                descriptor = pack,
                state = st,
                onStartOrResume = { onStartOrResume(pack) },
                onPause = { onPause(pack.id) },
                onDelete = { onDelete(pack) }
            )
        }
    }
}

@Composable
private fun OfflinePackRow(
    descriptor: OfflinePackDescriptor,
    state: OfflinePackState,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onDelete: () -> Unit
) {
    val sizeText = if (state.bytesOnDisk > 0L) {
        String.format(Locale.US, "%.1f MB", state.bytesOnDisk / (1024f * 1024f))
    } else {
        "~${String.format(Locale.US, "%.1f", descriptor.estimatedSizeMb)} MB"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(descriptor.titleArabic, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    val statusLine = when (state.status) {
                        OfflinePackStatus.DOWNLOADED -> "جاهزة دون إنترنت • $sizeText"
                        OfflinePackStatus.DOWNLOADING -> "جاري التحميل: ${state.downloadedAyahs.toArabicDigits()} / ${descriptor.ayahCount.toArabicDigits()} آية"
                        OfflinePackStatus.PAUSED -> "متوقفة: ${state.downloadedAyahs.toArabicDigits()} / ${descriptor.ayahCount.toArabicDigits()} • يمكنك الاستئناف"
                        OfflinePackStatus.ERROR -> state.errorMessage ?: "حدث خطأ — أعد المحاولة"
                        OfflinePackStatus.NOT_DOWNLOADED -> "${descriptor.ayahCount.toArabicDigits()} آية • الحجم التقديري $sizeText"
                    }
                    Text(
                        text = statusLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.status == OfflinePackStatus.ERROR) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                when (state.status) {
                    OfflinePackStatus.DOWNLOADING -> {
                        IconButton(onClick = onPause) {
                            Icon(Icons.Rounded.Pause, contentDescription = "إيقاف مؤقت", tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    OfflinePackStatus.DOWNLOADED -> {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "محمّلة",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف الحزمة", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OfflinePackStatus.PAUSED -> {
                        IconButton(onClick = onStartOrResume) {
                            Icon(Icons.Rounded.Download, contentDescription = "استئناف التحميل", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف الحزمة", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OfflinePackStatus.ERROR -> {
                        IconButton(onClick = onStartOrResume) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "إعادة المحاولة", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    OfflinePackStatus.NOT_DOWNLOADED -> {
                        IconButton(onClick = onStartOrResume) {
                            Icon(Icons.Rounded.Download, contentDescription = "تحميل الحزمة", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            if (state.status == OfflinePackStatus.DOWNLOADING || state.status == OfflinePackStatus.PAUSED) {
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 10.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }
        }
    }
}
