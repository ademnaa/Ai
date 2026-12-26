package com.example.ui

import android.app.Application
import android.speech.SpeechRecognizer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.ProgressPreferences
import com.example.data.local.UserProgressData
import com.example.data.model.Ayah
import com.example.data.model.AyahWord
import com.example.data.model.RecitationMode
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

data class RecitationUiState(
    val currentSurah: SurahInfo = SurahCatalog.findByNumber(1),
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
    val isUsingOfflineCopy: Boolean = true
)

class RecitationViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = QuranRepository(application)
    private val preferences = ProgressPreferences(application)

    private val _uiState = MutableStateFlow(RecitationUiState())
    val uiState: StateFlow<RecitationUiState> = _uiState.asStateFlow()

    // Tracks tokens already consumed within the current SpeechRecognizer utterance
    // so repeated partial result updates never double-advance on repeated Quranic words.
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
            val initialProgress = preferences.progressFlow.first()
            val startSurah = initialProgress.lastSurahNumber
            refreshCachedSet()
            loadSurah(startSurah)
        }
    }

    fun selectSurah(surahNumber: Int) {
        stopListening()
        loadSurah(surahNumber)
    }

    fun retryLoadSurah() {
        loadSurah(_uiState.value.currentSurah.number)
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
                    preferences.setLastSurah(surahNumber)
                    refreshCachedSet()
                    _uiState.update {
                        it.copy(
                            currentSurah = content.info,
                            ayahs = content.ayahs,
                            loadState = SurahLoadState.Ready,
                            activeAyahIndex = 0,
                            activeWordIndex = 0,
                            isUsingOfflineCopy = content.fromCacheOrOffline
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

    private fun refreshCachedSet() {
        val cached = SurahCatalog.allSurahs
            .filter { repository.isSurahCachedOrBundled(it.number) }
            .map { it.number }
            .toSet()
        _uiState.update { it.copy(cachedSurahNumbers = cached) }
    }

    fun setMode(mode: RecitationMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleListening() {
        if (_uiState.value.isListening) {
            stopListening()
        } else {
            startListening()
        }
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
        val nextIdx = (state.activeAyahIndex + 1).coerceAtMost(state.ayahs.lastIndex)
        if (nextIdx == state.activeAyahIndex && state.isSurahCompleted) return
        selectAyah(nextIdx)
    }

    fun previousAyah() {
        val state = _uiState.value
        if (state.ayahs.isEmpty()) return
        val prevIdx = (state.activeAyahIndex - 1).coerceAtLeast(0)
        selectAyah(prevIdx)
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
        val next = SurahCatalog.nextSurahAfter(_uiState.value.currentSurah.number)
        selectSurah(next.number)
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
                    it.copy(
                        isListening = true,
                        statusMessage = null,
                        isErrorStatus = false
                    )
                }
            }

            is SpeechEvent.RmsChanged -> {
                _uiState.update { it.copy(audioLevel = event.normalizedLevel) }
            }

            is SpeechEvent.PartialText -> {
                processTranscript(event.text, isFinal = false)
            }

            is SpeechEvent.FinalText -> {
                processTranscript(event.text, isFinal = true)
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

    private fun processTranscript(rawText: String, isFinal: Boolean) {
        val tokens = ArabicNormalizer.tokenizeTranscript(rawText)
        if (tokens.isEmpty()) return

        _uiState.update { it.copy(liveTranscript = rawText, statusMessage = null, isErrorStatus = false) }

        val newTokens = if (tokens.size > lastUtteranceConsumedCount) {
            tokens.subList(lastUtteranceConsumedCount, tokens.size)
        } else if (isFinal) {
            // Re-check last token only if partial stream had already matched earlier ones
            emptyList()
        } else {
            emptyList()
        }

        if (newTokens.isEmpty()) return

        val state = _uiState.value
        val result = RecitationMatcher.matchTokens(
            ayahs = state.ayahs,
            startCursor = WordCursor(state.activeAyahIndex, state.activeWordIndex),
            spokenTokens = newTokens,
            isFinalUtterance = isFinal
        )

        if (result.matchedWordCount > 0 || result.missedWordCount > 0) {
            lastUtteranceConsumedCount = tokens.size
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
        val safeAyahIdx = result.cursor.ayahIndex.coerceIn(0, (result.ayahs.size - 1).coerceAtLeast(0))

        _uiState.update {
            it.copy(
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
