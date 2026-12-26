package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.AyahCard
import com.example.ui.components.BottomControlDock
import com.example.ui.components.DailyGoalDialog
import com.example.ui.components.MicPermissionRationaleDialog
import com.example.ui.components.RecitationHeader
import com.example.ui.components.SurahCompletedBanner
import com.example.ui.components.SurahOrnamentalBanner
import com.example.ui.components.SurahPickerSheet
import com.example.ui.components.WordHintDialog

@Composable
fun RecitationScreen(
    viewModel: RecitationViewModel,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val listState = rememberLazyListState()

    var showSurahPicker by remember { mutableStateOf(false) }
    var showDailyGoalDialog by remember { mutableStateOf(false) }
    var showMicRationale by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.startListening()
        } else {
            viewModel.onMicPermissionDenied()
        }
    }

    val handleMicButtonClick: () -> Unit = {
        if (state.isListening) {
            viewModel.stopListening()
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.startListening()
            } else {
                showMicRationale = true
            }
        }
    }

    // Gently scroll active ayah into view during recitation
    LaunchedEffect(state.activeAyahIndex, state.currentSurah.number, state.loadState) {
        if (state.loadState == SurahLoadState.Ready && state.ayahs.isNotEmpty()) {
            // Index 0 is the Surah banner, ayahs start at index 1
            val targetItemIndex = (state.activeAyahIndex + 1).coerceAtMost(state.ayahs.size)
            if (state.isListening || state.activeAyahIndex > 0) {
                listState.animateScrollToItem(targetItemIndex)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = 0.dp)
            ) {
                RecitationHeader(
                    currentSurah = state.currentSurah,
                    progress = state.progress,
                    mode = state.mode,
                    isDarkTheme = isDarkTheme,
                    onSelectSurahClick = { showSurahPicker = true },
                    onDailyGoalClick = { showDailyGoalDialog = true },
                    onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                    onModeChanged = viewModel::setMode
                )

                when (state.loadState) {
                    SurahLoadState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = stringResource(R.string.loading_surah),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    SurahLoadState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.error_loading_surah),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = viewModel::retryLoadSurah,
                                    modifier = Modifier.testTag("retry_load_surah_button")
                                ) {
                                    Text(text = stringResource(R.string.action_retry))
                                }
                            }
                        }
                    }

                    SurahLoadState.Ready -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = 152.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "surah_banner") {
                                SurahOrnamentalBanner(
                                    surah = state.currentSurah,
                                    isOffline = state.isUsingOfflineCopy,
                                    showBismillah = state.currentSurah.number != 1 &&
                                        state.currentSurah.number != 9
                                )
                            }

                            itemsIndexed(
                                items = state.ayahs,
                                key = { _, ayah -> "${state.currentSurah.number}_${ayah.number}" }
                            ) { index, ayah ->
                                AyahCard(
                                    ayah = ayah,
                                    ayahIndex = index,
                                    isActive = index == state.activeAyahIndex,
                                    mode = state.mode,
                                    fontSizeSp = state.progress.fontSizeSp,
                                    onAyahClick = { viewModel.selectAyah(index) },
                                    onWordClick = { wordIdx ->
                                        viewModel.onWordTapped(index, wordIdx)
                                    }
                                )
                            }

                            item(key = "completion_banner") {
                                AnimatedVisibility(
                                    visible = state.isSurahCompleted,
                                    enter = fadeIn(),
                                    exit = fadeOut()
                                ) {
                                    SurahCompletedBanner(
                                        surahName = state.currentSurah.nameArabic,
                                        onReplaySurah = viewModel::replaySurah,
                                        onNextSurah = viewModel::nextSurah,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                            }

                            item(key = "bottom_spacer") {
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                        }
                    }
                }
            }

            // Floating bottom dock anchored over bottom edge with safe insets
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
            ) {
                BottomControlDock(
                    isListening = state.isListening,
                    audioLevel = state.audioLevel,
                    liveTranscript = state.liveTranscript,
                    statusMessage = state.statusMessage,
                    isErrorStatus = state.isErrorStatus,
                    onMicClick = handleMicButtonClick,
                    onReplayAyah = viewModel::replayCurrentAyah,
                    onNextAyah = viewModel::nextAyah,
                    onSelectSurah = { showSurahPicker = true }
                )
            }
        }
    }

    if (showSurahPicker) {
        SurahPickerSheet(
            currentSurahNumber = state.currentSurah.number,
            cachedSurahNumbers = state.cachedSurahNumbers,
            searchQuery = state.searchQuery,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onSurahSelected = viewModel::selectSurah,
            onDismiss = {
                showSurahPicker = false
                viewModel.updateSearchQuery("")
            }
        )
    }

    if (showDailyGoalDialog) {
        DailyGoalDialog(
            currentGoal = state.progress.dailyGoal,
            totalRead = state.progress.totalAyahsRead,
            fontSizeSp = state.progress.fontSizeSp,
            onSaveGoal = viewModel::setDailyGoal,
            onFontSizeChange = viewModel::setFontSize,
            onDismiss = { showDailyGoalDialog = false }
        )
    }

    state.hintTarget?.let { target ->
        WordHintDialog(
            target = target,
            onRevealWord = viewModel::revealHintedWord,
            onMarkMatched = viewModel::skipAndMarkWordMatched,
            onDismiss = viewModel::dismissWordHint
        )
    }

    if (showMicRationale) {
        MicPermissionRationaleDialog(
            onGrantClick = {
                showMicRationale = false
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = { showMicRationale = false }
        )
    }
}
