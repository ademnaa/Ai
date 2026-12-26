package com.example.ui

import android.app.Application
import android.speech.SpeechRecognizer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.AudioPlaybackState
import com.example.audio.QuranAudioPlayer
import com.example.audio.QuranRadioStation
import com.example.audio.RecitersCatalog
import com.example.data.local.MistakeStore
import com.example.data.local.ProgressPreferences
import com.example.data.local.UserProgressData
import com.example.data.model.AppTab
import com.example.data.model.Ayah
import com.example.data.model.AyahWord
import com.example.data.model.QuizQuestion
import com.example.data.model.QuizScope
import com.example.data.model.QuizType
import com.example.data.model.RecitationMistake
import com.example.data.model.RecitationMode
import com.example.data.model.RecitationViewMode
import com.example.data.model.SurahCatalog
import com.example.data.model.SurahInfo
import com.example.data.model.PrayerCalcMethod
import com.example.data.model.PrayerCitiesCatalog
import com.example.data.model.WordState
import com.example.data.network.IslamicOnlineService
import com.example.data.network.OnlinePrayerResult
import com.example.data.network.OnlineTafsirResult
import com.example.data.repository.QuranRepository
import com.example.notifications.ReminderScheduler
import com.example.speech.ArabicNormalizer
import com.example.speech.RecitationMatcher
import com.example.speech.SpeechEvent
import com.example.speech.SpeechRecognitionManager
import com.example.speech.WordCursor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface SurahLoadState {
    data object Loading : SurahLoadState
    data object Ready : SurahLoadState
    data object Error : SurahLoadState
}

data class HintTarget(
    val ayahIndex: Int,
    val wordIndex: Int,
    val word: AyahWord
)

data class QuizSessionState(
    val isActive: Boolean = false,
    val isLoading: Boolean = false,
    val type: QuizType = QuizType.COMPLETE_WORD,
    val scope: QuizScope = QuizScope.ALL_QURAN,
    val questions: List<QuizQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOptionIndex: Int? = null,
    val correctCount: Int = 0,
    val isFinished: Boolean = false
) {
    val currentQuestion: QuizQuestion? get() = questions.getOrNull(currentIndex)
}

data class TafsirSheetState(
    val surahNumber: Int,
    val surahName: String,
    val ayahNumber: Int,
    val ayahText: String,
    val isLoading: Boolean = true,
    val result: OnlineTafsirResult? = null,
    val errorMessage: String? = null
)

data class RecitationUiState(
    val activeTab: AppTab = AppTab.RECITATION,
    val currentSurah: SurahInfo = SurahCatalog.findByNumber(1),
    val currentMushafPage: Int = 1,
    val loadState: SurahLoadState = SurahLoadState.Loading,
    val ayahs: List<Ayah> = emptyList(),
    val activeAyahIndex: Int = 0,
    val activeWordIndex: Int = 0,
    val mode: RecitationMode = RecitationMode.TRACKING,
    val isListening: Boolean = false,
    val audioLevel: Float = 0f,
    val liveTranscript: String = "",
    val statusMessage: String? = null,
    val isErrorStatus: Boolean = false,
    val isSurahCompleted: Boolean = false,
    val progress: UserProgressData = UserProgressData(),
    val hintTarget: HintTarget? = null,
    val searchQuery: String = "",
    val cachedSurahNumbers: Set<Int> = SurahCatalog.bundledNumbers,
    val isUsingOfflineCopy: Boolean = true,
    val mistakes: List<RecitationMistake> = emptyList(),
    val quiz: QuizSessionState = QuizSessionState(),
    // Online prayer times, streaming audio, and Tafsir
    val onlinePrayerTimes: OnlinePrayerResult? = null,
    val isRefreshingPrayers: Boolean = false,
    val prayerSyncMessage: String? = null,
    val audioState: AudioPlaybackState = AudioPlaybackState.Idle,
    val tafsirSheet: TafsirSheetState? = null
) {
    val unresolvedMistakeCount: Int get() = mistakes.count { !it.resolved }
}

class RecitationViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = QuranRepository(application)
    private val preferences = ProgressPreferences(application)
    private val mistakeStore = MistakeStore(application)
    private val onlineService = IslamicOnlineService(application)
    private val audioPlayer = QuranAudioPlayer()

    private val _uiState = MutableStateFlow(RecitationUiState())
    val uiState: StateFlow<RecitationUiState> = _uiState.asStateFlow()

    private var utteranceAnchorCursor = WordCursor(0, 0)
    private var utteranceBaseAyahs: List<Ayah>? = null
    private val sessionCompletedAyahKeys = mutableSetOf<String>()
    private var lastSyncedCityAndMethod: Pair<String, String>? = null

    private val speechManager = SpeechRecognitionManager(application) { event ->
        handleSpeechEvent(event)
    }

    init {
        viewModelScope.launch {
            audioPlayer.state.collect { audio ->
                _uiState.update { it.copy(audioState = audio) }
            }
        }
        viewModelScope.launch {
            preferences.progressFlow.collect { progressData ->
                speechManager.setSensitivity(progressData.speechSensitivityLevel)
                _uiState.update { it.copy(progress = progressData) }
                val key = progressData.selectedCityId to progressData.prayerCalcMethodId
                if (lastSyncedCityAndMethod != key) {
                    lastSyncedCityAndMethod = key
                    val cached = onlineService.getCachedPrayerTimes(progressData.selectedCityId, progressData.prayerCalcMethodId)
                    if (cached != null) {
                        _uiState.update { it.copy(onlinePrayerTimes = cached) }
                    }
                    refreshOnlinePrayerTimes(silent = true)
                    ReminderScheduler.syncAll(application, progressData)
                }
            }
        }
        viewModelScope.launch {
            val savedMistakes = mistakeStore.loadMistakes()
            _uiState.update { it.copy(mistakes = savedMistakes) }
        }
        viewModelScope.launch {
            val initialProgress = preferences.progressFlow.first()
            if (initialProgress.viewMode == RecitationViewMode.MUSHAF ||
                initialProgress.viewMode == RecitationViewMode.REAL_MUSHAF
            ) {
                loadMushafPage(
                    pageNumber = initialProgress.lastMushafPage,
                    focusSurahNumber = initialProgress.lastSurahNumber
                )
            } else {
                loadSurah(initialProgress.lastSurahNumber)
            }
        }
    }

    fun selectTab(tab: AppTab) {
        if (tab != AppTab.RECITATION && _uiState.value.isListening) {
            stopListening()
        }
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setViewMode(targetMode: RecitationViewMode) {
        val currentMode = _uiState.value.progress.viewMode
        if (currentMode == targetMode) return
        stopListening()
        viewModelScope.launch {
            preferences.setViewMode(targetMode)
            when (targetMode) {
                RecitationViewMode.REAL_MUSHAF -> {
                    val page = _uiState.value.currentMushafPage.coerceIn(1, 604)
                    val leadSurah = repository.getLeadSurahForPage(page)
                    preferences.setLastMushafPage(page)
                    preferences.setLastSurah(leadSurah.number)
                    _uiState.update {
                        it.copy(currentMushafPage = page, currentSurah = leadSurah)
                    }
                }
                RecitationViewMode.MUSHAF -> {
                    val activeSurahNum = _uiState.value.currentSurah.number
                    val targetPage = if (currentMode == RecitationViewMode.REAL_MUSHAF) {
                        _uiState.value.currentMushafPage.coerceIn(1, 604)
                    } else {
                        _uiState.value.ayahs.firstOrNull { it.surahNumber == activeSurahNum }?.page
                            ?: _uiState.value.ayahs.firstOrNull()?.page
                            ?: repository.getFirstPageOfSurah(activeSurahNum)
                    }
                    loadMushafPage(
                        pageNumber = targetPage,
                        focusSurahNumber = if (currentMode == RecitationViewMode.REAL_MUSHAF) null else activeSurahNum
                    )
                }
                RecitationViewMode.CARDS -> {
                    loadSurah(_uiState.value.currentSurah.number)
                }
            }
        }
    }

    fun toggleViewMode() {
        val nextMode = when (_uiState.value.progress.viewMode) {
            RecitationViewMode.REAL_MUSHAF -> RecitationViewMode.MUSHAF
            RecitationViewMode.MUSHAF -> RecitationViewMode.CARDS
            RecitationViewMode.CARDS -> RecitationViewMode.MUSHAF
        }
        setViewMode(nextMode)
    }

    fun onRealMushafPageChanged(page: Int) {
        val safePage = page.coerceIn(1, 604)
        if (_uiState.value.currentMushafPage == safePage) return
        viewModelScope.launch {
            val leadSurah = repository.getLeadSurahForPage(safePage)
            preferences.setLastMushafPage(safePage)
            preferences.setLastSurah(leadSurah.number)
            _uiState.update {
                it.copy(
                    currentMushafPage = safePage,
                    currentSurah = leadSurah
                )
            }
        }
    }

    fun jumpToMushafPageAndOpen(page: Int) {
        val safePage = page.coerceIn(1, 604)
        stopListening()
        viewModelScope.launch {
            val leadSurah = repository.getLeadSurahForPage(safePage)
            preferences.setViewMode(RecitationViewMode.REAL_MUSHAF)
            preferences.setLastMushafPage(safePage)
            preferences.setLastSurah(leadSurah.number)
            _uiState.update {
                it.copy(
                    activeTab = AppTab.RECITATION,
                    currentMushafPage = safePage,
                    currentSurah = leadSurah
                )
            }
        }
    }

    fun selectSurah(surahNumber: Int) {
        stopListening()
        val viewMode = _uiState.value.progress.viewMode
        if (viewMode == RecitationViewMode.MUSHAF || viewMode == RecitationViewMode.REAL_MUSHAF) {
            viewModelScope.launch {
                val page = repository.getFirstPageOfSurah(surahNumber)
                val info = SurahCatalog.findByNumber(surahNumber)
                preferences.setLastSurah(surahNumber)
                preferences.setLastMushafPage(page)
                if (viewMode == RecitationViewMode.REAL_MUSHAF) {
                    _uiState.update { it.copy(currentSurah = info, currentMushafPage = page) }
                } else {
                    loadMushafPage(page, focusSurahNumber = surahNumber)
                }
            }
        } else {
            loadSurah(surahNumber)
        }
    }

    fun goToMushafPage(page: Int) {
        stopListening()
        loadMushafPage(page.coerceIn(1, 604), focusSurahNumber = null)
    }

    fun nextMushafPage() {
        val next = (_uiState.value.currentMushafPage + 1).coerceAtMost(604)
        goToMushafPage(next)
    }

    fun previousMushafPage() {
        val prev = (_uiState.value.currentMushafPage - 1).coerceAtLeast(1)
        goToMushafPage(prev)
    }

    fun retryLoadSurah() {
        val mode = _uiState.value.progress.viewMode
        if (mode == RecitationViewMode.MUSHAF || mode == RecitationViewMode.REAL_MUSHAF) {
            loadMushafPage(
                pageNumber = _uiState.value.currentMushafPage,
                focusSurahNumber = _uiState.value.currentSurah.number
            )
        } else {
            loadSurah(_uiState.value.currentSurah.number)
        }
    }

    private fun loadMushafPage(pageNumber: Int, focusSurahNumber: Int? = null) {
        val safePage = pageNumber.coerceIn(1, 604)
        _uiState.update {
            it.copy(
                currentMushafPage = safePage,
                loadState = SurahLoadState.Loading,
                isSurahCompleted = false,
                activeAyahIndex = 0,
                activeWordIndex = 0,
                liveTranscript = "",
                statusMessage = null,
                isErrorStatus = false
            )
        }
        utteranceBaseAyahs = null
        utteranceAnchorCursor = WordCursor(0, 0)
        sessionCompletedAyahKeys.clear()

        viewModelScope.launch {
            repository.getMushafPage(safePage)
                .onSuccess { pageAyahs ->
                    // Jump directly to the requested surah if this page is shared (e.g. Al-Ghashiyah on p.592)
                    val focusIdx = if (focusSurahNumber != null) {
                        pageAyahs.indexOfFirst { it.surahNumber == focusSurahNumber }.coerceAtLeast(0)
                    } else {
                        0
                    }
                    val preparedAyahs = pageAyahs.mapIndexed { idx, ayah ->
                        ayah.copy(
                            isCompleted = false,
                            words = ayah.words.mapIndexed { wIdx, word ->
                                word.copy(
                                    state = if (idx == focusIdx && wIdx == 0) WordState.CURRENT else WordState.PENDING
                                )
                            }
                        )
                    }
                    val targetSurahNum = preparedAyahs.getOrNull(focusIdx)?.surahNumber
                        ?: focusSurahNumber
                        ?: 1
                    val info = SurahCatalog.findByNumber(targetSurahNum)
                    preferences.setLastMushafPage(safePage)
                    preferences.setLastSurah(targetSurahNum)
                    utteranceAnchorCursor = WordCursor(focusIdx, 0)
                    utteranceBaseAyahs = preparedAyahs
                    _uiState.update {
                        it.copy(
                            currentSurah = info,
                            currentMushafPage = safePage,
                            ayahs = preparedAyahs,
                            loadState = SurahLoadState.Ready,
                            activeAyahIndex = focusIdx,
                            activeWordIndex = 0,
                            isUsingOfflineCopy = true
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            loadState = SurahLoadState.Error,
                            statusMessage = getApplication<Application>().getString(R.string.error_loading_surah),
                            isErrorStatus = true
                        )
                    }
                }
        }
    }

    private fun loadSurah(surahNumber: Int) {
        val info = SurahCatalog.findByNumber(surahNumber)
        _uiState.update {
            it.copy(
                currentSurah = info,
                loadState = SurahLoadState.Loading,
                isSurahCompleted = false,
                activeAyahIndex = 0,
                activeWordIndex = 0,
                liveTranscript = "",
                statusMessage = null,
                isErrorStatus = false
            )
        }
        utteranceBaseAyahs = null
        utteranceAnchorCursor = WordCursor(0, 0)
        sessionCompletedAyahKeys.clear()

        viewModelScope.launch {
            repository.getSurah(surahNumber)
                .onSuccess { content ->
                    val firstPage = content.ayahs.firstOrNull()?.page ?: 1
                    preferences.setLastSurah(surahNumber)
                    preferences.setLastMushafPage(firstPage)
                    utteranceAnchorCursor = WordCursor(0, 0)
                    utteranceBaseAyahs = content.ayahs
                    _uiState.update {
                        it.copy(
                            currentSurah = content.info,
                            currentMushafPage = firstPage,
                            ayahs = content.ayahs,
                            loadState = SurahLoadState.Ready,
                            activeAyahIndex = 0,
                            activeWordIndex = 0,
                            isUsingOfflineCopy = true
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            loadState = SurahLoadState.Error,
                            statusMessage = getApplication<Application>().getString(R.string.error_loading_surah),
                            isErrorStatus = true
                        )
                    }
                }
        }
    }

    fun setMode(mode: RecitationMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun startListening() {
        if (_uiState.value.loadState != SurahLoadState.Ready) return
        if (!speechManager.isAvailable()) {
            _uiState.update {
                it.copy(
                    isListening = false,
                    statusMessage = getApplication<Application>().getString(R.string.speech_unavailable),
                    isErrorStatus = true
                )
            }
            return
        }
        if (_uiState.value.isSurahCompleted) {
            replaySurah()
        }
        audioPlayer.stop()
        speechManager.setSensitivity(_uiState.value.progress.speechSensitivityLevel)
        snapshotAnchorFromCurrentState()
        _uiState.update {
            it.copy(
                isListening = true,
                liveTranscript = "",
                statusMessage = null,
                isErrorStatus = false
            )
        }
        speechManager.startListening()
    }

    fun stopListening() {
        speechManager.stopListening()
        utteranceBaseAyahs = null
        utteranceAnchorCursor = WordCursor(_uiState.value.activeAyahIndex, _uiState.value.activeWordIndex)
        _uiState.update {
            it.copy(
                isListening = false,
                audioLevel = 0f,
                liveTranscript = ""
            )
        }
    }

    fun onMicPermissionDenied() {
        _uiState.update {
            it.copy(
                isListening = false,
                statusMessage = getApplication<Application>().getString(R.string.mic_permission_denied),
                isErrorStatus = true
            )
        }
    }

    fun replayCurrentAyah() {
        val state = _uiState.value
        val targetIndex = state.activeAyahIndex.coerceIn(0, (state.ayahs.size - 1).coerceAtLeast(0))
        if (state.ayahs.isEmpty()) return

        val updated = resetAyahFrom(state.ayahs, targetIndex)
        val activeSurah = updated.getOrNull(targetIndex)?.let { SurahCatalog.findByNumber(it.surahNumber) }
            ?: state.currentSurah
        utteranceBaseAyahs = updated
        utteranceAnchorCursor = WordCursor(targetIndex, 0)
        _uiState.update {
            it.copy(
                currentSurah = activeSurah,
                ayahs = updated,
                activeAyahIndex = targetIndex,
                activeWordIndex = 0,
                isSurahCompleted = false,
                liveTranscript = "",
                statusMessage = null,
                isErrorStatus = false
            )
        }
    }

    fun selectAyah(ayahIndex: Int) {
        jumpToWord(ayahIndex, 0)
    }

    fun jumpToWord(ayahIndex: Int, wordIndex: Int) {
        val state = _uiState.value
        val targetAyah = state.ayahs.getOrNull(ayahIndex) ?: return
        val safeWordIdx = wordIndex.coerceIn(0, (targetAyah.words.size - 1).coerceAtLeast(0))

        val updated = state.ayahs.mapIndexed { aIdx, ayah ->
            ayah.copy(
                words = ayah.words.mapIndexed { wIdx, word ->
                    val newState = when {
                        aIdx == ayahIndex && wIdx == safeWordIdx -> WordState.CURRENT
                        word.state == WordState.CURRENT -> WordState.PENDING
                        else -> word.state
                    }
                    word.copy(state = newState)
                }
            )
        }
        val activeSurah = SurahCatalog.findByNumber(targetAyah.surahNumber)
        utteranceBaseAyahs = updated
        utteranceAnchorCursor = WordCursor(ayahIndex, safeWordIdx)
        _uiState.update {
            it.copy(
                currentSurah = activeSurah,
                ayahs = updated,
                activeAyahIndex = ayahIndex,
                activeWordIndex = safeWordIdx,
                isSurahCompleted = false,
                liveTranscript = ""
            )
        }
    }

    fun nextAyah() {
        val state = _uiState.value
        if (state.ayahs.isEmpty()) return
        if (state.activeAyahIndex < state.ayahs.lastIndex) {
            selectAyah(state.activeAyahIndex + 1)
        } else if (state.progress.viewMode == RecitationViewMode.MUSHAF && state.currentMushafPage < 604) {
            nextMushafPage()
        }
    }

    fun replaySurah() {
        val state = _uiState.value
        if (state.ayahs.isEmpty()) return
        sessionCompletedAyahKeys.clear()
        val updated = state.ayahs.mapIndexed { aIdx, ayah ->
            ayah.copy(
                isCompleted = false,
                words = ayah.words.mapIndexed { wIdx, word ->
                    word.copy(state = if (aIdx == 0 && wIdx == 0) WordState.CURRENT else WordState.PENDING)
                }
            )
        }
        val firstSurah = updated.firstOrNull()?.let { SurahCatalog.findByNumber(it.surahNumber) }
            ?: state.currentSurah
        utteranceBaseAyahs = updated
        utteranceAnchorCursor = WordCursor(0, 0)
        _uiState.update {
            it.copy(
                currentSurah = firstSurah,
                ayahs = updated,
                activeAyahIndex = 0,
                activeWordIndex = 0,
                isSurahCompleted = false,
                liveTranscript = "",
                statusMessage = null,
                isErrorStatus = false
            )
        }
    }

    fun nextSurah() {
        if (_uiState.value.progress.viewMode == RecitationViewMode.MUSHAF) {
            nextMushafPage()
        } else {
            val next = SurahCatalog.nextSurahAfter(_uiState.value.currentSurah.number)
            selectSurah(next.number)
        }
    }

    fun onWordTapped(ayahIndex: Int, wordIndex: Int) {
        val state = _uiState.value
        val ayah = state.ayahs.getOrNull(ayahIndex) ?: return
        val word = ayah.words.getOrNull(wordIndex) ?: return

        val shouldOpenHint = word.state == WordState.MISSED ||
            (state.mode == RecitationMode.MEMORIZATION &&
                (word.state == WordState.PENDING || word.state == WordState.CURRENT || word.state == WordState.HINTED))

        if (shouldOpenHint) {
            _uiState.update { it.copy(hintTarget = HintTarget(ayahIndex, wordIndex, word)) }
        } else {
            jumpToWord(ayahIndex, wordIndex)
        }
    }

    fun dismissWordHint() {
        _uiState.update { it.copy(hintTarget = null) }
    }

    fun revealHintedWord() {
        val target = _uiState.value.hintTarget ?: return
        updateSingleWord(target.ayahIndex, target.wordIndex, WordState.HINTED, advanceIfCurrent = false)
        _uiState.update { it.copy(hintTarget = null) }
    }

    fun skipAndMarkWordMatched() {
        val target = _uiState.value.hintTarget ?: return
        updateSingleWord(target.ayahIndex, target.wordIndex, WordState.MATCHED, advanceIfCurrent = true)
        _uiState.update { it.copy(hintTarget = null) }
    }

    fun resolveMistake(mistakeId: String) {
        val updated = _uiState.value.mistakes.map { item ->
            if (item.id == mistakeId && !item.resolved) {
                viewModelScope.launch { preferences.recordMistakeFixed() }
                item.copy(resolved = true)
            } else {
                item
            }
        }
        _uiState.update { it.copy(mistakes = updated) }
        viewModelScope.launch { mistakeStore.saveMistakes(updated) }
    }

    fun clearResolvedMistakes() {
        val remaining = _uiState.value.mistakes.filterNot { it.resolved }
        _uiState.update { it.copy(mistakes = remaining) }
        viewModelScope.launch { mistakeStore.saveMistakes(remaining) }
    }

    fun clearAllMistakes() {
        _uiState.update { it.copy(mistakes = emptyList()) }
        viewModelScope.launch { mistakeStore.saveMistakes(emptyList()) }
    }

    // Quiz methods
    fun setQuizType(type: QuizType) {
        _uiState.update { it.copy(quiz = it.quiz.copy(type = type)) }
    }

    fun setQuizScope(scope: QuizScope) {
        _uiState.update { it.copy(quiz = it.quiz.copy(scope = scope)) }
    }

    fun startQuiz() {
        val currentQuiz = _uiState.value.quiz
        _uiState.update {
            it.copy(quiz = currentQuiz.copy(isLoading = true, isActive = true, isFinished = false))
        }
        viewModelScope.launch {
            val questions = repository.generateQuizQuestions(
                type = currentQuiz.type,
                scope = currentQuiz.scope,
                currentSurahNumber = _uiState.value.currentSurah.number,
                count = 5
            )
            _uiState.update {
                it.copy(
                    quiz = currentQuiz.copy(
                        isActive = questions.isNotEmpty(),
                        isLoading = false,
                        questions = questions,
                        currentIndex = 0,
                        selectedOptionIndex = null,
                        correctCount = 0,
                        isFinished = false
                    )
                )
            }
        }
    }

    fun selectQuizOption(optionIndex: Int) {
        val quiz = _uiState.value.quiz
        val question = quiz.currentQuestion ?: return
        if (quiz.selectedOptionIndex != null) return

        val isCorrect = optionIndex == question.correctIndex
        _uiState.update {
            it.copy(
                quiz = quiz.copy(
                    selectedOptionIndex = optionIndex,
                    correctCount = if (isCorrect) quiz.correctCount + 1 else quiz.correctCount
                )
            )
        }
    }

    fun nextQuizQuestion() {
        val quiz = _uiState.value.quiz
        if (quiz.currentIndex < quiz.questions.lastIndex) {
            _uiState.update {
                it.copy(
                    quiz = quiz.copy(
                        currentIndex = quiz.currentIndex + 1,
                        selectedOptionIndex = null
                    )
                )
            }
        } else {
            _uiState.update { it.copy(quiz = quiz.copy(isFinished = true)) }
            viewModelScope.launch {
                preferences.recordQuizFinished(quiz.correctCount, quiz.questions.size)
            }
        }
    }

    fun exitQuiz() {
        val q = _uiState.value.quiz
        _uiState.update {
            it.copy(quiz = QuizSessionState(type = q.type, scope = q.scope))
        }
    }

    fun claimChallenge(challengeId: String, rewardXp: Int) {
        viewModelScope.launch {
            preferences.claimChallenge(challengeId, rewardXp)
        }
    }

    fun toggleDarkMode(currentlyDark: Boolean) {
        viewModelScope.launch {
            preferences.setDarkMode(!currentlyDark)
        }
    }

    fun setDailyGoal(goal: Int) {
        viewModelScope.launch {
            preferences.setDailyGoal(goal)
        }
    }

    fun setFontSize(sizeSp: Float) {
        viewModelScope.launch {
            preferences.setFontSize(sizeSp)
        }
    }

    // Comprehensive Islamic Hub actions
    fun toggleBookmarkPage(page: Int) {
        viewModelScope.launch { preferences.toggleBookmarkPage(page) }
    }

    fun toggleReadPage(page: Int) {
        viewModelScope.launch { preferences.toggleReadPage(page) }
    }

    fun toggleMemorizedJuz(juz: Int) {
        viewModelScope.launch { preferences.toggleMemorizedJuz(juz) }
    }

    fun incrementKhatmahCount() {
        viewModelScope.launch { preferences.incrementKhatmahCount() }
    }

    fun incrementTasbih() {
        viewModelScope.launch { preferences.incrementTasbih() }
    }

    fun resetTasbihCycle() {
        viewModelScope.launch { preferences.resetTasbihCycle() }
    }

    fun setTasbihPreset(dhikrId: String) {
        viewModelScope.launch { preferences.setTasbihPreset(dhikrId) }
    }

    fun setTasbihTarget(target: Int) {
        viewModelScope.launch { preferences.setTasbihTarget(target) }
    }

    fun togglePrayerDone(prayerId: String) {
        viewModelScope.launch { preferences.togglePrayerDone(prayerId) }
    }

    fun setSelectedCity(cityId: String) {
        viewModelScope.launch { preferences.setSelectedCity(cityId) }
    }

    fun setPrayerCalcMethod(methodId: String) {
        viewModelScope.launch { preferences.setPrayerCalcMethod(methodId) }
    }

    fun exportBackupJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val json = preferences.exportBackupJson()
            onReady(json)
        }
    }

    fun importBackupJson(json: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = preferences.importBackupJson(json)
            onResult(result.isSuccess)
        }
    }

    // Live Online Prayer Times (Aladhan API with Algeria method 19 & offline cache)
    fun refreshOnlinePrayerTimes(
        overrideLat: Double? = null,
        overrideLng: Double? = null,
        silent: Boolean = false
    ) {
        val progress = _uiState.value.progress
        val city = PrayerCitiesCatalog.findById(progress.selectedCityId)
        val method = PrayerCalcMethod.fromId(progress.prayerCalcMethodId)
        val lat = overrideLat ?: city.latitude
        val lng = overrideLng ?: city.longitude
        val key = if (overrideLat != null && overrideLng != null) "gps_current" else city.id

        _uiState.update { it.copy(isRefreshingPrayers = true, prayerSyncMessage = if (silent) null else "جاري تحديث المواقيت من الإنترنت...") }
        viewModelScope.launch {
            onlineService.fetchPrayerTimes(lat, lng, method, key)
                .onSuccess { result ->
                    _uiState.update {
                        it.copy(
                            onlinePrayerTimes = result,
                            isRefreshingPrayers = false,
                            prayerSyncMessage = if (silent) null else "تم تحديث المواقيت بدقة عبر الإنترنت ✓"
                        )
                    }
                    ReminderScheduler.syncAll(getApplication(), _uiState.value.progress)
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isRefreshingPrayers = false,
                            prayerSyncMessage = if (silent) null else "تعذّر الاتصال — يتم عرض الحساب الفلكي المحفوظ"
                        )
                    }
                }
        }
    }

    // Custom Theme Colors
    fun setThemeColor(themeColorId: String, customHue: Float? = null) {
        viewModelScope.launch {
            preferences.setThemeColor(themeColorId, customHue)
        }
    }

    // Smart Notifications & Reminders
    fun setPrayerNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPrayerNotificationsEnabled(enabled)
            ReminderScheduler.syncAll(getApplication(), _uiState.value.progress.copy(prayerNotificationsEnabled = enabled))
        }
    }

    fun setMorningAzkarReminder(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        viewModelScope.launch {
            preferences.setMorningAzkarReminder(enabled, hour, minute)
            val updated = _uiState.value.progress.copy(
                morningAzkarEnabled = enabled,
                morningAzkarHour = hour ?: _uiState.value.progress.morningAzkarHour,
                morningAzkarMinute = minute ?: _uiState.value.progress.morningAzkarMinute
            )
            ReminderScheduler.syncAll(getApplication(), updated)
        }
    }

    fun setEveningAzkarReminder(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        viewModelScope.launch {
            preferences.setEveningAzkarReminder(enabled, hour, minute)
            val updated = _uiState.value.progress.copy(
                eveningAzkarEnabled = enabled,
                eveningAzkarHour = hour ?: _uiState.value.progress.eveningAzkarHour,
                eveningAzkarMinute = minute ?: _uiState.value.progress.eveningAzkarMinute
            )
            ReminderScheduler.syncAll(getApplication(), updated)
        }
    }

    fun setWirdReminder(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        viewModelScope.launch {
            preferences.setWirdReminder(enabled, hour, minute)
            val updated = _uiState.value.progress.copy(
                wirdReminderEnabled = enabled,
                wirdReminderHour = hour ?: _uiState.value.progress.wirdReminderHour,
                wirdReminderMinute = minute ?: _uiState.value.progress.wirdReminderMinute
            )
            ReminderScheduler.syncAll(getApplication(), updated)
        }
    }

    fun sendTestNotification() {
        ReminderScheduler.sendTestNotification(getApplication())
    }

    // Audio Review References, Radio & Reciter
    fun setSelectedReciter(reciterId: String) {
        viewModelScope.launch { preferences.setSelectedReciter(reciterId) }
    }

    fun setSpeechSensitivity(level: Int) {
        speechManager.setSensitivity(level)
        viewModelScope.launch { preferences.setSpeechSensitivity(level) }
    }

    fun playCurrentAyahAudio(repeatCount: Int = 1) {
        val state = _uiState.value
        val ayah = state.ayahs.getOrNull(state.activeAyahIndex) ?: return
        val reciter = RecitersCatalog.findById(state.progress.selectedReciterId)
        val surahInfo = SurahCatalog.findByNumber(ayah.surahNumber)
        if (state.isListening) stopListening()
        audioPlayer.playAyah(reciter, surahInfo.number, surahInfo.nameArabic, ayah.number, repeatCount)
    }

    fun playAyahAudio(surahNumber: Int, surahName: String, ayahNumber: Int, repeatCount: Int = 1) {
        val state = _uiState.value
        val reciter = RecitersCatalog.findById(state.progress.selectedReciterId)
        if (state.isListening) stopListening()
        audioPlayer.playAyah(reciter, surahNumber, surahName, ayahNumber, repeatCount)
    }

    fun playSurahAudio(surahNumber: Int, surahName: String) {
        val state = _uiState.value
        val reciter = RecitersCatalog.findById(state.progress.selectedReciterId)
        if (state.isListening) stopListening()
        audioPlayer.playSurah(reciter, surahNumber, surahName)
    }

    fun playRadioStation(station: QuranRadioStation) {
        if (_uiState.value.isListening) stopListening()
        audioPlayer.playRadioStream(station.titleArabic, station.streamUrl)
    }

    fun toggleAudioPause() = audioPlayer.togglePauseResume()
    fun stopAudio() = audioPlayer.stop()

    // Jump directly from Error Corrector mistake to that exact Ayah for live re-recitation
    fun practiceMistakeAyah(surahNumber: Int, ayahNumber: Int) {
        stopListening()
        audioPlayer.stop()
        viewModelScope.launch {
            preferences.setViewMode(RecitationViewMode.CARDS)
            repository.getSurah(surahNumber).onSuccess { content ->
                val targetIdx = content.ayahs.indexOfFirst { it.number == ayahNumber }.coerceAtLeast(0)
                val firstPage = content.ayahs.getOrNull(targetIdx)?.page ?: 1
                utteranceAnchorCursor = WordCursor(targetIdx, 0)
                utteranceBaseAyahs = content.ayahs
                _uiState.update {
                    it.copy(
                        activeTab = AppTab.RECITATION,
                        currentSurah = content.info,
                        currentMushafPage = firstPage,
                        ayahs = content.ayahs,
                        activeAyahIndex = targetIdx,
                        activeWordIndex = 0,
                        loadState = SurahLoadState.Ready,
                        isSurahCompleted = false
                    )
                }
            }
        }
    }

    // Online Tafsir Al-Muyassar
    fun loadTafsirForCurrentAyah() {
        val state = _uiState.value
        val ayah = state.ayahs.getOrNull(state.activeAyahIndex) ?: return
        val surahInfo = SurahCatalog.findByNumber(ayah.surahNumber)
        loadTafsirForAyah(surahInfo.number, surahInfo.nameArabic, ayah.number, ayah.text)
    }

    fun loadTafsirForAyah(surahNumber: Int, surahName: String, ayahNumber: Int, ayahText: String = "") {
        _uiState.update {
            it.copy(
                tafsirSheet = TafsirSheetState(
                    surahNumber = surahNumber,
                    surahName = surahName,
                    ayahNumber = ayahNumber,
                    ayahText = ayahText,
                    isLoading = true
                )
            )
        }
        viewModelScope.launch {
            onlineService.fetchAyahTafsir(surahNumber, ayahNumber)
                .onSuccess { res ->
                    _uiState.update { state ->
                        state.copy(
                            tafsirSheet = state.tafsirSheet?.copy(isLoading = false, result = res, errorMessage = null)
                        )
                    }
                }
                .onFailure {
                    _uiState.update { state ->
                        state.copy(
                            tafsirSheet = state.tafsirSheet?.copy(
                                isLoading = false,
                                errorMessage = "تعذّر جلب التفسير الآن. تأكد من اتصال الإنترنت ثم أعد المحاولة."
                            )
                        )
                    }
                }
        }
    }

    fun dismissTafsir() {
        _uiState.update { it.copy(tafsirSheet = null) }
    }

    private fun snapshotAnchorFromCurrentState() {
        val state = _uiState.value
        utteranceBaseAyahs = state.ayahs
        utteranceAnchorCursor = WordCursor(state.activeAyahIndex, state.activeWordIndex)
    }

    private fun handleSpeechEvent(event: SpeechEvent) {
        when (event) {
            SpeechEvent.Ready -> {
                snapshotAnchorFromCurrentState()
                _uiState.update {
                    it.copy(isListening = true, statusMessage = null, isErrorStatus = false)
                }
            }

            is SpeechEvent.RmsChanged -> {
                _uiState.update { it.copy(audioLevel = event.normalizedLevel) }
            }

            is SpeechEvent.PartialAlternatives -> {
                processCandidates(event.candidates, isFinal = false)
            }

            is SpeechEvent.FinalAlternatives -> {
                processCandidates(event.candidates, isFinal = true)
            }

            is SpeechEvent.Error -> {
                val app = getApplication<Application>()
                val message = when (event.errorCode) {
                    SpeechRecognizer.ERROR_AUDIO -> app.getString(R.string.speech_audio_error)
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> app.getString(R.string.speech_network_error)
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> app.getString(R.string.mic_permission_denied)
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> app.getString(R.string.speech_timeout)
                    SpeechRecognizer.ERROR_NO_MATCH -> app.getString(R.string.speech_no_match)
                    else -> app.getString(R.string.speech_unavailable)
                }
                _uiState.update {
                    it.copy(
                        isListening = !event.isFatal,
                        audioLevel = if (event.isFatal) 0f else it.audioLevel,
                        statusMessage = message,
                        isErrorStatus = true
                    )
                }
            }
        }
    }

    private fun processCandidates(candidates: List<String>, isFinal: Boolean) {
        val state = _uiState.value
        val baseAyahs = utteranceBaseAyahs ?: state.ayahs
        if (baseAyahs.isEmpty()) return

        val safeAnchor = WordCursor(
            ayahIndex = utteranceAnchorCursor.ayahIndex.coerceIn(0, baseAyahs.lastIndex),
            wordIndex = utteranceAnchorCursor.wordIndex.coerceAtLeast(0)
        )

        val bestTranscript = RecitationMatcher.pickBestTranscript(
            ayahs = baseAyahs,
            anchorCursor = safeAnchor,
            candidates = candidates
        )
        val tokens = ArabicNormalizer.tokenizeTranscript(bestTranscript)
        if (tokens.isEmpty()) return

        _uiState.update {
            it.copy(
                liveTranscript = bestTranscript,
                statusMessage = null,
                isErrorStatus = false
            )
        }

        val result = RecitationMatcher.alignFromAnchor(
            ayahs = baseAyahs,
            anchorCursor = safeAnchor,
            spokenTokens = tokens,
            recordMistakes = isFinal
        )

        val hasProgress = result.matchedWordCount > 0 || result.missedWordCount > 0
        if (!hasProgress && !isFinal) return

        // Advance utterance anchor cleanly only after Android commits a final segment
        if (isFinal) {
            if (hasProgress) {
                utteranceBaseAyahs = result.ayahs
                utteranceAnchorCursor = result.cursor
            } else {
                utteranceBaseAyahs = baseAyahs
                utteranceAnchorCursor = safeAnchor
            }
        }

        // Persist newly detected mistakes (deduplicated against unresolved items) & auto-resolve fixed ones
        if (result.detectedMistakes.isNotEmpty() || result.resolvedWords.isNotEmpty()) {
            var currentMistakes = _uiState.value.mistakes
            var changed = false

            if (result.resolvedWords.isNotEmpty()) {
                val resolvedSet = result.resolvedWords.toSet()
                currentMistakes = currentMistakes.map { item ->
                    if (!item.resolved && (item.surahNumber to item.expectedWord) in resolvedSet) {
                        changed = true
                        viewModelScope.launch { preferences.recordMistakeFixed() }
                        item.copy(resolved = true)
                    } else {
                        item
                    }
                }
            }

            if (result.detectedMistakes.isNotEmpty()) {
                val existingKeys = currentMistakes
                    .filterNot { it.resolved }
                    .map { Triple(it.surahNumber, it.ayahNumber, it.expectedWord) }
                    .toMutableSet()

                val newRecords = result.detectedMistakes.mapNotNull { m ->
                    val key = Triple(m.surahNumber, m.ayahNumber, m.expectedWord)
                    if (existingKeys.add(key)) {
                        RecitationMistake(
                            id = UUID.randomUUID().toString(),
                            surahNumber = m.surahNumber,
                            surahName = SurahCatalog.findByNumber(m.surahNumber).nameArabic,
                            ayahNumber = m.ayahNumber,
                            expectedWord = m.expectedWord,
                            spokenWord = m.spokenWord,
                            category = m.category.name,
                            explanation = m.explanationArabic,
                            timestampMs = System.currentTimeMillis(),
                            resolved = false
                        )
                    } else null
                }
                if (newRecords.isNotEmpty()) {
                    changed = true
                    currentMistakes = (newRecords + currentMistakes).take(150)
                }
            }

            if (changed) {
                _uiState.update { it.copy(mistakes = currentMistakes) }
                viewModelScope.launch { mistakeStore.saveMistakes(currentMistakes) }
            }
        }

        // Record newly completed ayahs once per session to prevent duplicate XP during partial revisions
        val newlyCompleted = result.completedAyahIndices.mapNotNull { idx ->
            val ayah = result.ayahs.getOrNull(idx) ?: return@mapNotNull null
            val key = "${ayah.surahNumber}_${ayah.number}"
            if (sessionCompletedAyahKeys.add(key)) key else null
        }
        if (newlyCompleted.isNotEmpty()) {
            viewModelScope.launch {
                repeat(newlyCompleted.size) {
                    preferences.recordAyahCompleted()
                }
            }
        }

        val allDone = result.ayahs.isNotEmpty() && result.ayahs.all { it.isCompleted }
        if (allDone && state.progress.viewMode == RecitationViewMode.CARDS) {
            viewModelScope.launch { preferences.recordSurahCompleted(state.currentSurah.number) }
        } else if (allDone) {
            val finishedSurahs = result.ayahs.groupBy { it.surahNumber }
                .filter { (sNum, list) ->
                    val info = SurahCatalog.findByNumber(sNum)
                    list.all { it.isCompleted } && list.size >= info.verseCount
                }.keys
            if (finishedSurahs.isNotEmpty()) {
                viewModelScope.launch {
                    finishedSurahs.forEach { preferences.recordSurahCompleted(it) }
                }
            }
        }

        if (hasProgress) {
            val safeAyahIdx = result.cursor.ayahIndex.coerceIn(0, (result.ayahs.size - 1).coerceAtLeast(0))
            val activeSurah = result.ayahs.getOrNull(safeAyahIdx)?.let { SurahCatalog.findByNumber(it.surahNumber) }
                ?: state.currentSurah

            _uiState.update {
                it.copy(
                    currentSurah = activeSurah,
                    ayahs = result.ayahs,
                    activeAyahIndex = safeAyahIdx,
                    activeWordIndex = result.cursor.wordIndex,
                    isSurahCompleted = allDone
                )
            }
        }

        if (allDone) {
            stopListening()
        }
    }

    private fun resetAyahFrom(ayahs: List<Ayah>, ayahIndex: Int): List<Ayah> =
        ayahs.mapIndexed { aIdx, ayah ->
            when {
                aIdx == ayahIndex -> ayah.copy(
                    isCompleted = false,
                    words = ayah.words.mapIndexed { wIdx, word ->
                        word.copy(state = if (wIdx == 0) WordState.CURRENT else WordState.PENDING)
                    }
                )
                else -> ayah.copy(
                    words = ayah.words.map { word ->
                        if (word.state == WordState.CURRENT) word.copy(state = WordState.PENDING) else word
                    }
                )
            }
        }

    private fun updateSingleWord(
        ayahIndex: Int,
        wordIndex: Int,
        newState: WordState,
        advanceIfCurrent: Boolean
    ) {
        val state = _uiState.value
        val mutableAyahs = state.ayahs.map { it.copy(words = it.words.toMutableList()) }.toMutableList()
        val ayah = mutableAyahs.getOrNull(ayahIndex) ?: return
        val words = ayah.words as MutableList
        if (wordIndex !in words.indices) return

        words[wordIndex] = words[wordIndex].copy(state = newState)

        var nextAyah = state.activeAyahIndex
        var nextWord = state.activeWordIndex
        var completedNow = false

        if (advanceIfCurrent && ayahIndex == state.activeAyahIndex && wordIndex == state.activeWordIndex) {
            if (wordIndex + 1 < words.size) {
                nextWord = wordIndex + 1
                words[nextWord] = words[nextWord].copy(state = WordState.CURRENT)
            } else {
                if (!ayah.isCompleted) {
                    mutableAyahs[ayahIndex] = ayah.copy(isCompleted = true)
                    completedNow = true
                }
                if (ayahIndex + 1 < mutableAyahs.size) {
                    nextAyah = ayahIndex + 1
                    nextWord = 0
                    val nextWords = mutableAyahs[nextAyah].words as MutableList
                    if (nextWords.isNotEmpty()) {
                        nextWords[0] = nextWords[0].copy(state = WordState.CURRENT)
                    }
                }
            }
        }

        if (completedNow) {
            viewModelScope.launch { preferences.recordAyahCompleted() }
        }

        val finalAyahs = mutableAyahs.map { it.copy(words = it.words.toList()) }
        val allDone = finalAyahs.isNotEmpty() && finalAyahs.all { it.isCompleted }

        _uiState.update {
            it.copy(
                ayahs = finalAyahs,
                activeAyahIndex = nextAyah,
                activeWordIndex = nextWord,
                isSurahCompleted = allDone
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        speechManager.destroy()
        audioPlayer.release()
    }
}
