package com.example.data.local

import android.content.Context
import com.example.speech.HardNegativeSample
import com.example.speech.VoiceProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local, privacy-first persistence for the user's calibrated [VoiceProfile] and
 * explicit-consent [HardNegativeSample] regression bank.
 *
 * Strictly separate from existing user data files (`wa_rattil_progress`, `recitation_mistakes.json`,
 * `study_library.json`) so upgrades/resets NEVER touch bookmarks, progress, or streaks.
 */
class VoiceProfileStore(context: Context) {

    private val profileFile = File(context.applicationContext.filesDir, "voice_profile.json")
    private val hardNegFile = File(context.applicationContext.filesDir, "hard_negative_bank.json")

    suspend fun loadProfile(): VoiceProfile = withContext(Dispatchers.IO) {
        if (!profileFile.exists()) return@withContext VoiceProfile()
        runCatching {
            decodeProfileJson(profileFile.readText())
        }.getOrDefault(VoiceProfile())
    }

    suspend fun saveProfile(profile: VoiceProfile) = withContext(Dispatchers.IO) {
        runCatching {
            profileFile.writeText(encodeProfileJson(profile))
        }
    }

    suspend fun resetProfile(): VoiceProfile = withContext(Dispatchers.IO) {
        runCatching { if (profileFile.exists()) profileFile.delete() }
        VoiceProfile()
    }

    suspend fun loadHardNegatives(): List<HardNegativeSample> = withContext(Dispatchers.IO) {
        if (!hardNegFile.exists()) return@withContext emptyList()
        runCatching {
            decodeHardNegativesJson(hardNegFile.readText())
        }.getOrDefault(emptyList())
    }

    suspend fun saveHardNegatives(items: List<HardNegativeSample>) = withContext(Dispatchers.IO) {
        runCatching {
            hardNegFile.writeText(encodeHardNegativesJson(items.take(200)))
        }
    }

    suspend fun clearHardNegatives() = withContext(Dispatchers.IO) {
        runCatching { if (hardNegFile.exists()) hardNegFile.delete() }
    }

    fun exportBundleJson(profile: VoiceProfile, hardNegatives: List<HardNegativeSample>): String =
        JSONObject().apply {
            put("app", "WaRattil")
            put("type", "voice_calibration_bundle")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("profile", JSONObject(encodeProfileJson(profile)))
            put("hardNegatives", JSONArray(encodeHardNegativesJson(hardNegatives)))
        }.toString(2)

    fun importProfileFromJson(jsonString: String): Result<VoiceProfile> = runCatching {
        val root = JSONObject(jsonString)
        val profileObj = if (root.has("profile")) root.getJSONObject("profile") else root
        decodeProfileJson(profileObj.toString())
    }

    companion object {
        fun encodeProfileJson(p: VoiceProfile): String = JSONObject().apply {
            put("profileVersion", p.profileVersion)
            put("isCalibrated", p.isCalibrated)
            put("calibratedAtMs", p.calibratedAtMs)
            put("sampleCount", p.sampleCount)
            put("accuracyPercent", p.accuracyPercent)
            put("vadNoiseThreshold", p.vadNoiseThreshold.toDouble())
            put("wordPaddingMs", p.wordPaddingMs)
            put("confusableTolerance", p.confusableTolerance.toDouble())
            put("contextualRescoreWeight", p.contextualRescoreWeight.toDouble())
            put("activeSurahNumber", p.activeSurahNumber)
            put("pairConfusionCounts", JSONObject().apply {
                p.pairConfusionCounts.forEach { (k, v) -> put(k, v) }
            })
            put("pairHardNegativeCounts", JSONObject().apply {
                p.pairHardNegativeCounts.forEach { (k, v) -> put(k, v) }
            })
        }.toString()

        fun decodeProfileJson(json: String): VoiceProfile {
            val o = JSONObject(json)
            val conf = mutableMapOf<String, Int>()
            o.optJSONObject("pairConfusionCounts")?.let { mapObj ->
                mapObj.keys().forEach { k -> conf[k] = mapObj.optInt(k, 0) }
            }
            val hn = mutableMapOf<String, Int>()
            o.optJSONObject("pairHardNegativeCounts")?.let { mapObj ->
                mapObj.keys().forEach { k -> hn[k] = mapObj.optInt(k, 0) }
            }
            return VoiceProfile(
                profileVersion = o.optInt("profileVersion", 1),
                isCalibrated = o.optBoolean("isCalibrated", false),
                calibratedAtMs = o.optLong("calibratedAtMs", 0L),
                sampleCount = o.optInt("sampleCount", 0),
                accuracyPercent = o.optInt("accuracyPercent", 0).coerceIn(0, 100),
                vadNoiseThreshold = o.optDouble("vadNoiseThreshold", 0.16).toFloat().coerceIn(0.12f, 0.45f),
                wordPaddingMs = o.optLong("wordPaddingMs", 360L).coerceIn(300L, 700L),
                confusableTolerance = o.optDouble("confusableTolerance", 0.0).toFloat().coerceIn(0f, 0.35f),
                contextualRescoreWeight = o.optDouble("contextualRescoreWeight", 1.0).toFloat().coerceIn(1.0f, 1.65f),
                pairConfusionCounts = conf,
                pairHardNegativeCounts = hn,
                activeSurahNumber = o.optInt("activeSurahNumber", 0)
            )
        }

        fun encodeHardNegativesJson(items: List<HardNegativeSample>): String = JSONArray().apply {
            items.forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("surahNumber", item.surahNumber)
                    put("surahName", item.surahName)
                    put("ayahNumber", item.ayahNumber)
                    put("expectedWord", item.expectedWord)
                    put("heardWord", item.heardWord)
                    put("confusionPairKey", item.confusionPairKey)
                    put("timestampMs", item.timestampMs)
                    put("consentGiven", item.consentGiven)
                })
            }
        }.toString()

        fun decodeHardNegativesJson(json: String): List<HardNegativeSample> {
            val arr = JSONArray(json)
            return buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val consent = o.optBoolean("consentGiven", false)
                    if (!consent) continue // Enforce explicit consent even on load
                    add(
                        HardNegativeSample(
                            id = o.optString("id"),
                            surahNumber = o.optInt("surahNumber", 1),
                            surahName = o.optString("surahName"),
                            ayahNumber = o.optInt("ayahNumber", 1),
                            expectedWord = o.optString("expectedWord"),
                            heardWord = o.optString("heardWord"),
                            confusionPairKey = o.optString("confusionPairKey"),
                            timestampMs = o.optLong("timestampMs", 0L),
                            consentGiven = consent
                        )
                    )
                }
            }
        }
    }
}
