package com.memento.speech.engine

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.memento.speech.model.SenseVoiceAndroidRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Phase 3 end-to-end validation on device/emulator:
 *
 *   real SenseVoice TFLite model (bundled via .tools/models -> generated assets)
 *   -> SenseVoiceStreamingEngine (Kotlin fbank/LFR/CMVN, LiteRT sv_63, CTC, transcript assembly)
 *   -> StateFlow partial/final results.
 *
 * The model assets are read from the target app's assets and copied into the *test* APK's files
 * directory because the instrumentation process has a different UID. The production path uses
 * the target app's files dir (same code, default arguments).
 *
 * Prerequisites: run `python scripts/fetch_models.py` and build/install the debug APK with model
 * assets. When the model is not bundled the test is skipped rather than silently passing with a
 * fake model.
 */
@RunWith(AndroidJUnit4::class)
class SenseVoiceEngineAndroidTest {
    private val tag = "Phase3Engine"
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext
    private val testContext = instrumentation.context
    private val config = AsrEngineConfig()

    @Test
    fun realModel_streamsChunksAndFinalizes_shortAndLongClips() = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled in the debug APK; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        val expectations = JSONObject(assetText("phase3/expectations.json"))
        // The instrumentation process runs under the target app's package identity; use the
        // target app's internal storage, which is also the production storage location.
        val storageDir = File(targetContext.filesDir, "asr-test-model")

        val environmentResult = withTimeout(120_000) {
            SenseVoiceAndroidRuntime.prepare(
                context = targetContext,
                numThreads = 4,
                assetContext = targetContext,
                storageDir = storageDir,
            )
        }
        assertTrue(
            "resource preparation failed: ${environmentResult.exceptionOrNull()}",
            environmentResult.isSuccess,
        )
        val engine = SenseVoiceStreamingEngine(
            environment = environmentResult.getOrThrow(),
            config = config,
            dispatcher = Dispatchers.Default,
        )
        val initialized = withTimeout(180_000) { engine.initialize() }
        assertTrue("engine initialization failed: ${initialized.exceptionOrNull()}", initialized.isSuccess)
        assertEquals(AsrEngineState.Ready, engine.state.value)

        try {
            val cosy = readWav("phase3/cosyvoice_zh.wav")
            val cosyExpected = expectations.getJSONObject("cosyvoice_zh").getString("expected_text")
            runClip(engine, cosy, cosyExpected, "cosyvoice_zh")

            // A new session must start clean and must not inherit the previous transcript.
            val fleurs = readWav("phase3/fleurs_zh_01.wav")
            val fleursExpected = expectations.getJSONObject("fleurs_zh_01").getString("expected_text")
            runClip(engine, fleurs, fleursExpected, "fleurs_zh_01")
        } finally {
            withTimeout(60_000) { engine.close() }
        }
        assertEquals(AsrEngineState.Released, engine.state.value)
    }

    private suspend fun runClip(
        engine: SenseVoiceStreamingEngine,
        audio: FloatArray,
        expectedText: String,
        name: String,
    ) {
        val started = withTimeout(30_000) { engine.startSession() }
        assertTrue("$name startSession failed: ${started.exceptionOrNull()}", started.isSuccess)
        assertEquals(AsrEngineState.Listening, engine.state.value)
        assertEquals("", engine.results.value.text)

        var sawPartial = false
        var sawConfirmedBeforeFinish = false
        var nonFinalUpdates = 0
        val result = withTimeout(300_000) {
            var offset = 0
            while (offset < audio.size) {
                val end = minOf(offset + CHUNK_SAMPLES, audio.size)
                val update = engine.acceptAudio(audio.copyOfRange(offset, end))
                assertFalse("$name must not be final before finishSession()", update.isFinal)
                if (update.partialText.isNotEmpty() || update.confirmedText.isNotEmpty()) {
                    nonFinalUpdates++
                }
                if (update.partialText.isNotEmpty()) sawPartial = true
                if (update.confirmedText.isNotEmpty()) sawConfirmedBeforeFinish = true
                offset = end
            }
            engine.finishSession()
        }
        val stats = engine.performance.value
        val normalizedExpected = normalize(expectedText)
        val normalizedActual = normalize(result.text)
        val cer = characterErrorRate(normalizedExpected, normalizedActual)
        Log.i(
            tag,
            "$name finalized=${result.isFinal} confirmedChars=${normalizedActual.length} " +
                "cer=${"%.4f".format(cer)} nonFinalUpdates=$nonFinalUpdates " +
                "sawPartial=$sawPartial sawConfirmed=$sawConfirmedBeforeFinish " +
                "windows=${stats.windowCount} audioMs=${stats.audioProcessedMs} " +
                "featureMs=${stats.featureMs} inferenceMs=${stats.inferenceMs} " +
                "rtf=${"%.4f".format(stats.realTimeFactor)} " +
                "text=${result.text}",
        )
        assertTrue(result.isFinal)
        assertEquals("", result.partialText)
        assertTrue("$name produced empty final text", normalizedActual.isNotEmpty())
        assertTrue("$name exposed no partial updates", sawPartial)
        assertTrue("$name produced too few partial updates: $nonFinalUpdates", nonFinalUpdates >= 2)
        assertTrue("$name CER $cer vs Phase 1 full-clip transcript is too high", cer <= MAX_CER)
        assertTrue("$name should have performance stats", stats.windowCount > 0 && stats.audioProcessedMs > 0)
        assertEquals(AsrEngineState.Ready, engine.state.value)
    }

    private fun normalize(text: String): String =
        text.filter { it.isLetterOrDigit() }.lowercase()

    /** Character edit distance / reference length, matching the Phase 1 CER definition. */
    private fun characterErrorRate(reference: String, hypothesis: String): Double {
        if (reference.isEmpty()) return if (hypothesis.isEmpty()) 0.0 else Double.POSITIVE_INFINITY
        var previous = IntArray(hypothesis.length + 1) { it }
        for (i in 1..reference.length) {
            val current = IntArray(hypothesis.length + 1)
            current[0] = i
            for (j in 1..hypothesis.length) {
                val substitution = previous[j - 1] + if (reference[i - 1] == hypothesis[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, substitution)
            }
            previous = current
        }
        return previous[hypothesis.length].toDouble() / reference.length
    }

    private fun assetText(path: String): String =
        testContext.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }

    private fun readWav(path: String): FloatArray {
        val bytes = testContext.assets.open(path).use { it.readBytes() }
        require(String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF")
        require(String(bytes, 8, 4, Charsets.US_ASCII) == "WAVE")
        var offset = 12
        var pcmOffset = -1
        var pcmLength = 0
        var sampleRate = 0
        var channels = 0
        var bitsPerSample = 0
        var audioFormat = 0
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = buffer.getInt(offset + 4)
            val chunkData = offset + 8
            when (chunkId) {
                "fmt " -> {
                    audioFormat = buffer.getShort(chunkData).toInt() and 0xffff
                    channels = buffer.getShort(chunkData + 2).toInt() and 0xffff
                    sampleRate = buffer.getInt(chunkData + 4)
                    bitsPerSample = buffer.getShort(chunkData + 14).toInt() and 0xffff
                }
                "data" -> {
                    pcmOffset = chunkData
                    pcmLength = chunkSize
                    break
                }
            }
            offset = chunkData + chunkSize + (chunkSize and 1)
        }
        require(audioFormat == 1 && channels == 1 && sampleRate == 16_000 && bitsPerSample == 16) {
            "unexpected WAV format: fmt=$audioFormat ch=$channels sr=$sampleRate bits=$bitsPerSample"
        }
        require(pcmOffset >= 0)
        return FloatArray(pcmLength / 2) { index ->
            buffer.getShort(pcmOffset + index * 2).toFloat() / 32768f
        }
    }

    private companion object {
        const val CHUNK_SAMPLES = 320 // 20 ms, matching AudioRecorder chunks

        // The engine stitches windows at 1 s ticks and commits with a right-context guard; a small
        // CER allowance covers boundary differences from the Phase 1 full-clip reference.
        const val MAX_CER = 0.20
    }
}
