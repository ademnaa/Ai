package com.example.speech

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class QuranAsrAlignmentResult(
    val transcript: String,
    val confidence: Float,
    val latencyMs: Long,
    val alignedTokens: List<String> = emptyList()
)

/**
 * Pluggable interface for a dedicated Quranic ASR / Forced Alignment cloud service.
 * When no custom endpoint URL is configured, the Hybrid Engine uses the real online
 * Android SpeechRecognizer combined with [ConstrainedQuranDecoder] contextual re-scoring.
 */
interface QuranAsrProvider {
    val isConfigured: Boolean
    suspend fun alignAudioClip(
        audioFile: File,
        surahNumber: Int,
        ayahNumber: Int,
        expectedTextArabic: String
    ): Result<QuranAsrAlignmentResult>
}

class CustomQuranAsrHttpClient(
    private val endpointUrlProvider: () -> String
) : QuranAsrProvider {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    override val isConfigured: Boolean
        get() = endpointUrlProvider().trim().startsWith("https://")

    override suspend fun alignAudioClip(
        audioFile: File,
        surahNumber: Int,
        ayahNumber: Int,
        expectedTextArabic: String
    ): Result<QuranAsrAlignmentResult> = withContext(Dispatchers.IO) {
        runCatching {
            val url = endpointUrlProvider().trim()
            require(url.startsWith("https://")) { "لم يُضبط رابط خادم Quran ASR مخصّص" }
            val start = System.currentTimeMillis()
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("surah", surahNumber.toString())
                .addFormDataPart("ayah", ayahNumber.toString())
                .addFormDataPart("expected_text", expectedTextArabic)
                .addFormDataPart("audio", audioFile.name, audioFile.asRequestBody("audio/wav".toMediaType()))
                .build()

            val request = Request.Builder().url(url).post(body).build()
            client.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code}" }
                val root = JSONObject(response.body?.string().orEmpty())
                val transcript = root.optString("transcript", "").trim()
                val conf = root.optDouble("confidence", 0.0).toFloat().coerceIn(0f, 1f)
                val tokensArr = root.optJSONArray("tokens")
                val tokens = if (tokensArr != null) {
                    (0 until tokensArr.length()).mapNotNull { tokensArr.optString(it).takeIf(String::isNotBlank) }
                } else {
                    ArabicNormalizer.tokenizeTranscript(transcript)
                }
                QuranAsrAlignmentResult(
                    transcript = transcript,
                    confidence = conf,
                    latencyMs = System.currentTimeMillis() - start,
                    alignedTokens = tokens
                )
            }
        }
    }
}
