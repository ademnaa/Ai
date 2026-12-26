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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import com.example.data.model.AppTab
import com.example.data.model.RecitationViewMode
import com.example.ui.components.AyahCard
import com.example.ui.components.BottomControlDock
import com.example.ui.components.DailyGoalDialog
import com.example.ui.components.ErrorCorrectorSheet
import com.example.ui.components.MicPermissionRationaleDialog
import com.example.ui.components.MushafPageView
import com.example.ui.components.RecitationHeader
import com.example.ui.components.SurahCompletedBanner
import com.example.ui.components.SurahOrnamentalBanner
import com.example.ui.components.SurahPickerSheet
import com.example.ui.components.WordHintDialog
import com.example.ui.screens.AwardsScreen
import com.example.ui.screens.ChallengesScreen
import com.example.ui.screens.QuizScreen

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
    var showErrorCorrector by remember { mutableStateOf(false) }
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

    LaunchedEffect(state.activeAyahIndex, state.currentSurah.number, state.progress.viewMode) {
        if (state.progress.viewMode == RecitationViewMode.CARDS &&
            state.loadState == SurahLoadState.Ready &&
            state.ayahs.isNotEmpty() &&
            (state.isListening || state.activeAyahIndex > 0)
        ) {
            val targetItemIndex = (state.activeAyahIndex + 1).coerceAtMost(state.ayahs.size)
            listState.animateScrollToItem(targetItemIndex)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 3.dp
            ) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                )
                NavigationBarItem(
                    selected = state.activeTab == AppTab.RECITATION,
                    onClick = { viewModel.selectTab(AppTab.RECITATION) },
                    icon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null) },
                    label = { Text("المصحف") },
                    colors = navColors,
                    modifier = Modifier.testTag("tab_recitation")
                )
                NavigationBarItem(
                    selected = state.activeTab == AppTab.QUIZ,
                    onClick = { viewModel.selectTab(AppTab.QUIZ) },
                    icon = { Icon(Icons.Rounded.Quiz, contentDescription = null) },
                    label = { Text("الاختبارات") },
                    colors = navColors,
                    modifier = Modifier.testTag("tab_quiz")
                )
                NavigationBarItem(
                    selected = state.activeTab == AppTab.CHALLENGES,
                    onClick = { viewModel.selectTab(AppTab.CHALLENGES) },
                    icon = { Icon(Icons.Rounded.MilitaryTech, contentDescription = null) },
                    label = { Text("التحديات") },
                    colors = navColors,
                    modifier = Modifier.testTag("tab_challenges")
                )
                NavigationBarItem(
                    selected = state.activeTab == AppTab.AWARDS,
                    onClick = { viewModel.selectTab(AppTab.AWARDS) },
                    icon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null) },
                    label = { Text("الإنجازات") },
                    colors = navColors,
                    modifier = Modifier.testTag("tab_awards")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .statusBarsPadding()
            ) {
                when (state.activeTab) {
                    AppTab.RECITATION -> {
                        RecitationHeader(
                            currentSurah = state.currentSurah,
                            currentPage = state.currentMushafPage,
                            progress = state.progress,
                            mode = state.mode,
                            unresolvedMistakes = state.unresolvedMistakeCount,
                            isDarkTheme = isDarkTheme,
                            onSelectSurahClick = { showSurahPicker = true },
                            onDailyGoalClick = { showDailyGoalDialog = true },
                            onToggleViewMode = viewModel::toggleViewMode,
                            onOpenErrorCorrector = { showErrorCorrector = true },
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
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                }
                            }

                            SurahLoadState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.error_loading_surah),
                                            textAlign = TextAlign.Center
                                        )
                                        Button(onClick = viewModel::retryLoadSurah) {
                                            Text(stringResource(R.string.action_retry))
                                        }
                                    }
                                }
                            }

                            SurahLoadState.Ready -> {
                                if (state.progress.viewMode == RecitationViewMode.MUSHAF) {
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                        contentPadding = PaddingValues(
                                            start = 6.dp,
                                            end = 6.dp,
                                            top = 4.dp,
                                            bottom = 148.dp
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        item(key = "mushaf_${state.currentMushafPage}") {
                                            MushafPageView(
                                                pageNumber = state.currentMushafPage,
                                                ayahs = state.ayahs,
                                                activeAyahIndex = state.activeAyahIndex,
                                                mode = state.mode,
                                                fontSizeSp = state.progress.fontSizeSp,
                                                onPreviousPage = viewModel::previousMushafPage,
                                                onNextPage = viewModel::nextMushafPage,
                                                onAyahSelected = viewModel::selectAyah,
                                                onWordClick = viewModel::onWordTapped
                                            )
                                        }
                                        item {
                                            AnimatedVisibility(
                                                visible = state.isSurahCompleted,
                                                enter = fadeIn(),
                                                exit = fadeOut()
                                            ) {
                                                SurahCompletedBanner(
                                                    surahName = state.currentSurah.nameArabic,
                                                    onReplaySurah = viewModel::replaySurah,
                                                    onNextSurah = viewModel::nextMushafPage
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 6.dp,
                                            bottom = 148.dp
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        item(key = "surah_banner") {
                                            SurahOrnamentalBanner(
                                                surah = state.currentSurah,
                                                isOffline = true,
                                                showBismillah = state.currentSurah.number != 1 &&
                                                    state.currentSurah.number != 9
                                            )
                                        }

                                        itemsIndexed(
                                            items = state.ayahs,
                                            key = { _, ayah -> "${ayah.surahNumber}_${ayah.number}" }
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
                                                    onNextSurah = viewModel::nextSurah
                                                )
                                            }
                                        }
                                        item { Spacer(modifier = Modifier.height(12.dp)) }
                                    }
                                }
                            }
                        }
                    }

                    AppTab.QUIZ -> {
                        QuizScreen(
                            quiz = state.quiz,
                            currentSurahName = state.currentSurah.nameArabic,
                            onSelectType = viewModel::setQuizType,
                            onSelectScope = viewModel::setQuizScope,
                            onStartQuiz = viewModel::startQuiz,
                            onSelectOption = viewModel::selectQuizOption,
                            onNextQuestion = viewModel::nextQuizQuestion,
                            onExitQuiz = viewModel::exitQuiz
                        )
                    }

                    AppTab.CHALLENGES -> {
                        ChallengesScreen(
                            progress = state.progress,
                            onClaimChallenge = viewModel::claimChallenge
                        )
                    }

                    AppTab.AWARDS -> {
                        AwardsScreen(progress = state.progress)
                    }
                }
            }

            if (state.activeTab == AppTab.RECITATION) {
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

    if (showErrorCorrector) {
        ErrorCorrectorSheet(
            mistakes = state.mistakes,
            onResolveMistake = viewModel::resolveMistake,
            onClearResolved = viewModel::clearResolvedMistakes,
            onClearAll = viewModel::clearAllMistakes,
            onDismiss = { showErrorCorrector = false }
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
