package com.example.ui

import org.json.JSONObject
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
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
import com.example.data.local.OfflinePackManager
import com.example.data.local.StudyLibraryStore
import com.example.data.local.VoiceProfileStore
import com.example.data.model.AudioClipEntry
import com.example.data.model.BookmarkEntry
import com.example.data.model.BookmarkFolder
import com.example.data.model.OfflinePackDescriptor
import com.example.data.model.OfflinePackState
import com.example.data.model.StorageSummary
import com.example.data.model.StudyLibraryData
import com.example.speech.ActiveEngineRoute
import com.example.speech.ArabicNormalizer
import com.example.speech.CalibrationPrompt
import com.example.speech.CalibrationSessionState
import com.example.speech.CalibrationTrialResult
import com.example.speech.CommandCandidate
import com.example.speech.ArabicNormalizer
import com.example.speech.ConstrainedQuranDecoder
import com.example.speech.CustomQuranAsrHttpClient
import com.example.speech.EngineRoutePreference
import com.example.speech.HardNegativeSample
import com.example.speech.HybridEngineState
import com.example.speech.HybridVoiceRouter
import com.example.speech.NetworkHealthSnapshot
import com.example.speech.PhonemeCalibrationEngine
import com.example.speech.RawSpeechUtterance
import com.example.speech.RecitationMatcher
import com.example.speech.RecitationPrecisionMode
import com.example.speech.SpeechEvent
import com.example.speech.SpeechRecognitionManager
import com.example.speech.VoiceCaptureMode
import com.example.speech.VoiceCommand
import com.example.speech.VoiceCommandPipeline
import com.example.speech.VoiceDecision
import com.example.speech.VoicePipelineState
import com.example.speech.VoiceProfile
import com.example.speech.WordCursor
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    val scope: QuizScope = QuizScope.ALL_MEMORIZED,
    val questions: List<QuizQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOptionIndex: Int? = null,
    val correctCount: Int = 0,
    val isFinished: Boolean = false,
    val emptyScopeNotice: Boolean = false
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
    val tafsirSheet: TafsirSheetState? = null,
    // Track 1: Voice accuracy pipeline state machine
    val voicePipelineState: VoicePipelineState = VoicePipelineState.Idle,
    val showRecitationTrainer: Boolean = false,
    // Track 2: Study folders/notes/clips & offline packs
    val studyLibrary: StudyLibraryData = StudyLibraryData(),
    val offlinePacks: List<OfflinePackDescriptor> = emptyList(),
    val offlinePackStates: Map<String, OfflinePackState> = emptyMap(),
    val storageSummary: StorageSummary = StorageSummary(),
    // Hybrid Quranic Recitation & Tracking Engine state
    val hybridEngineState: HybridEngineState = HybridEngineState.Idle,
    val activeEngineRoute: ActiveEngineRoute = ActiveEngineRoute.ONLINE,
    val engineRoutePreference: EngineRoutePreference = EngineRoutePreference.AUTO,
    val precisionMode: RecitationPrecisionMode = RecitationPrecisionMode.FLEXIBLE_MEMORIZATION,
    val lastMatchConfidence: Float = 0f,
    val constrainedVocabCount: Int = 0,
    val hasLocalModelPack: Boolean = false,
    val isNetworkAvailable: Boolean = true,
    val isOfflineRecognizerReady: Boolean = true,
    // Voice & Phoneme Calibration + Hard-Negative Bank
    val voiceProfile: VoiceProfile = VoiceProfile(),
    val hardNegatives: List<HardNegativeSample> = emptyList(),
    val showVoiceCalibration: Boolean = false,
    val calibrationState: CalibrationSessionState = CalibrationSessionState.Idle
) {
    val unresolvedMistakeCount: Int get() = mistakes.count { !it.resolved }
}

private val BACKUP_FILES = listOf(
    "study_library.json", "recitation_mistakes.json", "voice_profile.json", "hard_negative_bank.json"
)

class RecitationViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = QuranRepository(application)
    private val preferences = ProgressPreferences(application)
    private val mistakeStore = MistakeStore(application)
    private val onlineService = IslamicOnlineService(application)
    private val audioPlayer = QuranAudioPlayer()
    private val voicePipeline = VoiceCommandPipeline()
    private val hybridRouter = HybridVoiceRouter()
    private val customQuranAsrClient = CustomQuranAsrHttpClient { _uiState.value.progress.customQuranAsrUrl }
    private val studyStore = StudyLibraryStore(application)
    private val offlinePackManager = OfflinePackManager(application)
    private val voiceProfileStore = VoiceProfileStore(application)

    private val _uiState = MutableStateFlow(RecitationUiState())
    val uiState: StateFlow<RecitationUiState> = _uiState.asStateFlow()

    private var utteranceAnchorCursor = WordCursor(0, 0)
    private var utteranceBaseAyahs: List<Ayah>? = null
    private val sessionCompletedAyahKeys = mutableSetOf<String>()
    private var lastSyncedCityAndMethod: Pair<String, String>? = null
    private var lastOfflineReciterId: String? = null

    // Calibration session scratch state
    private var calibrationPrompts: List<CalibrationPrompt> = emptyList()
    private var calibrationIndex: Int = 0
    private val calibrationTrials = mutableListOf<CalibrationTrialResult>()
    private val calibrationNoiseSamples = mutableListOf<Float>()
    private var calibrationAmbientFloor: Float = 0.10f
    private var calibrationPeakRms: Float = 0f
    private var noiseFloorJob: Job? = null

    private val speechManager = SpeechRecognitionManager(
        context = application,
        onEvent = { event -> handleSpeechEvent(event) },
        biasingPhrases = { upcomingPhrases() }
    )

    /** Heard text for words shown amber, keyed "surah:ayah:wordIndex". */
    private val uncertainHeard = mutableMapOf<String, String>()

    /**
     * Next few verses from the cursor. Only in flexible memorization: biasing in strict mode would
     * push the recognizer to "hear" the correct word when the reciter said something else.
     */
    private fun upcomingPhrases(): List<String> {
        val state = _uiState.value
        if (state.showVoiceCalibration || state.precisionMode != RecitationPrecisionMode.FLEXIBLE_MEMORIZATION) {
            return emptyList()
        }
        return state.ayahs.drop(state.activeAyahIndex).take(4).map { ayah ->
            ayah.words.joinToString(" ") { ArabicNormalizer.normalize(it.text) }
        }
    }

    private fun acceptedPairs(): Set<Pair<String, String>> =
        _uiState.value.hardNegatives
            .filter { it.consentGiven && it.heardWord.isNotBlank() && ' ' !in it.heardWord.trim() }
            .map { ArabicNormalizer.normalize(it.expectedWord) to ArabicNormalizer.normalize(it.heardWord) }
            .toSet()

    private fun checkLocalModelPackPresent(): Boolean {
        val modelDir = File(getApplication<Application>().filesDir, "offline_models")
        return modelDir.exists() && modelDir.listFiles()?.any { it.isFile && it.length() > 0L } == true
    }

    init {
        viewModelScope.launch {
            audioPlayer.state.collect { audio ->
                _uiState.update { it.copy(audioState = audio) }
            }
        }
        viewModelScope.launch {
            voicePipeline.pipelineState.collect { vpState ->
                _uiState.update { it.copy(voicePipelineState = vpState) }
            }
        }
        viewModelScope.launch {
            hybridRouter.engineState.collect { heState ->
                _uiState.update { it.copy(hybridEngineState = heState) }
            }
        }
        viewModelScope.launch {
            hybridRouter.activeRoute.collect { route ->
                _uiState.update { it.copy(activeEngineRoute = route) }
            }
        }
        viewModelScope.launch {
            hybridRouter.routePreference.collect { pref ->
                _uiState.update { it.copy(engineRoutePreference = pref) }
            }
        }
        viewModelScope.launch {
            offlinePackManager.packStates.collect { states ->
                _uiState.update { it.copy(offlinePackStates = states) }
            }
        }
        viewModelScope.launch {
            offlinePackManager.storageSummary.collect { summary ->
                _uiState.update { it.copy(storageSummary = summary) }
            }
        }
        _uiState.update {
            it.copy(
                hasLocalModelPack = checkLocalModelPackPresent(),
                isNetworkAvailable = speechManager.isNetworkConnected(),
                isOfflineRecognizerReady = speechManager.isAvailable()
            )
        }
        viewModelScope.launch {
            preferences.progressFlow.collect { progressData ->
                speechManager.setSensitivity(progressData.speechSensitivityLevel)
                val captureMode = runCatching {
                    VoiceCaptureMode.valueOf(progressData.voiceCaptureMode)
                }.getOrDefault(VoiceCaptureMode.AUTO_CONTINUOUS)
                speechManager.setCaptureMode(captureMode)
                voicePipeline.setNoiseFilterEnabled(progressData.voiceNoiseFilterEnabled)
                val routePref = runCatching {
                    EngineRoutePreference.valueOf(progressData.engineRoutePreference)
                }.getOrDefault(EngineRoutePreference.AUTO)
                val precMode = runCatching {
                    RecitationPrecisionMode.valueOf(progressData.precisionMode)
                }.getOrDefault(RecitationPrecisionMode.FLEXIBLE_MEMORIZATION)
                if (hybridRouter.routePreference.value != routePref) {
                    hybridRouter.setRoutePreference(routePref, speechManager.isNetworkConnected(), System.currentTimeMillis())
                }
                _uiState.update {
                    it.copy(
                        progress = progressData,
                        engineRoutePreference = routePref,
                        precisionMode = precMode
                    )
                }
                if (lastOfflineReciterId != progressData.selectedReciterId) {
                    lastOfflineReciterId = progressData.selectedReciterId
                    _uiState.update {
                        it.copy(offlinePacks = offlinePackManager.availablePacksForReciter(progressData.selectedReciterId))
                    }
                    offlinePackManager.refreshDiskStatus(progressData.selectedReciterId)
                }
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
            val profile = voiceProfileStore.loadProfile()
            val hardNegs = voiceProfileStore.loadHardNegatives()
            voicePipeline.applyVoiceProfile(profile)
            _uiState.update { it.copy(voiceProfile = profile, hardNegatives = hardNegs) }
        }
        viewModelScope.launch {
            val initialProgress = preferences.progressFlow.first()
            val library = studyStore.load(initialProgress.bookmarkedPages)
            _uiState.update { it.copy(studyLibrary = library) }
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
                    val scope = ConstrainedQuranDecoder.buildScope(
                        ayahs = preparedAyahs,
                        anchorCursor = WordCursor(focusIdx, 0),
                        surahNameArabic = info.nameArabic,
                        pageNumber = safePage
                    )
                    hybridRouter.updateScopeMetadata(
                        wordCount = scope.vocabularySize,
                        label = "سورة ${info.nameArabic} • ص $safePage",
                        hasModelPack = checkLocalModelPackPresent(),
                        hasCustomAsr = customQuranAsrClient.isConfigured
                    )
                    _uiState.update {
                        it.copy(
                            currentSurah = info,
                            currentMushafPage = safePage,
                            ayahs = preparedAyahs,
                            loadState = SurahLoadState.Ready,
                            activeAyahIndex = focusIdx,
                            activeWordIndex = 0,
                            isUsingOfflineCopy = true,
                            constrainedVocabCount = scope.vocabularySize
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
                    val scope = ConstrainedQuranDecoder.buildScope(
                        ayahs = content.ayahs,
                        anchorCursor = WordCursor(0, 0),
                        surahNameArabic = content.info.nameArabic,
                        pageNumber = firstPage
                    )
                    hybridRouter.updateScopeMetadata(
                        wordCount = scope.vocabularySize,
                        label = "سورة ${content.info.nameArabic}",
                        hasModelPack = checkLocalModelPackPresent(),
                        hasCustomAsr = customQuranAsrClient.isConfigured
                    )
                    _uiState.update {
                        it.copy(
                            currentSurah = content.info,
                            currentMushafPage = firstPage,
                            ayahs = content.ayahs,
                            loadState = SurahLoadState.Ready,
                            activeAyahIndex = 0,
                            activeWordIndex = 0,
                            isUsingOfflineCopy = true,
                            constrainedVocabCount = scope.vocabularySize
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
        _uiState.update { it.copy(mode = mode, statusMessage = null, isErrorStatus = false) }
    }

    fun dismissStatusMessage() {
        _uiState.update { it.copy(statusMessage = null, isErrorStatus = false) }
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
        val isConnected = speechManager.isNetworkConnected()
        val chosenRoute = hybridRouter.onSessionStarted(isConnected, System.currentTimeMillis())
        val useOffline = chosenRoute == ActiveEngineRoute.OFFLINE
        val scope = ConstrainedQuranDecoder.buildScope(
            ayahs = _uiState.value.ayahs,
            anchorCursor = WordCursor(_uiState.value.activeAyahIndex, _uiState.value.activeWordIndex),
            surahNameArabic = _uiState.value.currentSurah.nameArabic,
            pageNumber = _uiState.value.currentMushafPage
        )
        hybridRouter.updateScopeMetadata(
            wordCount = scope.vocabularySize,
            label = "سورة ${_uiState.value.currentSurah.nameArabic}",
            hasModelPack = checkLocalModelPackPresent(),
            hasCustomAsr = customQuranAsrClient.isConfigured
        )
        voicePipeline.setOfflineMode(useOffline)
        voicePipeline.onListeningStarted()
        snapshotAnchorFromCurrentState()
        _uiState.update {
            it.copy(
                isListening = true,
                liveTranscript = "",
                statusMessage = null,
                isErrorStatus = false,
                activeEngineRoute = chosenRoute,
                constrainedVocabCount = scope.vocabularySize,
                isNetworkAvailable = isConnected
            )
        }
        speechManager.startListening(useOffline = useOffline)
    }

    fun stopListening() {
        speechManager.stopListening()
        voicePipeline.onListeningStopped()
        hybridRouter.onSessionStopped()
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

    fun cycleEngineRoutePreference() {
        val next = when (_uiState.value.engineRoutePreference) {
            EngineRoutePreference.AUTO -> EngineRoutePreference.FORCE_ONLINE
            EngineRoutePreference.FORCE_ONLINE -> EngineRoutePreference.FORCE_OFFLINE
            EngineRoutePreference.FORCE_OFFLINE -> EngineRoutePreference.AUTO
        }
        val isConnected = speechManager.isNetworkConnected()
        val switchedRoute = hybridRouter.setRoutePreference(next, isConnected, System.currentTimeMillis())
        val activeNow = switchedRoute ?: hybridRouter.activeRoute.value
        val useOffline = activeNow == ActiveEngineRoute.OFFLINE
        voicePipeline.setOfflineMode(useOffline)
        if (_uiState.value.isListening && switchedRoute != null) {
            speechManager.switchRouteSeamlessly(useOffline)
        } else {
            speechManager.setActiveRouteOffline(useOffline)
        }
        _uiState.update {
            it.copy(
                engineRoutePreference = next,
                activeEngineRoute = activeNow,
                statusMessage = when {
                    next == EngineRoutePreference.FORCE_ONLINE && !isConnected -> "لا يوجد إنترنت حالياً — متابعة بالأوفلاين"
                    switchedRoute == ActiveEngineRoute.OFFLINE -> "المسار الآن: أوفلاين (مقيّد بالسورة دون انقطاع)"
                    switchedRoute == ActiveEngineRoute.ONLINE -> "المسار الآن: أونلاين (مطابقة سياقية دقيقة)"
                    else -> "توجيه المحرك: ${next.labelArabic}"
                },
                isErrorStatus = false
            )
        }
        viewModelScope.launch { preferences.setEngineRoutePreference(next.name) }
    }

    fun togglePrecisionMode() {
        val next = if (_uiState.value.precisionMode == RecitationPrecisionMode.FLEXIBLE_MEMORIZATION) {
            RecitationPrecisionMode.STRICT_TAJWEED
        } else {
            RecitationPrecisionMode.FLEXIBLE_MEMORIZATION
        }
        _uiState.update {
            it.copy(
                precisionMode = next,
                statusMessage = "وضع الدقة: ${next.labelArabic}",
                isErrorStatus = false
            )
        }
        viewModelScope.launch { preferences.setPrecisionMode(next.name) }
    }

    fun setCustomQuranAsrUrl(url: String) {
        val cleaned = url.trim()
        viewModelScope.launch { preferences.setCustomQuranAsrUrl(cleaned) }
        val hasCustom = cleaned.startsWith("https://")
        hybridRouter.updateScopeMetadata(
            wordCount = _uiState.value.constrainedVocabCount,
            label = "سورة ${_uiState.value.currentSurah.nameArabic}",
            hasModelPack = checkLocalModelPackPresent(),
            hasCustomAsr = hasCustom
        )
        _uiState.update {
            it.copy(
                progress = it.progress.copy(customQuranAsrUrl = cleaned),
                statusMessage = if (hasCustom) "تم حفظ رابط خدمة Quran ASR المخصّصة" else "تمت العودة للمسار الصوتي القياسي",
                isErrorStatus = false
            )
        }
    }

    fun toggleVoiceCaptureMode() {
        val current = runCatching {
            VoiceCaptureMode.valueOf(_uiState.value.progress.voiceCaptureMode)
        }.getOrDefault(VoiceCaptureMode.AUTO_CONTINUOUS)
        val next = if (current == VoiceCaptureMode.AUTO_CONTINUOUS) {
            VoiceCaptureMode.PUSH_TO_TALK
        } else {
            VoiceCaptureMode.AUTO_CONTINUOUS
        }
        speechManager.setCaptureMode(next)
        viewModelScope.launch { preferences.setVoiceCaptureMode(next.name) }
    }

    fun confirmVoiceSuggestion(candidate: CommandCandidate) {
        val decision = voicePipeline.onSuggestionConfirmed(candidate, System.currentTimeMillis())
        if (decision is VoiceDecision.Execute) {
            executeVoiceCommand(decision.candidate.command)
        }
    }

    fun dismissVoiceSuggestions() {
        voicePipeline.onSuggestionDismissed()
    }

    fun retryVoiceCommand() {
        startListening()
    }

    // Smart Recitation Trainer actions
    fun openRecitationTrainer() {
        _uiState.update { it.copy(showRecitationTrainer = true) }
    }

    fun dismissRecitationTrainer() {
        _uiState.update { it.copy(showRecitationTrainer = false) }
    }

    fun startRecitationTraining(
        startAyah: Int,
        endAyah: Int,
        repeatsPerAyah: Int,
        speed: Float,
        pauseSec: Int
    ) {
        val state = _uiState.value
        val reciter = RecitersCatalog.findById(state.progress.selectedReciterId)
        if (state.isListening) stopListening()
        viewModelScope.launch {
            preferences.setAudioPlaybackSpeed(speed)
            preferences.setPauseForReciteSeconds(pauseSec)
        }
        audioPlayer.playRange(
            reciter = reciter,
            surahNumber = state.currentSurah.number,
            surahName = state.currentSurah.nameArabic,
            startAyah = startAyah,
            endAyah = endAyah,
            repeatsPerAyah = repeatsPerAyah,
            speed = speed,
            pauseSecondsForRecite = pauseSec,
            localFileResolver = offlinePackManager::resolveLocalAyahFile
        )
    }

    // Categorized Study Library (Folders, Notes, Audio Clips)
    fun addBookmarkFolder(nameArabic: String) {
        val folder = BookmarkFolder(id = UUID.randomUUID().toString(), nameArabic = nameArabic)
        val updated = _uiState.value.studyLibrary.copy(
            folders = _uiState.value.studyLibrary.folders + folder
        )
        _uiState.update { it.copy(studyLibrary = updated) }
        viewModelScope.launch { studyStore.save(updated) }
    }

    fun addNoteBookmark(
        folderId: String,
        page: Int,
        surahNumber: Int,
        surahName: String,
        note: String,
        ayahNumber: Int? = null
    ) {
        val entry = BookmarkEntry(
            id = UUID.randomUUID().toString(),
            folderId = folderId,
            pageNumber = page.coerceIn(1, 604),
            surahNumber = surahNumber,
            surahNameArabic = surahName,
            ayahNumber = ayahNumber,
            note = note
        )
        val updated = _uiState.value.studyLibrary.copy(
            bookmarks = listOf(entry) + _uiState.value.studyLibrary.bookmarks
        )
        _uiState.update { it.copy(studyLibrary = updated) }
        viewModelScope.launch {
            studyStore.save(updated)
            if (page !in _uiState.value.progress.bookmarkedPages) {
                preferences.toggleBookmarkPage(page)
            }
        }
    }

    fun saveAudioClip(title: String, startAyah: Int, endAyah: Int, speed: Float, pauseSec: Int) {
        val state = _uiState.value
        val clip = AudioClipEntry(
            id = UUID.randomUUID().toString(),
            folderId = StudyLibraryData.DEFAULT_CLIPS_FOLDER_ID,
            titleArabic = title,
            reciterId = state.progress.selectedReciterId,
            surahNumber = state.currentSurah.number,
            surahNameArabic = state.currentSurah.nameArabic,
            startAyah = startAyah,
            endAyah = endAyah,
            speed = speed,
            pauseForReciteSec = pauseSec
        )
        val updated = state.studyLibrary.copy(audioClips = listOf(clip) + state.studyLibrary.audioClips)
        _uiState.update {
            it.copy(
                studyLibrary = updated,
                statusMessage = "تم حفظ المقطع الصوتي في مجلد مقاطع الحفظ",
                isErrorStatus = false
            )
        }
        viewModelScope.launch { studyStore.save(updated) }
    }

    fun playAudioClip(clip: AudioClipEntry) {
        if (_uiState.value.isListening) stopListening()
        val reciter = RecitersCatalog.findById(clip.reciterId)
        audioPlayer.playRange(
            reciter = reciter,
            surahNumber = clip.surahNumber,
            surahName = clip.surahNameArabic,
            startAyah = clip.startAyah,
            endAyah = clip.endAyah,
            repeatsPerAyah = 3,
            speed = clip.speed,
            pauseSecondsForRecite = clip.pauseForReciteSec,
            localFileResolver = offlinePackManager::resolveLocalAyahFile
        )
    }

    fun deleteBookmarkEntry(id: String) {
        val updated = _uiState.value.studyLibrary.copy(
            bookmarks = _uiState.value.studyLibrary.bookmarks.filterNot { it.id == id }
        )
        _uiState.update { it.copy(studyLibrary = updated) }
        viewModelScope.launch { studyStore.save(updated) }
    }

    fun deleteAudioClip(id: String) {
        val updated = _uiState.value.studyLibrary.copy(
            audioClips = _uiState.value.studyLibrary.audioClips.filterNot { it.id == id }
        )
        _uiState.update { it.copy(studyLibrary = updated) }
        viewModelScope.launch { studyStore.save(updated) }
    }

    // Real Offline Packs Manager actions
    fun startOrResumeOfflinePack(descriptor: OfflinePackDescriptor) =
        offlinePackManager.startOrResumePack(descriptor)

    fun pauseOfflinePack(packId: String) =
        offlinePackManager.pausePack(packId)

    fun deleteOfflinePack(descriptor: OfflinePackDescriptor) =
        offlinePackManager.deletePack(descriptor)

    fun openTafsirForMushafPage() {
        val state = _uiState.value
        val firstAyahOnPage = state.ayahs.firstOrNull { it.page == state.currentMushafPage }
            ?: state.ayahs.getOrNull(state.activeAyahIndex)
        val surahNum = firstAyahOnPage?.surahNumber ?: state.currentSurah.number
        val surahInfo = SurahCatalog.findByNumber(surahNum)
        val ayahNum = firstAyahOnPage?.number ?: 1
        loadTafsirForAyah(surahInfo.number, surahInfo.nameArabic, ayahNum, firstAyahOnPage?.text.orEmpty())
    }

    fun stepTafsirAyah(delta: Int) {
        val sheet = _uiState.value.tafsirSheet ?: return
        val info = SurahCatalog.findByNumber(sheet.surahNumber)
        val target = (sheet.ayahNumber + delta).coerceIn(1, info.verseCount)
        if (target == sheet.ayahNumber) return
        val ayahText = _uiState.value.ayahs
            .firstOrNull { it.surahNumber == info.number && it.number == target }?.text.orEmpty()
        loadTafsirForAyah(info.number, info.nameArabic, target, ayahText)
    }

    private fun executeVoiceCommand(command: VoiceCommand) {
        when (command) {
            is VoiceCommand.OpenSurah -> {
                stopListening()
                selectSurah(command.surahNumber)
                _uiState.update { it.copy(statusMessage = "تم فتح سورة ${command.surahNameArabic}", isErrorStatus = false) }
            }
            is VoiceCommand.GoToPage -> {
                stopListening()
                jumpToMushafPageAndOpen(command.pageNumber)
            }
            is VoiceCommand.GoToAyah -> {
                val idx = _uiState.value.ayahs.indexOfFirst { it.number == command.ayahNumber }
                if (idx >= 0) selectAyah(idx)
            }
            VoiceCommand.StopPlayback -> {
                audioPlayer.stop()
                stopListening()
            }
            VoiceCommand.RepeatAyah -> replayCurrentAyah()
            VoiceCommand.NextAyah -> nextAyah()
            VoiceCommand.PreviousAyah -> {
                val prev = (_uiState.value.activeAyahIndex - 1).coerceAtLeast(0)
                if (_uiState.value.ayahs.isNotEmpty()) selectAyah(prev)
            }
            VoiceCommand.SaveBookmark -> {
                val page = _uiState.value.currentMushafPage
                toggleBookmarkPage(page)
                addNoteBookmark(
                    folderId = StudyLibraryData.DEFAULT_BOOKMARKS_FOLDER_ID,
                    page = page,
                    surahNumber = _uiState.value.currentSurah.number,
                    surahName = _uiState.value.currentSurah.nameArabic,
                    note = "علامة محفوظة بأمر صوتي"
                )
            }
            VoiceCommand.OpenTafsir -> openTafsirForMushafPage()
            VoiceCommand.OpenNotes -> selectTab(AppTab.LIBRARY)
            VoiceCommand.OpenTrainer -> openRecitationTrainer()
            VoiceCommand.StartAudio -> playCurrentAyahAudio(repeatCount = 1)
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

    /** Reveals the next hidden word (or the rest of the ayah) without opening a sheet or stopping the mic. */
    fun peekHint(wholeAyah: Boolean) {
        val state = _uiState.value
        val ayah = state.ayahs.getOrNull(state.activeAyahIndex) ?: return
        val hidden = ayah.words.indices.filter {
            it >= state.activeWordIndex &&
                (ayah.words[it].state == WordState.PENDING || ayah.words[it].state == WordState.CURRENT)
        }
        val reveal = if (wholeAyah) hidden else hidden.take(1)
        reveal.forEach { updateSingleWord(state.activeAyahIndex, it, WordState.HINTED, advanceIfCurrent = false) }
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
        _uiState.update { it.copy(quiz = it.quiz.copy(type = type, emptyScopeNotice = false)) }
    }

    fun setQuizScope(scope: QuizScope) {
        _uiState.update { it.copy(quiz = it.quiz.copy(scope = scope, emptyScopeNotice = false)) }
    }

    fun startQuiz() {
        val state = _uiState.value
        val currentQuiz = state.quiz
        val progress = state.progress
        _uiState.update {
            it.copy(
                quiz = currentQuiz.copy(
                    isLoading = true,
                    isActive = true,
                    isFinished = false,
                    emptyScopeNotice = false
                )
            )
        }
        viewModelScope.launch {
            val questions = repository.generateQuizQuestions(
                type = currentQuiz.type,
                scope = currentQuiz.scope,
                currentSurahNumber = state.currentSurah.number,
                completedSurahs = progress.completedSurahs,
                memorizedSurahs = progress.memorizedSurahs,
                memorizedJuz = progress.memorizedJuz,
                memorizedAyahKeys = progress.memorizedAyahKeys,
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
                        isFinished = false,
                        emptyScopeNotice = questions.isEmpty()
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

    fun toggleMemorizedSurah(surahNumber: Int) {
        viewModelScope.launch { preferences.toggleMemorizedSurah(surahNumber) }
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
            val root = JSONObject(preferences.exportBackupJson())
            // Notes, folders, mistakes and the voice profile live in separate files
            val files = JSONObject()
            withContext(Dispatchers.IO) {
                BACKUP_FILES.forEach { name ->
                    val file = File(getApplication<Application>().filesDir, name)
                    if (file.exists()) files.put(name, file.readText())
                }
            }
            onReady(root.put("files", files).toString(2))
        }
    }

    fun importBackupJson(json: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = preferences.importBackupJson(json)
            if (result.isSuccess) restoreBackupFiles(json)
            onResult(result.isSuccess)
        }
    }

    /** Restores the separate data files. Backups made before this have none and leave them untouched. */
    private suspend fun restoreBackupFiles(json: String) {
        val files = runCatching { JSONObject(json).optJSONObject("files") }.getOrNull() ?: return
        withContext(Dispatchers.IO) {
            BACKUP_FILES.forEach { name ->
                val content = files.optString(name)
                if (content.isNotBlank()) {
                    runCatching { File(getApplication<Application>().filesDir, name).writeText(content) }
                }
            }
        }
        val library = studyStore.load(preferences.progressFlow.first().bookmarkedPages)
        val mistakes = mistakeStore.loadMistakes()
        val profile = voiceProfileStore.loadProfile()
        val hardNegatives = voiceProfileStore.loadHardNegatives()
        voicePipeline.applyVoiceProfile(profile)
        _uiState.update {
            it.copy(studyLibrary = library, mistakes = mistakes, voiceProfile = profile, hardNegatives = hardNegatives)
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
        audioPlayer.playAyah(
            reciter = reciter,
            surahNumber = surahInfo.number,
            surahName = surahInfo.nameArabic,
            ayahNumber = ayah.number,
            repeatCount = repeatCount,
            speed = state.progress.audioPlaybackSpeed,
            pauseSecondsForRecite = state.progress.pauseForReciteSeconds,
            localFileResolver = offlinePackManager::resolveLocalAyahFile
        )
    }

    fun playAyahAudio(surahNumber: Int, surahName: String, ayahNumber: Int, repeatCount: Int = 1) {
        val state = _uiState.value
        val reciter = RecitersCatalog.findById(state.progress.selectedReciterId)
        if (state.isListening) stopListening()
        audioPlayer.playAyah(
            reciter = reciter,
            surahNumber = surahNumber,
            surahName = surahName,
            ayahNumber = ayahNumber,
            repeatCount = repeatCount,
            speed = state.progress.audioPlaybackSpeed,
            pauseSecondsForRecite = 0,
            localFileResolver = offlinePackManager::resolveLocalAyahFile
        )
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
        val nowMs = System.currentTimeMillis()
        // Intercept audio events cleanly while the Voice & Phoneme Calibration wizard is active
        if (_uiState.value.showVoiceCalibration &&
            (_uiState.value.calibrationState is CalibrationSessionState.MeasuringNoiseFloor ||
                _uiState.value.calibrationState is CalibrationSessionState.ListeningPrompt)
        ) {
            if (handleCalibrationSpeechEvent(event, nowMs)) return
        }
        when (event) {
            is SpeechEvent.Ready -> {
                snapshotAnchorFromCurrentState()
                // Takes effect on the next recognizer restart, so the current utterance is kept
                hybridRouter.maybeRetryOnline(speechManager.isNetworkConnected(), nowMs)?.let {
                    speechManager.setActiveRouteOffline(false)
                }
                voicePipeline.setOfflineMode(event.isOffline)
                voicePipeline.onListeningStarted()
                _uiState.update {
                    it.copy(isListening = true, statusMessage = null, isErrorStatus = false)
                }
            }

            SpeechEvent.BeginningOfSpeech -> Unit

            SpeechEvent.EndOfSpeech -> Unit

            is SpeechEvent.RmsChanged -> {
                voicePipeline.onRmsChanged(event.normalizedLevel, nowMs)
                _uiState.update { it.copy(audioLevel = event.normalizedLevel) }
            }

            is SpeechEvent.NetworkAvailabilityChanged -> {
                val connected = event.isConnected
                val switchedRoute = hybridRouter.evaluateNetworkHealth(
                    NetworkHealthSnapshot(isConnected = connected),
                    nowMs = nowMs
                )
                _uiState.update { it.copy(isNetworkAvailable = connected) }
                if (switchedRoute != null) {
                    val useOffline = switchedRoute == ActiveEngineRoute.OFFLINE
                    voicePipeline.setOfflineMode(useOffline)
                    if (_uiState.value.isListening) {
                        // Seamless mid-session route switch: NEVER reset cursor, anchor, or matched words
                        speechManager.switchRouteSeamlessly(useOffline)
                        _uiState.update {
                            it.copy(
                                activeEngineRoute = switchedRoute,
                                statusMessage = if (useOffline) {
                                    "انقطع الاتصال — متابعة تلقائية بالأوفلاين دون فقدان موضعك"
                                } else {
                                    "عاد الاتصال الجيد — ترقية تلقائية للأونلاين"
                                },
                                isErrorStatus = false
                            )
                        }
                    } else {
                        speechManager.setActiveRouteOffline(useOffline)
                        _uiState.update { it.copy(activeEngineRoute = switchedRoute) }
                    }
                }
            }

            is SpeechEvent.PartialAlternatives -> {
                if (isFollowingVerse(event.candidates)) {
                    processCandidates(event.candidates, emptyList(), isFinal = false)
                    return
                }
                val isCmdOnly = _uiState.value.progress.viewMode == RecitationViewMode.REAL_MUSHAF
                val decision = voicePipeline.processUtterance(
                    RawSpeechUtterance(
                        alternatives = event.candidates,
                        isInterim = true,
                        timestampMs = nowMs,
                        isOffline = event.isOffline
                    ),
                    isCommandModeOnly = isCmdOnly
                )
                if (decision is VoiceDecision.RouteToRecitation) {
                    processCandidates(
                        candidates = decision.alternatives,
                        asrConfidences = emptyList(),
                        isFinal = false
                    )
                }
            }

            is SpeechEvent.FinalAlternatives -> {
                if (!event.isOffline && event.latencyMs > 0L) {
                    val switched = hybridRouter.onLatencySample(
                        latencyMs = event.latencyMs,
                        isConnected = speechManager.isNetworkConnected(),
                        nowMs = nowMs
                    )
                    if (switched != null && _uiState.value.isListening) {
                        val useOffline = switched == ActiveEngineRoute.OFFLINE
                        voicePipeline.setOfflineMode(useOffline)
                        speechManager.switchRouteSeamlessly(useOffline)
                        _uiState.update {
                            it.copy(
                                activeEngineRoute = switched,
                                statusMessage = if (useOffline) {
                                    "الشبكة بطيئة — تحويل تلقائي للأوفلاين دون انقطاع"
                                } else {
                                    "استجابة ممتازة — ترقية تلقائية للأونلاين"
                                },
                                isErrorStatus = false
                            )
                        }
                    }
                }
                val isCmdOnly = _uiState.value.progress.viewMode == RecitationViewMode.REAL_MUSHAF
                val decision = if (isFollowingVerse(event.candidates)) {
                    VoiceDecision.RouteToRecitation(event.candidates, isInterim = false)
                } else voicePipeline.processUtterance(
                    RawSpeechUtterance(
                        alternatives = event.candidates,
                        confidenceScores = event.confidenceScores,
                        isInterim = false,
                        timestampMs = nowMs,
                        isOffline = event.isOffline
                    ),
                    isCommandModeOnly = isCmdOnly
                )
                when (decision) {
                    is VoiceDecision.Execute -> executeVoiceCommand(decision.candidate.command)
                    is VoiceDecision.RouteToRecitation -> processCandidates(
                        candidates = decision.alternatives,
                        asrConfidences = event.confidenceScores,
                        isFinal = true
                    )
                    is VoiceDecision.Suggest -> {
                        _uiState.update { it.copy(liveTranscript = decision.heardText) }
                    }
                    is VoiceDecision.RetryLowConfidence -> {
                        _uiState.update {
                            it.copy(
                                liveTranscript = decision.heardText,
                                statusMessage = decision.reasonArabic,
                                isErrorStatus = false
                            )
                        }
                    }
                    is VoiceDecision.Ignore -> Unit
                }
                if (_uiState.value.progress.voiceCaptureMode == VoiceCaptureMode.PUSH_TO_TALK.name) {
                    _uiState.update { it.copy(isListening = false, audioLevel = 0f) }
                }
            }

            is SpeechEvent.Error -> {
                val app = getApplication<Application>()
                if (event.isOfflineModelMissing) {
                    _uiState.update {
                        it.copy(
                            isListening = !event.isFatal,
                            statusMessage = "التعرّف العربي دون إنترنت غير مثبّت — نزّل «العربية» من إعدادات الإدخال الصوتي في جوالك",
                            isErrorStatus = true
                        )
                    }
                    return
                }
                if (event.isNetworkError && !event.isFatal && _uiState.value.isListening) {
                    val switched = hybridRouter.onNetworkFailure(
                        isConnected = speechManager.isNetworkConnected(),
                        nowMs = nowMs
                    )
                    val useOffline = (switched ?: hybridRouter.activeRoute.value) == ActiveEngineRoute.OFFLINE
                    voicePipeline.setOfflineMode(useOffline)
                    speechManager.setActiveRouteOffline(useOffline)
                    _uiState.update {
                        it.copy(
                            activeEngineRoute = hybridRouter.activeRoute.value,
                            isListening = true,
                            statusMessage = "ضعف في الاتصال — متابعة تلقائية بالأوفلاين",
                            isErrorStatus = false
                        )
                    }
                    return
                }
                val message = when (event.errorCode) {
                    SpeechRecognizer.ERROR_AUDIO -> app.getString(R.string.speech_audio_error)
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> app.getString(R.string.speech_network_error)
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> app.getString(R.string.mic_permission_denied)
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> app.getString(R.string.speech_timeout)
                    SpeechRecognizer.ERROR_NO_MATCH -> app.getString(R.string.speech_no_match)
                    else -> app.getString(R.string.speech_unavailable)
                }
                val isSoft = event.errorCode == SpeechRecognizer.ERROR_NO_MATCH ||
                    event.errorCode == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                voicePipeline.onError(message, isNetworkError = event.isNetworkError, isSoftRetry = isSoft && !event.isFatal)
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

    private fun isFollowingVerse(candidates: List<String>): Boolean {
        val state = _uiState.value
        if (state.progress.viewMode == RecitationViewMode.REAL_MUSHAF) return false
        val base = utteranceBaseAyahs ?: state.ayahs
        return RecitationMatcher.looksLikeRecitation(base, utteranceAnchorCursor, candidates)
    }

    private fun processCandidates(
        candidates: List<String>,
        asrConfidences: List<Float>,
        isFinal: Boolean
    ) {
        val state = _uiState.value
        val baseAyahs = utteranceBaseAyahs ?: state.ayahs
        if (baseAyahs.isEmpty()) return

        val safeAnchor = WordCursor(
            ayahIndex = utteranceAnchorCursor.ayahIndex.coerceIn(0, baseAyahs.lastIndex),
            wordIndex = utteranceAnchorCursor.wordIndex.coerceAtLeast(0)
        )

        val precisionMode = state.precisionMode
        val activeRoute = hybridRouter.activeRoute.value
        val scope = ConstrainedQuranDecoder.buildScope(
            ayahs = baseAyahs,
            anchorCursor = safeAnchor,
            surahNameArabic = state.currentSurah.nameArabic,
            pageNumber = state.currentMushafPage
        )
        hybridRouter.updateScopeMetadata(
            wordCount = scope.vocabularySize,
            label = "سورة ${state.currentSurah.nameArabic}",
            hasModelPack = checkLocalModelPackPresent(),
            hasCustomAsr = customQuranAsrClient.isConfigured
        )

        val hypothesis = ConstrainedQuranDecoder.decodeBestHypothesis(
            ayahs = baseAyahs,
            anchorCursor = safeAnchor,
            alternatives = candidates,
            asrConfidences = asrConfidences,
            route = activeRoute,
            precisionMode = precisionMode,
            scope = scope,
            voiceProfile = state.voiceProfile,
            acceptedPairs = acceptedPairs()
        )
        if (hypothesis.tokens.isEmpty()) return

        // Interim results NEVER paint red errors; only finalized sliding-window segments judge mistakes
        val result = RecitationMatcher.alignFromAnchor(
            ayahs = baseAyahs,
            anchorCursor = safeAnchor,
            spokenTokens = hypothesis.tokens,
            recordMistakes = isFinal,
            strictnessLevel = precisionMode.strictnessLevel,
            lookaheadOverride = precisionMode.slidingWindowSize,
            acceptedPairs = acceptedPairs()
        )
        result.uncertainWords.forEach { u ->
            result.ayahs.getOrNull(u.ayahIndex)?.let { a ->
                uncertainHeard["${a.surahNumber}:${a.number}:${u.wordIndex}"] = u.spokenWord
            }
        }

        val effectiveConfidence = if (result.alignmentConfidence > 0f) {
            ((result.alignmentConfidence * 0.6f) + (hypothesis.confidence * 0.4f)).coerceIn(0f, 1f)
        } else {
            hypothesis.confidence
        }
        hybridRouter.updateConfidence(effectiveConfidence)

        _uiState.update {
            it.copy(
                liveTranscript = hypothesis.transcript,
                lastMatchConfidence = effectiveConfidence,
                constrainedVocabCount = scope.vocabularySize,
                statusMessage = null,
                isErrorStatus = false
            )
        }

        val hasProgress = result.matchedWordCount > 0 || result.missedWordCount > 0
        if (!hasProgress && !isFinal) return

        // Advance utterance anchor cleanly only after a finalized segment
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
        val newlyCompletedAyahs = result.completedAyahIndices.mapNotNull { idx ->
            val ayah = result.ayahs.getOrNull(idx) ?: return@mapNotNull null
            val key = "${ayah.surahNumber}_${ayah.number}"
            if (sessionCompletedAyahKeys.add(key)) (ayah.surahNumber to ayah.number) else null
        }
        if (newlyCompletedAyahs.isNotEmpty()) {
            viewModelScope.launch {
                newlyCompletedAyahs.forEach { (surahNum, ayahNum) ->
                    preferences.recordAyahCompleted(surahNumber = surahNum, ayahNumber = ayahNum)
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
            viewModelScope.launch {
                preferences.recordAyahCompleted(surahNumber = ayah.surahNumber, ayahNumber = ayah.number)
            }
        }

        mutableAyahs.getOrNull(ayahIndex)?.let { edited ->
            if (!edited.isCompleted && edited.words.all { it.state == WordState.MATCHED }) {
                mutableAyahs[ayahIndex] = edited.copy(isCompleted = true)
                completedNow = true
            }
        }
        val finalAyahs = mutableAyahs.map { it.copy(words = it.words.toList()) }
        utteranceBaseAyahs = finalAyahs
        utteranceAnchorCursor = WordCursor(nextAyah, nextWord)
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

    // --- Voice & Phoneme Calibration Session & Hard-Negative Bank ---

    fun openVoiceCalibration() {
        if (_uiState.value.isListening) {
            stopListening()
        }
        _uiState.update {
            it.copy(
                showVoiceCalibration = true,
                calibrationState = CalibrationSessionState.Idle
            )
        }
    }

    fun dismissVoiceCalibration() {
        noiseFloorJob?.cancel()
        noiseFloorJob = null
        speechManager.stopListening()
        _uiState.update {
            it.copy(
                showVoiceCalibration = false,
                calibrationState = CalibrationSessionState.Idle
            )
        }
    }

    fun startCalibrationSession() {
        noiseFloorJob?.cancel()
        speechManager.stopListening()
        val state = _uiState.value
        calibrationPrompts = PhonemeCalibrationEngine.buildDrillPack(
            surahNameArabic = state.currentSurah.nameArabic,
            activeAyahs = state.ayahs
        )
        calibrationIndex = 0
        calibrationTrials.clear()
        calibrationNoiseSamples.clear()
        calibrationAmbientFloor = 0.10f
        calibrationPeakRms = 0f

        _uiState.update {
            it.copy(calibrationState = CalibrationSessionState.MeasuringNoiseFloor(0.05f, 0.0f))
        }
        val useOffline = hybridRouter.activeRoute.value == ActiveEngineRoute.OFFLINE
        speechManager.startListening(useOffline = useOffline)

        noiseFloorJob = viewModelScope.launch {
            val steps = 10
            val stepDelayMs = 240L
            for (i in 1..steps) {
                delay(stepDelayMs)
                val avgFloor = if (calibrationNoiseSamples.isNotEmpty()) {
                    calibrationNoiseSamples.average().toFloat().coerceIn(0f, 1f)
                } else {
                    0.08f
                }
                calibrationAmbientFloor = avgFloor
                _uiState.update {
                    it.copy(
                        calibrationState = CalibrationSessionState.MeasuringNoiseFloor(
                            progress = i.toFloat() / steps.toFloat(),
                            measuredFloorRms = avgFloor
                        )
                    )
                }
            }
            speechManager.stopListening()
            val first = calibrationPrompts.firstOrNull()
            if (first != null) {
                _uiState.update {
                    it.copy(
                        calibrationState = CalibrationSessionState.PromptReady(
                            promptIndex = 0,
                            totalPrompts = calibrationPrompts.size,
                            prompt = first
                        )
                    )
                }
            } else {
                _uiState.update { it.copy(calibrationState = CalibrationSessionState.Idle) }
            }
        }
    }

    fun recordCalibrationPrompt() {
        val prompt = calibrationPrompts.getOrNull(calibrationIndex) ?: return
        calibrationPeakRms = 0f
        _uiState.update {
            it.copy(
                calibrationState = CalibrationSessionState.ListeningPrompt(
                    promptIndex = calibrationIndex,
                    totalPrompts = calibrationPrompts.size,
                    prompt = prompt,
                    liveRms = 0f
                )
            )
        }
        val useOffline = hybridRouter.activeRoute.value == ActiveEngineRoute.OFFLINE
        speechManager.startListening(useOffline = useOffline)
    }

    fun stopListeningCalibrationPrompt() {
        speechManager.stopListening()
        val cur = _uiState.value.calibrationState
        if (cur is CalibrationSessionState.ListeningPrompt) {
            _uiState.update {
                it.copy(
                    calibrationState = CalibrationSessionState.PromptReady(
                        promptIndex = cur.promptIndex,
                        totalPrompts = cur.totalPrompts,
                        prompt = cur.prompt
                    )
                )
            }
        }
    }

    fun nextCalibrationPrompt() {
        speechManager.stopListening()
        val nextIdx = calibrationIndex + 1
        if (nextIdx >= calibrationPrompts.size) {
            finishCalibrationSession()
        } else {
            calibrationIndex = nextIdx
            _uiState.update {
                it.copy(
                    calibrationState = CalibrationSessionState.PromptReady(
                        promptIndex = calibrationIndex,
                        totalPrompts = calibrationPrompts.size,
                        prompt = calibrationPrompts[calibrationIndex]
                    )
                )
            }
        }
    }

    fun skipCalibrationPrompt() {
        nextCalibrationPrompt()
    }

    fun finishCalibrationSession() {
        noiseFloorJob?.cancel()
        speechManager.stopListening()
        val state = _uiState.value
        val newProfile = PhonemeCalibrationEngine.computeVoiceProfile(
            trials = calibrationTrials.toList(),
            hardNegatives = state.hardNegatives,
            surahNumber = state.currentSurah.number,
            nowMs = System.currentTimeMillis()
        )
        voicePipeline.applyVoiceProfile(newProfile)
        viewModelScope.launch {
            voiceProfileStore.saveProfile(newProfile)
        }
        _uiState.update {
            it.copy(
                voiceProfile = newProfile,
                calibrationState = CalibrationSessionState.Completed(
                    profile = newProfile,
                    trials = calibrationTrials.toList()
                )
            )
        }
    }

    private fun handleCalibrationSpeechEvent(event: SpeechEvent, nowMs: Long): Boolean {
        val calState = _uiState.value.calibrationState
        when (calState) {
            is CalibrationSessionState.MeasuringNoiseFloor -> {
                if (event is SpeechEvent.RmsChanged) {
                    calibrationNoiseSamples.add(event.normalizedLevel)
                    val avg = calibrationNoiseSamples.average().toFloat().coerceIn(0f, 1f)
                    calibrationAmbientFloor = avg
                    _uiState.update {
                        it.copy(calibrationState = calState.copy(measuredFloorRms = avg))
                    }
                }
                return true
            }

            is CalibrationSessionState.ListeningPrompt -> {
                return when (event) {
                    is SpeechEvent.RmsChanged -> {
                        calibrationPeakRms = maxOf(calibrationPeakRms, event.normalizedLevel)
                        _uiState.update {
                            it.copy(calibrationState = calState.copy(liveRms = event.normalizedLevel))
                        }
                        true
                    }
                    is SpeechEvent.FinalAlternatives -> {
                        speechManager.stopListening()
                        val trial = PhonemeCalibrationEngine.evaluateTrial(
                            prompt = calState.prompt,
                            heardAlternatives = event.candidates,
                            ambientRms = calibrationAmbientFloor,
                            peakRms = maxOf(calibrationPeakRms, calibrationAmbientFloor + 0.12f),
                            timestampMs = nowMs
                        )
                        calibrationTrials.removeAll { it.promptId == trial.promptId }
                        calibrationTrials.add(trial)
                        _uiState.update {
                            it.copy(
                                calibrationState = CalibrationSessionState.TrialFeedback(
                                    promptIndex = calState.promptIndex,
                                    totalPrompts = calState.totalPrompts,
                                    result = trial
                                )
                            )
                        }
                        true
                    }
                    is SpeechEvent.Error -> {
                        speechManager.stopListening()
                        _uiState.update {
                            it.copy(
                                calibrationState = CalibrationSessionState.PromptReady(
                                    promptIndex = calState.promptIndex,
                                    totalPrompts = calState.totalPrompts,
                                    prompt = calState.prompt
                                ),
                                statusMessage = "لم يُلتقط صوت واضح — أعد المحاولة",
                                isErrorStatus = false
                            )
                        }
                        true
                    }
                    is SpeechEvent.NetworkAvailabilityChanged -> false
                    else -> true
                }
            }

            else -> return false
        }
    }

    fun resetVoiceProfile() {
        viewModelScope.launch {
            val reset = voiceProfileStore.resetProfile()
            voicePipeline.applyVoiceProfile(reset)
            _uiState.update {
                it.copy(
                    voiceProfile = reset,
                    calibrationState = CalibrationSessionState.Idle,
                    statusMessage = "تم تصفير ملف المعايرة الصوتية",
                    isErrorStatus = false
                )
            }
        }
    }

    fun exportVoiceProfileJson(onReady: (String) -> Unit) {
        val state = _uiState.value
        onReady(voiceProfileStore.exportBundleJson(state.voiceProfile, state.hardNegatives))
    }

    fun importVoiceProfileJson(json: String, onResult: (Boolean) -> Unit) {
        val parsed = voiceProfileStore.importProfileFromJson(json)
        val profile = parsed.getOrNull()
        if (profile == null) {
            onResult(false)
            return
        }
        voicePipeline.applyVoiceProfile(profile)
        viewModelScope.launch {
            voiceProfileStore.saveProfile(profile)
            _uiState.update {
                it.copy(
                    voiceProfile = profile,
                    statusMessage = "تم استيراد ملف المعايرة الصوتية بنجاح",
                    isErrorStatus = false
                )
            }
            onResult(true)
        }
    }

    fun clearHardNegatives() {
        viewModelScope.launch {
            voiceProfileStore.clearHardNegatives()
            val updatedProfile = _uiState.value.voiceProfile.copy(pairHardNegativeCounts = emptyMap())
            if (updatedProfile.isCalibrated) {
                voiceProfileStore.saveProfile(updatedProfile)
            }
            _uiState.update {
                it.copy(
                    hardNegatives = emptyList(),
                    voiceProfile = updatedProfile,
                    statusMessage = "تم مسح بنك العينات المصحّحة",
                    isErrorStatus = false
                )
            }
        }
    }

    /** User states the calibration reading was right: remember what the recognizer hears for those words. */
    fun confirmCalibrationReading() {
        val trial = (_uiState.value.calibrationState as? CalibrationSessionState.TrialFeedback)?.result ?: return
        val expected = ArabicNormalizer.tokenizeTranscript(trial.expectedText)
        val heard = ArabicNormalizer.tokenizeTranscript(trial.heardText)
        val surah = _uiState.value.currentSurah
        if (expected.size == heard.size) {
            expected.zip(heard)
                .filter { (e, h) -> ArabicNormalizer.differsOnlyByConfusableLetters(h, listOf(e)) }
                .forEach { (e, h) -> saveHardNegativeSample(surah.number, surah.nameArabic, 0, e, h) }
        }
        nextCalibrationPrompt()
    }

    fun reportMistakeAsCorrectReading(mistake: RecitationMistake) {
        saveHardNegativeSample(
            surahNumber = mistake.surahNumber,
            surahName = mistake.surahName,
            ayahNumber = mistake.ayahNumber,
            expectedWord = mistake.expectedWord,
            heardWord = mistake.spokenWord
        )
        resolveMistake(mistake.id)
    }

    fun reportHintWordAsCorrectReading(target: HintTarget) {
        val state = _uiState.value
        val ayah = state.ayahs.getOrNull(target.ayahIndex) ?: return
        saveHardNegativeSample(
            surahNumber = ayah.surahNumber,
            surahName = state.currentSurah.nameArabic,
            ayahNumber = ayah.number,
            expectedWord = target.word.text,
            heardWord = uncertainHeard["${ayah.surahNumber}:${ayah.number}:${target.wordIndex}"].orEmpty()
        )
        skipAndMarkWordMatched()
    }

    private fun saveHardNegativeSample(
        surahNumber: Int,
        surahName: String,
        ayahNumber: Int,
        expectedWord: String,
        heardWord: String
    ) {
        val pairKey = PhonemeCalibrationEngine.detectConfusionPair(expectedWord, heardWord)
            ?: "USER_CONFIRMED_CORRECT"
        val entry = HardNegativeSample(
            id = UUID.randomUUID().toString(),
            surahNumber = surahNumber,
            surahName = surahName,
            ayahNumber = ayahNumber,
            expectedWord = expectedWord,
            heardWord = heardWord,
            confusionPairKey = pairKey,
            timestampMs = System.currentTimeMillis(),
            consentGiven = true
        )
        val updatedList = (listOf(entry) + _uiState.value.hardNegatives).take(200)
        val hnCounts = updatedList
            .filter { it.confusionPairKey.isNotBlank() }
            .groupingBy { it.confusionPairKey }
            .eachCount()
        val updatedProfile = _uiState.value.voiceProfile.copy(pairHardNegativeCounts = hnCounts)
        viewModelScope.launch {
            voiceProfileStore.saveHardNegatives(updatedList)
            if (updatedProfile.isCalibrated) {
                voiceProfileStore.saveProfile(updatedProfile)
            }
        }
        _uiState.update {
            it.copy(
                hardNegatives = updatedList,
                voiceProfile = updatedProfile,
                statusMessage = "تم حفظ العينة بإذنك في بنك المعايرة لتحسين الدقة",
                isErrorStatus = false
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        noiseFloorJob?.cancel()
        speechManager.destroy()
        audioPlayer.release()
    }
}
