package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.UserProgressData
import com.example.data.model.RecitationMode
import com.example.data.model.RecitationViewMode
import com.example.data.model.SurahInfo

/**
 * Calm, minimalist Tarteel-inspired top header giving maximum vertical breathing room
 * to the authentic Mushaf reading canvas.
 */
@Composable
fun RecitationHeader(
    currentSurah: SurahInfo,
    currentPage: Int,
    progress: UserProgressData,
    mode: RecitationMode,
    unresolvedMistakes: Int,
    isDarkTheme: Boolean,
    onSelectSurahClick: () -> Unit,
    onDailyGoalClick: () -> Unit,
    onToggleViewMode: () -> Unit,
    onOpenRealMushaf: () -> Unit,
    onOpenErrorCorrector: () -> Unit,
    onToggleTheme: () -> Unit,
    onModeChanged: (RecitationMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Compact Surah picker pill showing Surah name + Mushaf page number
            Surface(
                onClick = onSelectSurahClick,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .height(48.dp)
                    .testTag("surah_selector_button")
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = currentSurah.nameArabic,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "• ص ${currentPage.toArabicDigits()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_surah_selector),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenRealMushaf,
                    modifier = Modifier.testTag("open_real_mushaf_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = "عرض صور المصحف الحقيقي",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = onToggleViewMode,
                    modifier = Modifier.testTag("view_mode_toggle_button")
                ) {
                    Icon(
                        imageVector = if (progress.viewMode == RecitationViewMode.MUSHAF) {
                            Icons.Rounded.ViewAgenda
                        } else {
                            Icons.AutoMirrored.Rounded.MenuBook
                        },
                        contentDescription = if (progress.viewMode == RecitationViewMode.MUSHAF) {
                            "التبديل إلى عرض البطاقات"
                        } else {
                            "التبديل إلى التسميع على صفحة المصحف"
                        },
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = onOpenErrorCorrector,
                    modifier = Modifier.testTag("error_corrector_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unresolvedMistakes > 0) {
                                Badge(containerColor = MaterialTheme.colorScheme.tertiary) {
                                    Text(unresolvedMistakes.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Spellcheck,
                            contentDescription = "مصحّح الأخطاء والتشكيل",
                            tint = if (unresolvedMistakes > 0) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("theme_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = stringResource(R.string.action_toggle_theme),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        // Sleek single-row control strip: Mode Toggle (left/start) + Compact Goal/Streak Pill (end)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactModeToggle(
                selectedMode = mode,
                onModeSelected = onModeChanged,
                modifier = Modifier.weight(1f)
            )

            CompactGoalChip(
                dailyRead = progress.dailyAyahsRead,
                dailyGoal = progress.dailyGoal,
                streakDays = progress.streakDays,
                onClick = onDailyGoalClick
            )
        }
    }
}

@Composable
private fun CompactGoalChip(
    dailyRead: Int,
    dailyGoal: Int,
    streakDays: Int,
    onClick: () -> Unit
) {
    val safeGoal = dailyGoal.coerceAtLeast(1)
    val ratio by animateFloatAsState(
        targetValue = (dailyRead.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "goal_ratio"
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .height(48.dp)
            .testTag("daily_goal_button")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (streakDays > 0) {
                    Icon(
                        imageVector = Icons.Outlined.LocalFireDepartment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = "${dailyRead.toArabicDigits()}/${safeGoal.toArabicDigits()}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (dailyRead >= safeGoal) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .width(52.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
private fun CompactModeToggle(
    selectedMode: RecitationMode,
    onModeSelected: (RecitationMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            ModeSegmentItem(
                label = stringResource(R.string.mode_tracking),
                icon = Icons.Rounded.Visibility,
                selected = selectedMode == RecitationMode.TRACKING,
                testTag = "mode_tracking_button",
                onClick = { onModeSelected(RecitationMode.TRACKING) },
                modifier = Modifier.weight(1f)
            )
            ModeSegmentItem(
                label = stringResource(R.string.mode_memorization),
                icon = Icons.Rounded.VisibilityOff,
                selected = selectedMode == RecitationMode.MEMORIZATION,
                testTag = "mode_memorization_button",
                onClick = { onModeSelected(RecitationMode.MEMORIZATION) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ModeSegmentItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = tween(200),
        label = "mode_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(200),
        label = "mode_fg"
    )

    Box(
        modifier = modifier
            .height(42.dp)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
