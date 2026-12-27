package com.example

import com.example.speech.ArabicCommandLexicon
import com.example.speech.ArabicNormalizer
import com.example.speech.IgnoreReason
import com.example.speech.RawSpeechUtterance
import com.example.speech.VadNoiseGate
import com.example.speech.VoiceCommand
import com.example.speech.VoiceCommandPipeline
import com.example.speech.VoiceDecision
import com.example.speech.VoicePipelineState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandPipelineTest {

    @Test
    fun backgroundNoiseBurstIsRejectedByVadGate() {
        val gate = VadNoiseGate(minSpeechDurationMs = 160L)
        val pipeline = VoiceCommandPipeline(noiseGate = gate)
        pipeline.onListeningStarted()

        // Steady low ambient hum should not activate speech
        assertFalse(gate.onRmsLevel(0.11f, 100L))
        assertFalse(gate.onRmsLevel(0.13f, 200L))

        // Very short noise spike (50ms) should fail valid burst check
        gate.onRmsLevel(0.55f, 300L)
        gate.onRmsLevel(0.50f, 350L)
        val decision = pipeline.processUtterance(
            RawSpeechUtterance(
                alternatives = listOf("افتح سورة الفاتحة"),
                confidenceScores = listOf(0.95f),
                isInterim = false,
                timestampMs = 350L
            ),
            isCommandModeOnly = true
        )

        assertTrue(decision is VoiceDecision.Ignore)
        assertEquals(IgnoreReason.BACKGROUND_NOISE, (decision as VoiceDecision.Ignore).reason)
        assertTrue(pipeline.pipelineState.value is VoicePipelineState.Retrying)
    }

    @Test
    fun interimResultsNeverExecuteCommands() {
        val pipeline = VoiceCommandPipeline()
        pipeline.onListeningStarted()

        val interimDecision = pipeline.processUtterance(
            RawSpeechUtterance(
                alternatives = listOf("افتح سورة البقرة"),
                isInterim = true,
                timestampMs = 1000L
            ),
            isCommandModeOnly = true
        )

        assertTrue(interimDecision is VoiceDecision.Ignore)
        assertEquals(IgnoreReason.INTERIM_COMMAND_SUPPRESSED, (interimDecision as VoiceDecision.Ignore).reason)
        assertTrue(pipeline.pipelineState.value is VoicePipelineState.Processing)
    }

    @Test
    fun singleShortWordCommandProducesSuggestionsInsteadOfSilentExecution() {
        val pipeline = VoiceCommandPipeline()
        pipeline.onListeningStarted()

        val decision = pipeline.processUtterance(
            RawSpeechUtterance(
                alternatives = listOf("الفلق"),
                confidenceScores = listOf(0.75f),
                isInterim = false,
                timestampMs = 2000L
            ),
            isCommandModeOnly = true
        )

        assertTrue("Expected suggestion bar for single-word surah name, got $decision", decision is VoiceDecision.Suggest)
        val suggest = decision as VoiceDecision.Suggest
        assertTrue(suggest.candidates.isNotEmpty() && suggest.candidates.size <= 3)
        assertTrue(suggest.candidates.any { it.command is VoiceCommand.OpenSurah && it.command.surahNumber == 113 })
        assertTrue(pipeline.pipelineState.value is VoicePipelineState.ConfirmingSuggestion)
    }

    @Test
    fun singleWordStopAndBookmarkRequireConfirmationWhenBorderline() {
        val pipeline = VoiceCommandPipeline()
        pipeline.onListeningStarted()

        val stopDecision = pipeline.processUtterance(
            RawSpeechUtterance(
                alternatives = listOf("وقف"),
                confidenceScores = listOf(0.72f),
                isInterim = false,
                timestampMs = 3000L
            ),
            isCommandModeOnly = true
        )
        assertTrue(stopDecision is VoiceDecision.Suggest)
        val candidates = (stopDecision as VoiceDecision.Suggest).candidates
        assertTrue(candidates.any { it.command == VoiceCommand.StopPlayback })
    }

    @Test
    fun highConfidenceMultiWordCommandExecutesImmediately() {
        val pipeline = VoiceCommandPipeline()
        pipeline.onListeningStarted()

        val decision = pipeline.processUtterance(
            RawSpeechUtterance(
                alternatives = listOf("افتح سورة الكهف"),
                confidenceScores = listOf(0.96f),
                isInterim = false,
                timestampMs = 4000L
            ),
            isCommandModeOnly = true
        )

        assertTrue("Expected immediate execution, got $decision", decision is VoiceDecision.Execute)
        val cmd = (decision as VoiceDecision.Execute).candidate.command
        assertTrue(cmd is VoiceCommand.OpenSurah && cmd.surahNumber == 18)
    }

    @Test
    fun dialectAndTashkeelVariantsResolveAccurately() {
        // Egyptian/Gulf dialect + common ASR misspelling (صورة instead of سورة)
        val yasin = ArabicCommandLexicon.matchCandidates("وديني على ياسين")
        assertTrue(yasin.any { it.command is VoiceCommand.OpenSurah && it.command.surahNumber == 36 })

        val ikhlas = ArabicCommandLexicon.matchCandidates("صُورَةُ الْإِخْلَاصِ")
        assertTrue(ikhlas.any { it.command is VoiceCommand.OpenSurah && it.command.surahNumber == 112 })

        val fatihah = ArabicCommandLexicon.matchCandidates("روح للفاتحه")
        assertTrue(fatihah.any { it.command is VoiceCommand.OpenSurah && it.command.surahNumber == 1 })

        val repeatDialect = ArabicCommandLexicon.matchCandidates("عيد الايه")
        assertTrue(repeatDialect.any { it.command == VoiceCommand.RepeatAyah })

        val pageWord = ArabicCommandLexicon.matchCandidates("صفحه خمسه")
        assertTrue(pageWord.any { it.command == VoiceCommand.GoToPage(5) })

        val ayahArabicDigit = ArabicCommandLexicon.matchCandidates("آية ٣")
        assertTrue(ayahArabicDigit.any { it.command == VoiceCommand.GoToAyah(3) })

        val ayahDialect = ArabicCommandLexicon.matchCandidates("ايه تلاته")
        assertTrue(ayahDialect.any { it.command == VoiceCommand.GoToAyah(3) })
    }

    @Test
    fun lowConfidenceRandomWordTriggersRetryState() {
        val pipeline = VoiceCommandPipeline()
        pipeline.onListeningStarted()

        val decision = pipeline.processUtterance(
            RawSpeechUtterance(
                alternatives = listOf("طاولة كرسي باب"),
                confidenceScores = listOf(0.28f),
                isInterim = false,
                timestampMs = 5000L
            ),
            isCommandModeOnly = true
        )

        assertTrue(decision is VoiceDecision.RetryLowConfidence)
        assertTrue(pipeline.pipelineState.value is VoicePipelineState.Retrying)
    }

    @Test
    fun rapidRepetitionIsDebouncedAndDeduplicated() {
        val pipeline = VoiceCommandPipeline()
        pipeline.onListeningStarted()

        val first = pipeline.processUtterance(
            RawSpeechUtterance(
                alternatives = listOf("افتح سورة الملك"),
                confidenceScores = listOf(0.95f),
                isInterim = false,
                timestampMs = 6000L
            ),
            isCommandModeOnly = true
        )
        assertTrue(first is VoiceDecision.Execute)

        // Immediate repeat inside 220ms debounce window
        val debounced = pipeline.processUtterance(
            RawSpeechUtterance(
                alternatives = listOf("افتح سورة الملك"),
                confidenceScores = listOf(0.95f),
                isInterim = false,
                timestampMs = 6100L
            ),
            isCommandModeOnly = true
        )
        assertTrue(debounced is VoiceDecision.Ignore)
        assertEquals(IgnoreReason.DEBOUNCE_WINDOW, (debounced as VoiceDecision.Ignore).reason)

        // Repeat after debounce window but inside duplicate cooldown (1400ms)
        val duplicate = pipeline.processUtterance(
            RawSpeechUtterance(
                alternatives = listOf("افتح سورة الملك"),
                confidenceScores = listOf(0.95f),
                isInterim = false,
                timestampMs = 6600L
            ),
            isCommandModeOnly = true
        )
        assertTrue(duplicate is VoiceDecision.Ignore)
        assertEquals(IgnoreReason.RAPID_DUPLICATE, (duplicate as VoiceDecision.Ignore).reason)

        // After cooldown passes, same command executes again
        val allowedAgain = pipeline.processUtterance(
            RawSpeechUtterance(
                alternatives = listOf("افتح سورة الملك"),
                confidenceScores = listOf(0.95f),
                isInterim = false,
                timestampMs = 8000L
            ),
            isCommandModeOnly = true
        )
        assertTrue(allowedAgain is VoiceDecision.Execute)
    }

    @Test
    fun offlineModeIsSurfacedInPipelineState() {
        val pipeline = VoiceCommandPipeline()
        pipeline.setOfflineMode(true)
        assertTrue(pipeline.pipelineState.value is VoicePipelineState.Offline)

        pipeline.onListeningStarted()
        val state = pipeline.pipelineState.value
        assertTrue(state is VoicePipelineState.Listening && state.isOffline)
    }

    @Test
    fun strictQuranicRecitationMatchingRemainsStrict() {
        // Ensure command lexicon dialect folding did NOT weaken recitation matching
        val target = ArabicNormalizer.normalizeCandidates("صِرَٰطَ")
        assertFalse(ArabicNormalizer.wordsMatch("سراط", target, strictnessLevel = 0))
        val qul = ArabicNormalizer.normalizeCandidates("قُلْ")
        assertFalse(ArabicNormalizer.wordsMatch("قال", qul, strictnessLevel = 0))
    }
}
