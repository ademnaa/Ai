package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.speech.CalibrationSessionState
import com.example.speech.HardNegativeSample
import com.example.speech.PhonemePairKind
import com.example.speech.VoiceProfile
import com.example.ui.theme.AmiriFontFamily
import java.util.Locale

/**
 * Calm dark-emerald Voice & Phoneme Calibration Wizard (60-120s).
 * Measures real ambient RMS noise floor, drills minimal pairs (`والتين/والطين`, `س/ص`,
 * `ذ/ز/ظ`, `ق/ك`, singular/plural, madd/wasl, current surah context), displays extracted
 * VoiceProfile statistics, and manages the explicit-consent Hard-Negative regression bank.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceCalibrationSheet(
    profile: VoiceProfile,
    sessionState: CalibrationSessionState,
    hardNegatives: List<HardNegativeSample>,
    currentSurahName: String,
    onStartCalibration: () -> Unit,
    onRecordPrompt: () -> Unit,
    onStopListeningPrompt: () -> Unit,
    onNextPrompt: () -> Unit,
    onConfirmReading: () -> Unit,
    onSkipPrompt: () -> Unit,
    onFinishEarly: () -> Unit,
    onResetProfile: () -> Unit,
    onExportBundle: () -> Unit,
    onClearHardNegatives: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "معايرة الصوت والمخارج",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (profile.isCalibrated) {
                                "ملفك مفعّل • دقة ${profile.accuracyPercent.toArabicDigits()}% • سورة $currentSurahName"
                            } else {
                                "جلسة قصيرة (٦٠–١٢٠ ثانية) لضبط المخارج المتقاربة والضوضاء"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("calibration_close_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                }
            }

            when (sessionState) {
                CalibrationSessionState.Idle -> {
                    IdleProfileOverview(
                        profile = profile,
                        hardNegatives = hardNegatives,
                        currentSurahName = currentSurahName,
                        onStartCalibration = onStartCalibration,
                        onResetProfile = onResetProfile,
                        onExportBundle = onExportBundle,
                        onClearHardNegatives = onClearHardNegatives
                    )
                }

                is CalibrationSessionState.MeasuringNoiseFloor -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "قياس ضوضاء المكان الهادئة...",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "التزم الصمت لثوانٍ قليلة لحساب عتبة الـ VAD الدقيقة لك",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            LinearProgressIndicator(
                                progress = { sessionState.progress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "المستوى المقاس: ${String.format(Locale.US, "%.2f", sessionState.measuredFloorRms)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                is CalibrationSessionState.PromptReady -> {
                    PromptDrillCard(
                        promptIndex = sessionState.promptIndex,
                        totalPrompts = sessionState.totalPrompts,
                        targetDisplay = sessionState.prompt.targetDisplayArabic,
                        trapLabel = sessionState.prompt.trapLabelArabic,
                        tip = sessionState.prompt.tipArabic,
                        isListening = false,
                        liveRms = 0f,
                        onPrimaryAction = onRecordPrompt,
                        onSkip = onSkipPrompt,
                        onFinishEarly = onFinishEarly
                    )
                }

                is CalibrationSessionState.ListeningPrompt -> {
                    PromptDrillCard(
                        promptIndex = sessionState.promptIndex,
                        totalPrompts = sessionState.totalPrompts,
                        targetDisplay = sessionState.prompt.targetDisplayArabic,
                        trapLabel = sessionState.prompt.trapLabelArabic,
                        tip = sessionState.prompt.tipArabic,
                        isListening = true,
                        liveRms = sessionState.liveRms,
                        onPrimaryAction = onStopListeningPrompt,
                        onSkip = onSkipPrompt,
                        onFinishEarly = onFinishEarly
                    )
                }

                is CalibrationSessionState.TrialFeedback -> {
                    val res = sessionState.result
                    val pct = (sessionState.promptIndex + 1f) / sessionState.totalPrompts.coerceAtLeast(1)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (res.matched) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (res.matched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            LinearProgressIndicator(
                                progress = { pct.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Icon(
                                imageVector = if (res.matched) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (res.matched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = if (res.matched) "تطابق ممتاز" else "تم تسجيل فرق صوتي للمعايرة",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = res.expectedText,
                                fontFamily = AmiriFontFamily,
                                fontSize = 24.sp,
                                textAlign = TextAlign.Center
                            )
                            if (res.heardText.isNotBlank()) {
                                Text(
                                    text = "المسموع: «${res.heardText}»",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (res.detectedConfusionKey != null) {
                                val pairName = PhonemePairKind.entries.firstOrNull { it.code == res.detectedConfusionKey }?.labelArabic
                                    ?: res.detectedConfusionKey
                                Text(
                                    text = "الزوج المرصود: $pairName",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (!res.matched && res.detectedConfusionKey != null) {
                                TextButton(
                                    onClick = onConfirmReading,
                                    modifier = Modifier.testTag("calibration_confirm_reading_button")
                                ) {
                                    Text("قراءتي كانت صحيحة — تعلّم هذا من صوتي")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onRecordPrompt,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إعادة")
                                }
                                Button(
                                    onClick = onNextPrompt,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("calibration_next_button")
                                ) {
                                    Text(if (sessionState.promptIndex + 1 >= sessionState.totalPrompts) "إنهاء" else "التالي")
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                is CalibrationSessionState.Completed -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calibration_completed_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "اكتملت المعايرة وحُفظ ملفك محلياً",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            ProfileStatsGrid(sessionState.profile)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onExportBundle,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تصدير الملف")
                                }
                                Button(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("اعتماد والعودة")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IdleProfileOverview(
    profile: VoiceProfile,
    hardNegatives: List<HardNegativeSample>,
    currentSurahName: String,
    onStartCalibration: () -> Unit,
    onResetProfile: () -> Unit,
    onExportBundle: () -> Unit,
    onClearHardNegatives: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ما الذي تضبطه جلسة المعايرة؟",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "• أزواج المخارج المتقاربة: والتين/والطين، س/ص، ذ/ز/ظ، ق/ك، ض/ظ\n• الجمع والمفرد والمدود والوصل + آية من سورة $currentSurahName\n• عتبة الضوضاء (VAD)، هامش الكلمة، وأوزان إعادة الترتيب السياقية\n• تُحفظ كافة البيانات محلياً على جهازك فقط.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 22.sp
                    )
                }
            }
        }

        if (profile.isCalibrated) {
            item {
                ProfileStatsGrid(profile)
            }
        }

        item {
            Button(
                onClick = onStartCalibration,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("start_voice_calibration_button")
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (profile.isCalibrated) "إعادة المعايرة (٦٠–١٢٠ ثانية)" else "بدء جلسة المعايرة الآن")
            }
        }

        if (profile.isCalibrated || hardNegatives.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportBundle,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_voice_profile_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تصدير JSON")
                    }
                    OutlinedButton(
                        onClick = onResetProfile,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reset_voice_profile_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تصفير المعايرة")
                    }
                }
            }
        }

        // Hard-Negative Bank viewer
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "بنك العينات المصحّحة (${hardNegatives.size.toArabicDigits()})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.secondary
                )
                if (hardNegatives.isNotEmpty()) {
                    TextButton(onClick = onClearHardNegatives) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مسح الكل")
                    }
                }
            }
        }

        if (hardNegatives.isEmpty()) {
            item {
                Text(
                    text = "عند الضغط على «قراءتي كانت صحيحة» داخل مصحّح الأخطاء أو تلميح الكلمة، ستُحفظ العينة هنا بإذنك لتحسين المطابقة واختبارات التراجع.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(hardNegatives.take(12), key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "سورة ${item.surahName} • آية ${item.ayahNumber.toArabicDigits()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = item.expectedWord,
                                fontFamily = AmiriFontFamily,
                                fontSize = 20.sp
                            )
                        }
                        if (item.heardWord.isNotBlank()) {
                            Text(
                                text = "مسموع: ${item.heardWord}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PromptDrillCard(
    promptIndex: Int,
    totalPrompts: Int,
    targetDisplay: String,
    trapLabel: String,
    tip: String,
    isListening: Boolean,
    liveRms: Float,
    onPrimaryAction: () -> Unit,
    onSkip: () -> Unit,
    onFinishEarly: () -> Unit
) {
    val progress = (promptIndex.toFloat()) / totalPrompts.coerceAtLeast(1)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.2.dp,
            if (isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calibration_prompt_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "التدريب ${(promptIndex + 1).toArabicDigits()} من ${totalPrompts.toArabicDigits()}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = onFinishEarly) {
                    Text("إنهاء وحفظ")
                }
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
            ) {
                Text(
                    text = trapLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Text(
                text = targetDisplay,
                fontFamily = AmiriFontFamily,
                fontSize = 30.sp,
                lineHeight = 48.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = tip,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (isListening) {
                LinearProgressIndicator(
                    progress = { liveRms.coerceIn(0.08f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("calibration_skip_button")
                ) {
                    Text("تخطي")
                }
                Button(
                    onClick = onPrimaryAction,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("calibration_record_button")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (isListening) "إيقاف وتقييم" else "اقرأ العبارة")
                }
            }
        }
    }
}

@Composable
private fun ProfileStatsGrid(profile: VoiceProfile) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatChip("عتبة الضوضاء", String.format(Locale.US, "%.2f", profile.vadNoiseThreshold))
                StatChip("هامش الكلمة", "${profile.wordPaddingMs}ms")
                StatChip("وزن السياق", String.format(Locale.US, "×%.2f", profile.contextualRescoreWeight))
            }
            if (profile.pairConfusionCounts.isNotEmpty()) {
                val topPairs = profile.pairConfusionCounts.entries
                    .sortedByDescending { it.value }
                    .take(3)
                    .joinToString(" • ") { (k, v) ->
                        val label = PhonemePairKind.entries.firstOrNull { it.code == k }?.labelArabic ?: k
                        "$label ($v)"
                    }
                Text(
                    text = "أبرز المخارج المرصودة: $topPairs",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
