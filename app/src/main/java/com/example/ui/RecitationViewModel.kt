package com.example.ui

import android.app.Application
import android.speech.SpeechRecognizer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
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
import com.example.data.model.WordState
import com.example.data.repository.QuranRepository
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
    val quiz: QuizSessionState = QuizSessionState()
) {
    val unresolvedMistakeCount: Int get() = mistakes.count { !it.resolved }
}

class RecitationViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = QuranRepository(application)
    private val preferences = ProgressPreferences(application)
    private val mistakeStore = MistakeStore(application)

    private val _uiState = MutableStateFlow(RecitationUiState())
    val uiState: StateFlow<RecitationUiState> = _uiState.asStateFlow()

    private var lastUtteranceConsumedCount = 0

    private val speechManager = SpeechRecognitionManager(application) { event ->
        handleSpeechEvent(event)
    }

    init {
        viewModelScope.launch {
            preferences.progressFlow.collect { progressData ->
                _uiState.update { it.copy(progress = progressData) }
            }
        }
        viewModelScope.launch {
            val savedMistakes = mistakeStore.loadMistakes()
            _uiState.update { it.copy(mistakes = savedMistakes) }
        }
        viewModelScope.launch {
            val initialProgress = preferences.progressFlow.first()
            if (initialProgress.viewMode == RecitationViewMode.MUSHAF) {
                loadMushafPage(initialProgress.lastMushafPage)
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

    fun toggleViewMode() {
        val currentMode = _uiState.value.progress.viewMode
        val nextMode = if (currentMode == RecitationViewMode.MUSHAF) {
            RecitationViewMode.CARDS
        } else {
            RecitationViewMode.MUSHAF
        }
        stopListening()
        viewModelScope.launch {
            preferences.setViewMode(nextMode)
            if (nextMode == RecitationViewMode.MUSHAF) {
                val targetPage = _uiState.value.ayahs.firstOrNull()?.page
                    ?: repository.getFirstPageOfSurah(_uiState.value.currentSurah.number)
                loadMushafPage(targetPage)
            } else {
                loadSurah(_uiState.value.currentSurah.number)
            }
        }
    }

    fun selectSurah(surahNumber: Int) {
        stopListening()
        if (_uiState.value.progress.viewMode == RecitationViewMode.MUSHAF) {
            viewModelScope.launch {
                val page = repository.getFirstPageOfSurah(surahNumber)
                preferences.setLastSurah(surahNumber)
                loadMushafPage(page)
            }
        } else {
            loadSurah(surahNumber)
        }
    }

    fun goToMushafPage(page: Int) {
        stopListening()
        loadMushafPage(page.coerceIn(1, 604))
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
        if (_uiState.value.progress.viewMode == RecitationViewMode.MUSHAF) {
            loadMushafPage(_uiState.value.currentMushafPage)
        } else {
            loadSurah(_uiState.value.currentSurah.number)
        }
    }

    private fun loadMushafPage(pageNumber: Int) {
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
        lastUtteranceConsumedCount = 0

        viewModelScope.launch {
            repository.getMushafPage(safePage)
                .onSuccess { pageAyahs ->
                    val leadSurahNum = pageAyahs.firstOrNull()?.surahNumber ?: 1
                    val info = SurahCatalog.findByNumber(leadSurahNum)
                    preferences.setLastMushafPage(safePage)
                    preferences.setLastSurah(leadSurahNum)
                    _uiState.update {
                        it.copy(
                            currentSurah = info,
                            currentMushafPage = safePage,
                            ayahs = pageAyahs,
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
        lastUtteranceConsumedCount = 0

        viewModelScope.launch {
            repository.getSurah(surahNumber)
                .onSuccess { content ->
                    val firstPage = content.ayahs.firstOrNull()?.page ?: 1
                    preferences.setLastSurah(surahNumber)
                    preferences.setLastMushafPage(firstPage)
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
        lastUtteranceConsumedCount = 0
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
        lastUtteranceConsumedCount = 0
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

        lastUtteranceConsumedCount = 0
        val updated = resetAyahFrom(state.ayahs, targetIndex)
        _uiState.update {
            it.copy(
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
        val state = _uiState.value
        if (ayahIndex !in state.ayahs.indices) return

        lastUtteranceConsumedCount = 0
        val updated = state.ayahs.mapIndexed { aIdx, ayah ->
            ayah.copy(
                words = ayah.words.mapIndexed { wIdx, word ->
                    val newState = when {
                        aIdx == ayahIndex && wIdx == 0 && word.state != WordState.MATCHED -> WordState.CURRENT
                        word.state == WordState.CURRENT -> WordState.PENDING
                        else -> word.state
                    }
                    word.copy(state = newState)
                }
            )
        }
        _uiState.update {
            it.copy(
                ayahs = updated,
                activeAyahIndex = ayahIndex,
                activeWordIndex = 0,
                isSurahCompleted = false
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
        lastUtteranceConsumedCount = 0
        val updated = state.ayahs.mapIndexed { aIdx, ayah ->
            ayah.copy(
                isCompleted = false,
                words = ayah.words.mapIndexed { wIdx, word ->
                    word.copy(state = if (aIdx == 0 && wIdx == 0) WordState.CURRENT else WordState.PENDING)
                }
            )
        }
        _uiState.update {
            it.copy(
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

    private fun handleSpeechEvent(event: SpeechEvent) {
        when (event) {
            SpeechEvent.Ready -> {
                lastUtteranceConsumedCount = 0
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
                lastUtteranceConsumedCount = 0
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
        val bestTranscript = RecitationMatcher.pickBestTranscript(
            ayahs = state.ayahs,
            startCursor = WordCursor(state.activeAyahIndex, state.activeWordIndex),
            candidates = candidates,
            consumedOffset = lastUtteranceConsumedCount
        )
        val tokens = ArabicNormalizer.tokenizeTranscript(bestTranscript)
        if (tokens.isEmpty()) return

        _uiState.update { it.copy(liveTranscript = bestTranscript, statusMessage = null, isErrorStatus = false) }

        val newTokens = if (tokens.size > lastUtteranceConsumedCount) {
            tokens.subList(lastUtteranceConsumedCount, tokens.size)
        } else {
            emptyList()
        }
        if (newTokens.isEmpty()) return

        val result = RecitationMatcher.matchTokens(
            ayahs = state.ayahs,
            startCursor = WordCursor(state.activeAyahIndex, state.activeWordIndex),
            spokenTokens = newTokens,
            isFinalUtterance = isFinal
        )

        if (result.matchedWordCount > 0 || result.missedWordCount > 0) {
            lastUtteranceConsumedCount = tokens.size
        }

        // Persist newly detected mistakes for the Error Corrector
        if (result.detectedMistakes.isNotEmpty()) {
            val newRecords = result.detectedMistakes.map { m ->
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
            }
            val merged = (newRecords + _uiState.value.mistakes).take(150)
            _uiState.update { it.copy(mistakes = merged) }
            viewModelScope.launch { mistakeStore.saveMistakes(merged) }
        }

        val completedCount = result.completedAyahIndices.size
        if (completedCount > 0) {
            viewModelScope.launch {
                repeat(completedCount) {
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
    }
}
