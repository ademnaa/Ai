package com.example.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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
    data class Playing(val label: String, val remainingRepeats: Int) : AudioPlaybackState
    data class Paused(val label: String) : AudioPlaybackState
    data class Error(val message: String) : AudioPlaybackState
}

/**
 * Lightweight streaming audio engine for real Quran Ayah review (with repeat loop)
 * and full Surah playback using authentic free CDNs (everyayah.com & mp3quran.net).
 */
class QuranAudioPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var currentUrl: String? = null
    private var currentLabel: String = ""
    private var repeatsLeft: Int = 0
    private var infiniteLoop: Boolean = false

    private val _state = MutableStateFlow<AudioPlaybackState>(AudioPlaybackState.Idle)
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    fun playAyah(
        reciter: QuranReciter,
        surahNumber: Int,
        surahName: String,
        ayahNumber: Int,
        repeatCount: Int = 1 // 0 means infinite loop
    ) {
        val url = RecitersCatalog.ayahAudioUrl(reciter, surahNumber, ayahNumber)
        val label = "${reciter.nameArabic} • $surahName ($ayahNumber)"
        playUrl(url, label, repeatCount)
    }

    fun playSurah(
        reciter: QuranReciter,
        surahNumber: Int,
        surahName: String
    ) {
        val url = RecitersCatalog.surahAudioUrl(reciter, surahNumber)
        val label = "سورة $surahName • ${reciter.nameArabic}"
        playUrl(url, label, repeatCount = 1)
    }

    fun playRadioStream(nameArabic: String, streamUrl: String) {
        playUrl(streamUrl, nameArabic, repeatCount = 1)
    }

    fun togglePauseResume() {
        val player = mediaPlayer ?: return
        when (_state.value) {
            is AudioPlaybackState.Playing -> {
                runCatching { player.pause() }
                _state.value = AudioPlaybackState.Paused(currentLabel)
            }
            is AudioPlaybackState.Paused -> {
                runCatching { player.start() }
                _state.value = AudioPlaybackState.Playing(currentLabel, if (infiniteLoop) -1 else repeatsLeft)
            }
            else -> Unit
        }
    }

    fun stop() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        currentUrl = null
        repeatsLeft = 0
        infiniteLoop = false
        _state.value = AudioPlaybackState.Idle
    }

    private fun playUrl(url: String, label: String, repeatCount: Int) {
        stop()
        currentUrl = url
        currentLabel = label
        infiniteLoop = repeatCount == 0
        repeatsLeft = if (infiniteLoop) 0 else (repeatCount - 1).coerceAtLeast(0)
        _state.value = AudioPlaybackState.Loading(label)

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(url)
                setOnPreparedListener { prepared ->
                    prepared.start()
                    _state.value = AudioPlaybackState.Playing(label, if (infiniteLoop) -1 else repeatsLeft)
                }
                setOnCompletionListener { completed ->
                    if (infiniteLoop || repeatsLeft > 0) {
                        if (!infiniteLoop) repeatsLeft--
                        runCatching {
                            completed.seekTo(0)
                            completed.start()
                            _state.value = AudioPlaybackState.Playing(label, if (infiniteLoop) -1 else repeatsLeft)
                        }.onFailure { stop() }
                    } else {
                        stop()
                    }
                }
                setOnErrorListener { _, _, _ ->
                    _state.value = AudioPlaybackState.Error("تعذّر تشغيل الصوت — تأكد من اتصال الإنترنت")
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        }.onFailure {
            _state.value = AudioPlaybackState.Error("تعذّر تشغيل الصوت — تأكد من اتصال الإنترنت")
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
