package com.example.ui

import android.Manifest
import android.content.Intent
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.mutableIntStateOf
import com.example.data.model.RecitationMode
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
import com.example.ui.components.MiniAudioPlayerBar
import com.example.ui.components.MushafPageView
import com.example.ui.components.RealMushafViewer
import com.example.ui.components.RecitationHeader
import com.example.ui.components.ReviewReferencesSheet
import com.example.ui.components.SurahCompletedBanner
import com.example.ui.components.SurahOrnamentalBanner
import com.example.ui.components.SurahPickerSheet
import com.example.ui.components.TafsirBottomSheet
import com.example.data.model.StudyLibraryData
import com.example.speech.VoiceCaptureMode
import com.example.ui.components.RecitationTrainerSheet
import com.example.ui.components.VoiceCalibrationSheet
import com.example.ui.components.VoiceStatusAndSuggestionsBar
import com.example.ui.components.WordHintDialog
import com.example.ui.components.islamicMandalaBackground
import com.example.ui.screens.AzkarScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ProfileHubScreen
import com.example.ui.screens.WorshipScreen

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
    var showReviewReferences by remember { mutableStateOf(false) }
    var openDuaKhatmFlag by remember { mutableStateOf(false) }
    var voiceOverlayHeightPx by remember { mutableIntStateOf(0) }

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

    val isRealMushafActive = state.activeTab == AppTab.RECITATION &&
        state.progress.viewMode == RecitationViewMode.REAL_MUSHAF

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArchitecturalNavTab(
                            label = "المصحف",
                            selectedIcon = Icons.AutoMirrored.Rounded.MenuBook,
                            unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
                            selected = state.activeTab == AppTab.RECITATION,
                            testTag = "tab_recitation",
                            onClick = { viewModel.selectTab(AppTab.RECITATION) },
                            modifier = Modifier.weight(1f)
                        )
                        ArchitecturalNavTab(
                            label = "الأذكار",
                            selectedIcon = Icons.Rounded.AutoAwesome,
                            unselectedIcon = Icons.Outlined.AutoAwesome,
                            selected = state.activeTab == AppTab.AZKAR,
                            testTag = "tab_azkar",
                            onClick = { viewModel.selectTab(AppTab.AZKAR) },
                            modifier = Modifier.weight(1f)
                        )
                        ArchitecturalNavTab(
                            label = "الصلاة",
                            selectedIcon = Icons.Rounded.Explore,
                            unselectedIcon = Icons.Outlined.Explore,
                            selected = state.activeTab == AppTab.WORSHIP,
                            testTag = "tab_worship",
                            onClick = { viewModel.selectTab(AppTab.WORSHIP) },
                            modifier = Modifier.weight(1f)
                        )
                        ArchitecturalNavTab(
                            label = "المكتبة",
                            selectedIcon = Icons.Rounded.LibraryBooks,
                            unselectedIcon = Icons.Outlined.LibraryBooks,
                            selected = state.activeTab == AppTab.LIBRARY,
                            testTag = "tab_library",
                            onClick = { viewModel.selectTab(AppTab.LIBRARY) },
                            modifier = Modifier.weight(1f)
                        )
                        ArchitecturalNavTab(
                            label = "حسابي",
                            selectedIcon = Icons.Rounded.Person,
                            unselectedIcon = Icons.Outlined.Person,
                            selected = state.activeTab == AppTab.PROFILE,
                            testTag = "tab_profile",
                            onClick = { viewModel.selectTab(AppTab.PROFILE) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val primaryGlow = MaterialTheme.colorScheme.primary
        val goldGlow = MaterialTheme.colorScheme.secondary
        Box(
            modifier = Modifier
                .fillMaxSize()
                .islamicMandalaBackground(
                    accentColor = primaryGlow,
                    goldAccent = goldGlow,
                    isDark = isDarkTheme
                )
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .statusBarsPadding()
            ) {
                MiniAudioPlayerBar(
                    audioState = state.audioState,
                    onTogglePause = viewModel::toggleAudioPause,
                    onStop = viewModel::stopAudio
                )

                // The verses' viewport ends where the voice overlay begins, whatever its current height
                val overlayHeight = if (state.activeTab == AppTab.RECITATION && !isRealMushafActive) {
                    with(LocalDensity.current) { voiceOverlayHeightPx.toDp() }
                } else 0.dp
                Box(modifier = Modifier.weight(1f).padding(bottom = overlayHeight)) {
                when (state.activeTab) {
                    AppTab.RECITATION -> {
                        if (state.progress.viewMode == RecitationViewMode.REAL_MUSHAF) {
                            RealMushafViewer(
                                currentPage = state.currentMushafPage,
                                currentSurah = state.currentSurah,
                                bookmarkedPages = state.progress.bookmarkedPages,
                                readPages = state.progress.readPages,
                                isDarkTheme = isDarkTheme,
                                onPageChanged = viewModel::onRealMushafPageChanged,
                                onToggleBookmark = viewModel::toggleBookmarkPage,
                                onTogglePageRead = viewModel::toggleReadPage,
                                onOpenSurahPicker = { showSurahPicker = true },
                                onSwitchToVoiceTracking = {
                                    viewModel.setViewMode(RecitationViewMode.MUSHAF)
                                },
                                onSwitchToCards = {
                                    viewModel.setViewMode(RecitationViewMode.CARDS)
                                },
                                onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                                onOpenTafsir = viewModel::openTafsirForMushafPage,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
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
                                onOpenRealMushaf = {
                                    viewModel.setViewMode(RecitationViewMode.REAL_MUSHAF)
                                },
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
                                                bottom = 8.dp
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
                                                    onWordClick = viewModel::onWordTapped,
                                                    onToggleViewMode = viewModel::toggleViewMode,
                                                    onOpenRealMushaf = {
                                                        viewModel.setViewMode(RecitationViewMode.REAL_MUSHAF)
                                                    }
                                                )
                                            }
                                            item {
                                                androidx.compose.animation.AnimatedVisibility(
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
                                                bottom = 8.dp
                                            ),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            item(key = "cards_switch_mushaf") {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    Surface(
                                                        onClick = viewModel::toggleViewMode,
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                        modifier = Modifier
                                                            .height(48.dp)
                                                            .testTag("view_mode_toggle_button")
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 14.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Text(
                                                                text = "التبديل إلى صفحة المصحف",
                                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }
                                                }
                                            }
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
                                                androidx.compose.animation.AnimatedVisibility(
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
                        }
                    }

                    AppTab.AZKAR -> {
                        AzkarScreen(
                            openDuaKhatmInitially = openDuaKhatmFlag,
                            onDuaKhatmOpened = { openDuaKhatmFlag = false }
                        )
                    }

                    AppTab.WORSHIP -> {
                        WorshipScreen(
                            progress = state.progress,
                            onlinePrayerTimes = state.onlinePrayerTimes,
                            isRefreshingPrayers = state.isRefreshingPrayers,
                            prayerSyncMessage = state.prayerSyncMessage,
                            onRefreshOnlinePrayers = { lat, lng ->
                                viewModel.refreshOnlinePrayerTimes(overrideLat = lat, overrideLng = lng)
                            },
                            onTogglePrayerDone = viewModel::togglePrayerDone,
                            onSelectCity = viewModel::setSelectedCity,
                            onSelectCalcMethod = viewModel::setPrayerCalcMethod,
                            onTogglePrayerNotif = viewModel::setPrayerNotificationsEnabled,
                            onUpdateMorningAzkar = viewModel::setMorningAzkarReminder,
                            onUpdateEveningAzkar = viewModel::setEveningAzkarReminder,
                            onUpdateWirdReminder = viewModel::setWirdReminder,
                            onSendTestNotification = viewModel::sendTestNotification,
                            onIncrementTasbih = viewModel::incrementTasbih,
                            onResetTasbihCycle = viewModel::resetTasbihCycle,
                            onSelectTasbihPreset = viewModel::setTasbihPreset,
                            onSelectTasbihTarget = viewModel::setTasbihTarget
                        )
                    }

                    AppTab.LIBRARY -> {
                        LibraryScreen(
                            progress = state.progress,
                            quiz = state.quiz,
                            currentSurahNumber = state.currentSurah.number,
                            currentSurahName = state.currentSurah.nameArabic,
                            onOpenDuaKhatm = {
                                openDuaKhatmFlag = true
                                viewModel.selectTab(AppTab.AZKAR)
                            },
                            onJumpToMushafPage = viewModel::jumpToMushafPageAndOpen,
                            onToggleMemorizedJuz = viewModel::toggleMemorizedJuz,
                            onToggleMemorizedSurah = viewModel::toggleMemorizedSurah,
                            onStartNewKhatmah = viewModel::incrementKhatmahCount,
                            onSelectReciter = viewModel::setSelectedReciter,
                            onPlaySurahAudio = viewModel::playSurahAudio,
                            onPlayRadioStation = viewModel::playRadioStation,
                            onQuizSelectType = viewModel::setQuizType,
                            onQuizSelectScope = viewModel::setQuizScope,
                            onQuizStart = viewModel::startQuiz,
                            onQuizSelectOption = viewModel::selectQuizOption,
                            onQuizNextQuestion = viewModel::nextQuizQuestion,
                            onQuizExit = viewModel::exitQuiz,
                            mistakes = state.mistakes,
                            studyLibrary = state.studyLibrary,
                            currentPage = state.currentMushafPage,
                            offlinePacks = state.offlinePacks,
                            offlinePackStates = state.offlinePackStates,
                            storageSummary = state.storageSummary,
                            onPracticeMistakeAyah = viewModel::practiceMistakeAyah,
                            onPlayMistakeAyah = { sNum, sName, aNum ->
                                viewModel.playAyahAudio(sNum, sName, aNum, repeatCount = 1)
                            },
                            onPlayAudioClip = viewModel::playAudioClip,
                            onAddFolder = viewModel::addBookmarkFolder,
                            onAddNoteBookmark = { folderId, page, sNum, sName, note ->
                                viewModel.addNoteBookmark(folderId, page, sNum, sName, note)
                            },
                            onDeleteBookmark = viewModel::deleteBookmarkEntry,
                            onDeleteClip = viewModel::deleteAudioClip,
                            onStartOrResumePack = viewModel::startOrResumeOfflinePack,
                            onPausePack = viewModel::pauseOfflinePack,
                            onDeletePack = viewModel::deleteOfflinePack,
                            activeEngineRoute = state.activeEngineRoute,
                            engineRoutePreference = state.engineRoutePreference,
                            constrainedVocabCount = state.constrainedVocabCount,
                            isOfflineRecognizerReady = state.isOfflineRecognizerReady,
                            hasLocalModelPack = state.hasLocalModelPack,
                            onCycleEngineRoute = viewModel::cycleEngineRoutePreference,
                            onSaveCustomQuranAsrUrl = viewModel::setCustomQuranAsrUrl,
                            isVoiceCalibrated = state.voiceProfile.isCalibrated,
                            voiceAccuracyPercent = state.voiceProfile.accuracyPercent,
                            onOpenVoiceCalibration = viewModel::openVoiceCalibration
                        )
                    }

                    AppTab.PROFILE -> {
                        ProfileHubScreen(
                            progress = state.progress,
                            isDarkTheme = isDarkTheme,
                            onToggleDarkMode = { viewModel.toggleDarkMode(isDarkTheme) },
                            onSelectThemeColor = viewModel::setThemeColor,
                            onClaimChallenge = viewModel::claimChallenge,
                            onExportBackup = viewModel::exportBackupJson,
                            onImportBackup = viewModel::importBackupJson
                        )
                    }
                }
                }
            }

            if (state.activeTab == AppTab.RECITATION && !isRealMushafActive) {
                val captureMode = remember(state.progress.voiceCaptureMode) {
                    runCatching { VoiceCaptureMode.valueOf(state.progress.voiceCaptureMode) }
                        .getOrDefault(VoiceCaptureMode.AUTO_CONTINUOUS)
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .onSizeChanged { voiceOverlayHeightPx = it.height }
                ) {
                    if (state.mode == RecitationMode.MEMORIZATION) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            FilledTonalButton(
                                onClick = { viewModel.peekHint(wholeAyah = false) },
                                modifier = Modifier.testTag("peek_word_button")
                            ) { Text("كشف كلمة") }
                            FilledTonalButton(
                                onClick = { viewModel.peekHint(wholeAyah = true) },
                                modifier = Modifier.testTag("peek_ayah_button")
                            ) { Text("كشف الآية") }
                        }
                    }
                    VoiceStatusAndSuggestionsBar(
                        pipelineState = state.voicePipelineState,
                        captureMode = captureMode,
                        noiseFilterEnabled = state.progress.voiceNoiseFilterEnabled,
                        hybridEngineState = state.hybridEngineState,
                        activeEngineRoute = state.activeEngineRoute,
                        engineRoutePreference = state.engineRoutePreference,
                        precisionMode = state.precisionMode,
                        lastMatchConfidence = state.lastMatchConfidence,
                        onToggleCaptureMode = viewModel::toggleVoiceCaptureMode,
                        onCycleEngineRoute = viewModel::cycleEngineRoutePreference,
                        onTogglePrecisionMode = viewModel::togglePrecisionMode,
                        onConfirmCandidate = viewModel::confirmVoiceSuggestion,
                        onDismissSuggestions = viewModel::dismissVoiceSuggestions,
                        onRetryVoice = viewModel::retryVoiceCommand,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    BottomControlDock(
                        isListening = state.isListening,
                        audioLevel = state.audioLevel,
                        liveTranscript = state.liveTranscript,
                        statusMessage = state.statusMessage,
                        isErrorStatus = state.isErrorStatus,
                        onMicClick = handleMicButtonClick,
                        onReplayAyah = viewModel::replayCurrentAyah,
                        onNextAyah = viewModel::nextAyah,
                        onSelectSurah = { showSurahPicker = true },
                        onOpenReferences = { showReviewReferences = true },
                        onDismissStatus = viewModel::dismissStatusMessage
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
            onListenMistakeAyah = { sNum, sName, aNum ->
                viewModel.playAyahAudio(sNum, sName, aNum, repeatCount = 1)
            },
            onPracticeMistakeAyah = { sNum, aNum ->
                viewModel.practiceMistakeAyah(sNum, aNum)
            },
            onReportCorrectReading = viewModel::reportMistakeAsCorrectReading,
            onDismiss = { showErrorCorrector = false }
        )
    }

    if (showReviewReferences) {
        val activeAyahNum = state.ayahs.getOrNull(state.activeAyahIndex)?.number ?: 1
        ReviewReferencesSheet(
            surahName = state.currentSurah.nameArabic,
            activeAyahNumber = activeAyahNum,
            selectedReciterId = state.progress.selectedReciterId,
            speechSensitivityLevel = state.progress.speechSensitivityLevel,
            onSelectReciter = viewModel::setSelectedReciter,
            onSelectSensitivity = viewModel::setSpeechSensitivity,
            onPlayCurrentAyah = { repeats -> viewModel.playCurrentAyahAudio(repeats) },
            onPlayFullSurah = {
                viewModel.playSurahAudio(state.currentSurah.number, state.currentSurah.nameArabic)
            },
            onOpenTafsir = viewModel::loadTafsirForCurrentAyah,
            onOpenTrainer = viewModel::openRecitationTrainer,
            onDismiss = { showReviewReferences = false }
        )
    }

    if (state.showRecitationTrainer) {
        val activeAyahNum = state.ayahs.getOrNull(state.activeAyahIndex)?.number ?: 1
        RecitationTrainerSheet(
            surahNumber = state.currentSurah.number,
            surahName = state.currentSurah.nameArabic,
            verseCount = state.currentSurah.verseCount,
            initialAyah = activeAyahNum,
            selectedReciterId = state.progress.selectedReciterId,
            initialSpeed = state.progress.audioPlaybackSpeed,
            initialPauseSec = state.progress.pauseForReciteSeconds,
            onSelectReciter = viewModel::setSelectedReciter,
            onStartTraining = viewModel::startRecitationTraining,
            onSaveAudioClip = viewModel::saveAudioClip,
            onDismiss = viewModel::dismissRecitationTrainer
        )
    }

    state.tafsirSheet?.let { tafsir ->
        TafsirBottomSheet(
            state = tafsir,
            onPlayAyah = { sNum, sName, aNum ->
                viewModel.playAyahAudio(sNum, sName, aNum, repeatCount = 1)
            },
            onRetry = {
                viewModel.loadTafsirForAyah(tafsir.surahNumber, tafsir.surahName, tafsir.ayahNumber, tafsir.ayahText)
            },
            onPreviousAyah = { viewModel.stepTafsirAyah(-1) },
            onNextAyah = { viewModel.stepTafsirAyah(1) },
            onSaveNoteBookmark = {
                viewModel.addNoteBookmark(
                    folderId = StudyLibraryData.DEFAULT_NOTES_FOLDER_ID,
                    page = state.currentMushafPage,
                    surahNumber = tafsir.surahNumber,
                    surahName = tafsir.surahName,
                    note = "تفسير الآية ${tafsir.ayahNumber}: ${tafsir.ayahText.take(60)}",
                    ayahNumber = tafsir.ayahNumber
                )
            },
            onDismiss = viewModel::dismissTafsir
        )
    }

    state.hintTarget?.let { target ->
        WordHintDialog(
            target = target,
            onRevealWord = viewModel::revealHintedWord,
            onMarkMatched = viewModel::skipAndMarkWordMatched,
            onReportCorrectReading = { viewModel.reportHintWordAsCorrectReading(target) },
            onDismiss = viewModel::dismissWordHint
        )
    }

    if (state.showVoiceCalibration) {
        VoiceCalibrationSheet(
            profile = state.voiceProfile,
            sessionState = state.calibrationState,
            hardNegatives = state.hardNegatives,
            currentSurahName = state.currentSurah.nameArabic,
            onStartCalibration = {
                val hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPermission) {
                    viewModel.startCalibrationSession()
                } else {
                    showMicRationale = true
                }
            },
            onRecordPrompt = viewModel::recordCalibrationPrompt,
            onStopListeningPrompt = viewModel::stopListeningCalibrationPrompt,
            onNextPrompt = viewModel::nextCalibrationPrompt,
            onConfirmReading = viewModel::confirmCalibrationReading,
            onSkipPrompt = viewModel::skipCalibrationPrompt,
            onFinishEarly = viewModel::finishCalibrationSession,
            onResetProfile = viewModel::resetVoiceProfile,
            onExportBundle = {
                viewModel.exportVoiceProfileJson { json ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, "WaRattil Voice Profile")
                        putExtra(Intent.EXTRA_TEXT, json)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "تصدير ملف المعايرة الصوتية"))
                    }
                }
            },
            onClearHardNegatives = viewModel::clearHardNegatives,
            onDismiss = viewModel::dismissVoiceCalibration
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

@Composable
private fun ArchitecturalNavTab(
    label: String,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(180),
        label = "nav_tab_fg"
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(180),
        label = "nav_tab_bar"
    )
    val glowColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent

    Column(
        modifier = modifier
            .height(64.dp)
            .drawBehind {
                if (selected) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(glowColor, Color.Transparent)
                        )
                    )
                }
            }
            .clickable(onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                .background(indicatorColor)
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(23.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 11.5.sp
                ),
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

