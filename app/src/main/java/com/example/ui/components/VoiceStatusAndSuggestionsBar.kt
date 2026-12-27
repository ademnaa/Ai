package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiOff
import com.example.speech.ActiveEngineRoute
import com.example.speech.CommandCandidate
import com.example.speech.EngineRoutePreference
import com.example.speech.HybridEngineState
import com.example.speech.RecitationPrecisionMode
import com.example.speech.VoiceCaptureMode
import com.example.speech.VoicePipelineState

/**
 * Unified calm Islamic voice status strip + quick suggestion confirmation bar + capture-mode toggle.
 * Surfaces clear states: استماع / معالجة / إعادة المحاولة / وضع بدون إنترنت / تأكيد أمر غامض.
 */
@Composable
fun VoiceStatusAndSuggestionsBar(
    pipelineState: VoicePipelineState,
    captureMode: VoiceCaptureMode,
    noiseFilterEnabled: Boolean,
    hybridEngineState: HybridEngineState = HybridEngineState.Idle,
    activeEngineRoute: ActiveEngineRoute = ActiveEngineRoute.ONLINE,
    engineRoutePreference: EngineRoutePreference = EngineRoutePreference.AUTO,
    precisionMode: RecitationPrecisionMode = RecitationPrecisionMode.FLEXIBLE_MEMORIZATION,
    lastMatchConfidence: Float = 0f,
    onToggleCaptureMode: () -> Unit,
    onCycleEngineRoute: () -> Unit = {},
    onTogglePrecisionMode: () -> Unit = {},
    onConfirmCandidate: (CommandCandidate) -> Unit,
    onDismissSuggestions: () -> Unit,
    onRetryVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val showStrip = pipelineState !is VoicePipelineState.Idle
    val isDownloadingPack = hybridEngineState is HybridEngineState.DownloadingPack
    val confidencePct = (lastMatchConfidence.coerceIn(0f, 1f) * 100f).toInt()
    val latencyMs = (hybridEngineState as? HybridEngineState.OnlineActive)?.latencyMs ?: 0L

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Hybrid Engine badge + Precision Mode toggle row (calm, scannable, 48.dp touch targets)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item(key = "hybrid_route_badge") {
                val isOffline = activeEngineRoute == ActiveEngineRoute.OFFLINE
                val badgeBg = when {
                    isDownloadingPack -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                    isOffline -> MaterialTheme.colorScheme.surfaceContainerHigh
                    else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                }
                val badgeBorder = when {
                    isDownloadingPack -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.75f)
                    isOffline -> MaterialTheme.colorScheme.outlineVariant
                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                }
                val badgeTint = when {
                    isDownloadingPack -> MaterialTheme.colorScheme.secondary
                    isOffline -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.primary
                }
                val badgeIcon = when {
                    isDownloadingPack -> Icons.Rounded.Download
                    isOffline -> Icons.Rounded.WifiOff
                    else -> Icons.Rounded.CloudDone
                }
                val routeText = when {
                    isDownloadingPack -> "تحميل حزمة"
                    else -> activeEngineRoute.badgeArabic
                }
                val prefHint = when (engineRoutePreference) {
                    EngineRoutePreference.AUTO -> "تلقائي"
                    EngineRoutePreference.FORCE_ONLINE -> "يدوي"
                    EngineRoutePreference.FORCE_OFFLINE -> "محلي"
                }

                Surface(
                    onClick = onCycleEngineRoute,
                    shape = RoundedCornerShape(10.dp),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hybrid_route_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = "تبديل مسار محرك التسميع",
                            tint = badgeTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "$routeText • $prefHint",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!isOffline && latencyMs > 0L) {
                            Text(
                                text = "${latencyMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "precision_mode_chip") {
                val isStrict = precisionMode == RecitationPrecisionMode.STRICT_TAJWEED
                Surface(
                    onClick = onTogglePrecisionMode,
                    shape = RoundedCornerShape(10.dp),
                    color = if (isStrict) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isStrict) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("precision_mode_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "تبديل وضع دقة التسميع",
                            tint = if (isStrict) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = precisionMode.shortBadgeArabic,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            item(key = "voice_mode_toggle") {
                Surface(
                    onClick = onToggleCaptureMode,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("voice_mode_toggle_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (captureMode == VoiceCaptureMode.PUSH_TO_TALK) {
                                Icons.Rounded.TouchApp
                            } else {
                                Icons.Rounded.Mic
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = captureMode.labelArabic,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (confidencePct > 0) {
                item(key = "confidence_chip") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.testTag("match_confidence_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(
                                        if (confidencePct >= 75) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.secondary,
                                        CircleShape
                                    )
                            )
                            Text(
                                text = "ثقة $confidencePct%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (noiseFilterEnabled) {
                item(key = "noise_filter_pill") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                            )
                            Text(
                                text = "تنقية الضوضاء",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // State machine indicator bar
        AnimatedVisibility(
            visible = showStrip,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            when (pipelineState) {
                is VoicePipelineState.ConfirmingSuggestion -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_suggestion_bar")
                    ) {
                        Column(
                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "هل تقصد؟ («${pipelineState.heardText}»)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissSuggestions,
                                    modifier = Modifier.testTag("dismiss_voice_suggestions")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "إلغاء الاقتراحات",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(pipelineState.candidates) { candidate ->
                                    Surface(
                                        onClick = { onConfirmCandidate(candidate) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("voice_suggestion_chip")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = candidate.labelArabic,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                is VoicePipelineState.Listening -> {
                    StatusPill(
                        label = if (pipelineState.isSpeechDetected) "استماع — جاري التقاط صوتك" else "استماع...",
                        badge = if (pipelineState.isOffline) "وضع بدون إنترنت" else null,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                        leading = {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }

                is VoicePipelineState.Processing -> {
                    StatusPill(
                        label = if (pipelineState.previewText.isNotBlank()) {
                            "معالجة: ${pipelineState.previewText}"
                        } else {
                            "معالجة..."
                        },
                        badge = if (pipelineState.isOffline) "محلي" else null,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        leading = {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                }

                is VoicePipelineState.Retrying -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_retry_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = pipelineState.reasonArabic,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                onClick = onRetryVoice,
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "إعادة",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                is VoicePipelineState.Offline -> {
                    StatusPill(
                        label = pipelineState.messageArabic,
                        badge = null,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        leading = {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }

                is VoicePipelineState.Error -> {
                    StatusPill(
                        label = pipelineState.messageArabic,
                        badge = null,
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                        leading = {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }

                VoicePipelineState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    badge: String?,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    leading: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            leading()
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (badge != null) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
