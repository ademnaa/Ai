package com.example.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class QuranReciter(
    val id: String,
    val nameArabic: String,
    val everyAyahFolder: String,
    val mp3QuranServerBase: String
)

object RecitersCatalog {
    val reciters: List<QuranReciter> = listOf(
        QuranReciter("husary", "محمود خليل الحصري (للحفظ)", "Husary_128kbps", "https://server13.mp3quran.net/husr"),
        QuranReciter("minshawi", "محمد صديق المنشاوي", "Minshawy_Murattal_128kbps", "https://server10.mp3quran.net/minsh"),
        QuranReciter("alafasy", "مشاري راشد العفاسي", "Alafasy_128kbps", "https://server8.mp3quran.net/afs"),
        QuranReciter("maher", "ماهر المعيقلي", "MaherAlMuaiqly128kbps", "https://server12.mp3quran.net/maher"),
        QuranReciter("yasser", "ياسر الدوسري", "Yasser_Ad-Dussary_128kbps", "https://server11.mp3quran.net/yasser"),
        QuranReciter("abdulbasit", "عبد الباسط عبد الصمد", "Abdul_Basit_Murattal_192kbps", "https://server7.mp3quran.net/basit")
    )

    fun findById(id: String): QuranReciter =
        reciters.firstOrNull { it.id == id } ?: reciters.first()

    fun ayahAudioUrl(reciter: QuranReciter, surahNumber: Int, ayahNumber: Int): String {
        val sss = "%03d".format(surahNumber.coerceIn(1, 114))
        val aaa = "%03d".format(ayahNumber.coerceAtLeast(1))
        return "https://everyayah.com/data/${reciter.everyAyahFolder}/$sss$aaa.mp3"
    }

    fun surahAudioUrl(reciter: QuranReciter, surahNumber: Int): String {
        val sss = "%03d".format(surahNumber.coerceIn(1, 114))
        return "${reciter.mp3QuranServerBase}/$sss.mp3"
    }
}

sealed interface AudioPlaybackState {
    data object Idle : AudioPlaybackState
    data class Loading(val label: String) : AudioPlaybackState
    data class Playing(
        val label: String,
        val remainingRepeats: Int,
        val speed: Float = 1.0f,
        val isOfflineLocal: Boolean = false
    ) : AudioPlaybackState
    data class WaitingForRecite(
        val label: String,
        val secondsRemaining: Int,
        val speed: Float = 1.0f
    ) : AudioPlaybackState
    data class Paused(val label: String) : AudioPlaybackState
    data class Error(val message: String) : AudioPlaybackState
}

/**
 * Upgraded Quran audio & smart recitation-trainer engine:
 * - Single ayah or ayah-range repeat (`startAyah..endAyah`)
 * - Playback speed control (0.75x .. 1.5x via PlaybackParams)
 * - Pause-for-user-recitation mode with live countdown between repeats/ayahs
 * - Seamless offline local MP3 playback when a downloaded pack exists
 */
class QuranAudioPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var pauseCountdownJob: Job? = null

    private var currentLabel: String = ""
    private var currentSpeed: Float = 1.0f
    private var currentIsOffline: Boolean = false

    // Range trainer session state
    private var trainerReciter: QuranReciter? = null
    private var trainerSurahNumber: Int = 1
    private var trainerSurahName: String = ""
    private var trainerStartAyah: Int = 1
    private var trainerEndAyah: Int = 1
    private var trainerCurrentAyah: Int = 1
    private var trainerRepeatsPerAyah: Int = 1
    private var trainerCurrentAyahRepeatLeft: Int = 0
    private var trainerInfiniteLoop: Boolean = false
    private var trainerPauseSeconds: Int = 0
    private var trainerLocalFileResolver: ((String, Int, Int) -> File?)? = null

    private val _state = MutableStateFlow<AudioPlaybackState>(AudioPlaybackState.Idle)
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    fun playAyah(
        reciter: QuranReciter,
        surahNumber: Int,
        surahName: String,
        ayahNumber: Int,
        repeatCount: Int = 1, // 0 means infinite loop
        speed: Float = 1.0f,
        pauseSecondsForRecite: Int = 0,
        localFileResolver: ((String, Int, Int) -> File?)? = null
    ) {
        playRange(
            reciter = reciter,
            surahNumber = surahNumber,
            surahName = surahName,
            startAyah = ayahNumber,
            endAyah = ayahNumber,
            repeatsPerAyah = repeatCount,
            speed = speed,
            pauseSecondsForRecite = pauseSecondsForRecite,
            localFileResolver = localFileResolver
        )
    }

    fun playRange(
        reciter: QuranReciter,
        surahNumber: Int,
        surahName: String,
        startAyah: Int,
        endAyah: Int,
        repeatsPerAyah: Int = 1, // 0 = infinite
        speed: Float = 1.0f,
        pauseSecondsForRecite: Int = 0,
        localFileResolver: ((String, Int, Int) -> File?)? = null
    ) {
        stop()
        val safeStart = startAyah.coerceAtLeast(1)
        val safeEnd = endAyah.coerceAtLeast(safeStart)
        trainerReciter = reciter
        trainerSurahNumber = surahNumber
        trainerSurahName = surahName
        trainerStartAyah = safeStart
        trainerEndAyah = safeEnd
        trainerCurrentAyah = safeStart
        trainerRepeatsPerAyah = repeatsPerAyah
        trainerInfiniteLoop = repeatsPerAyah == 0
        trainerCurrentAyahRepeatLeft = if (trainerInfiniteLoop) 0 else (repeatsPerAyah - 1).coerceAtLeast(0)
        currentSpeed = speed.coerceIn(0.75f, 1.5f)
        trainerPauseSeconds = pauseSecondsForRecite.coerceIn(0, 20)
        trainerLocalFileResolver = localFileResolver

        playCurrentTrainerAyah()
    }

    private fun playCurrentTrainerAyah() {
        val reciter = trainerReciter ?: return
        val localFile = trainerLocalFileResolver?.invoke(reciter.id, trainerSurahNumber, trainerCurrentAyah)
        val rangeTag = if (trainerStartAyah == trainerEndAyah) {
            "(${trainerCurrentAyah})"
        } else {
            "(${trainerCurrentAyah} من ${trainerStartAyah}-${trainerEndAyah})"
        }
        val label = "${reciter.nameArabic} • $trainerSurahName $rangeTag"
        val source = localFile?.absolutePath ?: RecitersCatalog.ayahAudioUrl(reciter, trainerSurahNumber, trainerCurrentAyah)
        currentIsOffline = localFile != null
        playSource(
            dataSource = source,
            label = label,
            speed = currentSpeed,
            isOffline = currentIsOffline,
            onCompleted = { handleTrainerAyahCompleted() }
        )
    }

    private fun handleTrainerAyahCompleted() {
        val advanceAction: () -> Unit = {
            when {
                trainerInfiniteLoop -> playCurrentTrainerAyah()
                trainerCurrentAyahRepeatLeft > 0 -> {
                    trainerCurrentAyahRepeatLeft--
                    playCurrentTrainerAyah()
                }
                trainerCurrentAyah < trainerEndAyah -> {
                    trainerCurrentAyah++
                    trainerCurrentAyahRepeatLeft = (trainerRepeatsPerAyah - 1).coerceAtLeast(0)
                    playCurrentTrainerAyah()
                }
                else -> stop()
            }
        }

        if (trainerPauseSeconds > 0) {
            releasePlayerOnly()
            pauseCountdownJob?.cancel()
            pauseCountdownJob = scope.launch {
                for (sec in trainerPauseSeconds downTo 1) {
                    _state.value = AudioPlaybackState.WaitingForRecite(
                        label = "ردّد الآية الآن • $trainerSurahName ($trainerCurrentAyah)",
                        secondsRemaining = sec,
                        speed = currentSpeed
                    )
                    delay(1000L)
                }
                advanceAction()
            }
        } else {
            advanceAction()
        }
    }

    fun playSurah(
        reciter: QuranReciter,
        surahNumber: Int,
        surahName: String,
        speed: Float = 1.0f
    ) {
        stop()
        trainerReciter = null
        currentSpeed = speed.coerceIn(0.75f, 1.5f)
        currentIsOffline = false
        val url = RecitersCatalog.surahAudioUrl(reciter, surahNumber)
        val label = "سورة $surahName • ${reciter.nameArabic}"
        playSource(url, label, currentSpeed, isOffline = false, onCompleted = { stop() })
    }

    fun playRadioStream(nameArabic: String, streamUrl: String) {
        stop()
        trainerReciter = null
        currentSpeed = 1.0f
        currentIsOffline = false
        playSource(streamUrl, nameArabic, 1.0f, isOffline = false, onCompleted = { stop() })
    }

    fun updateSpeed(speed: Float) {
        val safe = speed.coerceIn(0.75f, 1.5f)
        currentSpeed = safe
        val mp = mediaPlayer ?: return
        applySpeed(mp, safe)
        val cur = _state.value
        if (cur is AudioPlaybackState.Playing) {
            _state.value = cur.copy(speed = safe)
        }
    }

    fun togglePauseResume() {
        val cur = _state.value
        if (cur is AudioPlaybackState.WaitingForRecite) {
            pauseCountdownJob?.cancel()
            playCurrentTrainerAyah()
            return
        }
        val player = mediaPlayer ?: return
        when (cur) {
            is AudioPlaybackState.Playing -> {
                runCatching { player.pause() }
                _state.value = AudioPlaybackState.Paused(currentLabel)
            }
            is AudioPlaybackState.Paused -> {
                runCatching {
                    applySpeed(player, currentSpeed)
                    player.start()
                }
                _state.value = AudioPlaybackState.Playing(
                    label = currentLabel,
                    remainingRepeats = if (trainerInfiniteLoop) -1 else trainerCurrentAyahRepeatLeft,
                    speed = currentSpeed,
                    isOfflineLocal = currentIsOffline
                )
            }
            else -> Unit
        }
    }

    fun stop() {
        pauseCountdownJob?.cancel()
        pauseCountdownJob = null
        releasePlayerOnly()
        trainerReciter = null
        trainerCurrentAyahRepeatLeft = 0
        trainerInfiniteLoop = false
        trainerPauseSeconds = 0
        _state.value = AudioPlaybackState.Idle
    }

    private fun releasePlayerOnly() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun playSource(
        dataSource: String,
        label: String,
        speed: Float,
        isOffline: Boolean,
        onCompleted: () -> Unit
    ) {
        releasePlayerOnly()
        currentLabel = label
        _state.value = AudioPlaybackState.Loading(label)

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(dataSource)
                setOnPreparedListener { prepared ->
                    applySpeed(prepared, speed)
                    prepared.start()
                    _state.value = AudioPlaybackState.Playing(
                        label = label,
                        remainingRepeats = if (trainerInfiniteLoop) -1 else trainerCurrentAyahRepeatLeft,
                        speed = speed,
                        isOfflineLocal = isOffline
                    )
                }
                setOnCompletionListener {
                    onCompleted()
                }
                setOnErrorListener { _, _, _ ->
                    _state.value = AudioPlaybackState.Error("تعذّر تشغيل الصوت — تأكد من الإنترنت أو حمّل الحزمة")
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        }.onFailure {
            _state.value = AudioPlaybackState.Error("تعذّر تشغيل الصوت — تأكد من الإنترنت أو حمّل الحزمة")
        }
    }

    private fun applySpeed(mp: MediaPlayer, speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && speed != 1.0f) {
            runCatching {
                val params = PlaybackParams().setSpeed(speed.coerceIn(0.75f, 1.5f))
                mp.playbackParams = params
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val params = mp.playbackParams
                params.speed = 1.0f
                mp.playbackParams = params
            }
        }
    }

    fun release() = stop()
}

data class QuranRadioStation(
    val id: String,
    val titleArabic: String,
    val subtitleArabic: String,
    val streamUrl: String
)

object QuranRadioCatalog {
    val stations: List<QuranRadioStation> = listOf(
        QuranRadioStation("cairo_quran", "إذاعة القرآن الكريم (مصر)", "بث مباشر على مدار الساعة", "https://stream.radiojar.com/8s5u5tpdtwzuv"),
        QuranRadioStation("makkah_quran", "إذاعة القرآن الكريم (مكة)", "تلاوات متواصلة من الحرم", "https://backup.qurango.net/radio/tarateel"),
        QuranRadioStation("alafasy_radio", "تلاوات مشاري العفاسي", "بث صوتي مباشر", "https://backup.qurango.net/radio/mishary_alafasi"),
        QuranRadioStation("maher_radio", "تلاوات ماهر المعيقلي", "بث صوتي مباشر", "https://backup.qurango.net/radio/maher"),
        QuranRadioStation("husary_radio", "تلاوات الحصري المرتل", "بث مناسب للمراجعة والحفظ", "https://backup.qurango.net/radio/mahmoud_khalil_alhussary")
    )
}
