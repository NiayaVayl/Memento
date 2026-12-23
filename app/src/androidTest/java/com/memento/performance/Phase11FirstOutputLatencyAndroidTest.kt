package com.memento.performance

import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.memento.speech.engine.AsrEngineConfig
import com.memento.speech.engine.AsrEngineState
import com.memento.speech.engine.RecognitionResult
import com.memento.speech.model.SenseVoiceAndroidRuntime
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

/**
 * Phase 11 diagnostic: can an optional short provisional first window reduce the time until the
 * first visible text without changing the steady-state/final transcript?
 *
 * For each candidate `earlyFirstWindowMs` (0 = current default, 500, 800, 900) and each of six real
 * FLEURS clips (3 zh + 3 en from phase8 assets), feeds 20 ms chunks as fast as the engine can
 * consume them and records:
 *   - firstOutputAudioMs: audio position when the first non-blank text appears,
 *   - firstOutputWallMs: wall time from session start until that result is returned,
 *   - firstInferenceMs: wall time of the first decode tick (from first chunk of that tick),
 *   - final text CER/WER and RTF.
 *
 * The early window is provisional: it must not change the final transcript relative to the
 * default config. Logs are under the Phase11Latency tag.
 */
@RunWith(AndroidJUnit4::class)
class Phase11FirstOutputLatencyAndroidTest {
    private val tag = "Phase11Latency"
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext
    private val testContext = instrumentation.context

    private data class Clip(val id: String, val language: String, val reference: String)

    private data class Result(
        val id: String,
        val earlyMs: Int,
        val firstOutputAudioMs: Long,
        val firstOutputWallMs: Long,
        val firstInferenceMs: Long,
        val cer: Double,
        val wer: Double,
        val rtf: Double,
        val windows: Int,
        val text: String,
        val firstPartial: String,
    )

    @Test
    fun measureEarlyFirstWindowLatencyAndTranscriptStability(): Unit = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        val clips = selectClips()
        val earlyCandidates = listOf(0, 500, 800, 900)
        val results = mutableListOf<Result>()
        for (earlyMs in earlyCandidates) {
            val config = AsrEngineConfig(earlyFirstWindowMs = earlyMs)
            val engine = withTimeout(240_000) {
                SenseVoiceAndroidRuntime.createEngine(targetContext, config = config).getOrThrow()
            }
            val initialized = withTimeout(240_000) { engine.initialize() }
            assertTrue("init failed: ${initialized.exceptionOrNull()}", initialized.isSuccess)
            try {
                for (clip in clips) {
                    val audio = readWav("phase8/${clip.id}.wav")
                    results += evaluate(engine, clip, audio, earlyMs)
                }
                assertTrue("engine should return to Ready", engine.state.value == AsrEngineState.Ready)
            } finally {
                engine.close()
            }
        }

        for (earlyMs in earlyCandidates) {
            val group = results.filter { it.earlyMs == earlyMs }
            val zh = group.filter { it.id.startsWith("zh_") }
            val en = group.filter { it.id.startsWith("en_") }
            val summary = buildString {
                append("SUMMARY_PHASE11 earlyMs=$earlyMs")
                append(" firstAudioMs=${group.map { it.firstOutputAudioMs }.sorted()}")
                append(" firstWallMs=${group.map { it.firstOutputWallMs }.sorted()}")
                append(" firstInferMs=${group.map { it.firstInferenceMs }.sorted()}")
                append(" zhCer=${fmt(zh.map { it.cer }.average())}")
                append(" enWer=${fmt(en.map { it.wer }.average())}")
                append(" rtf=${fmt(group.map { it.rtf }.average())}")
                append(" windows=${group.map { it.windows }}")
            }
            Log.i(tag, summary)
        }
        // Transcript stability: the early provisional window must not alter the final text of the
        // same clip across configurations.
        val baseline = results.filter { it.earlyMs == 0 }.associateBy { it.id }
        for (earlyMs in earlyCandidates.drop(1)) {
            for (result in results.filter { it.earlyMs == earlyMs }) {
                val base = baseline.getValue(result.id)
                Log.i(
                    tag,
                    "STABILITY id=${result.id} earlyMs=$earlyMs baselineWindows=${base.windows} " +
                        "earlyWindows=${result.windows} sameText=${base.text == result.text} " +
                        "base=${base.text} early=${result.text}",
                )
            }
        }
    }

    /**
     * Real-time paced measurement: 20 ms of audio is delivered every 20 ms of wall time, matching
     * AudioRecord. This measures perceived first-output latency (audio position + inference time)
     * rather than the accelerated-feed floor.
     */
    @Test
    fun measureRealTimePacedFirstOutputLatency(): Unit = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        val clips = selectClips()
        val earlyCandidates = listOf(0, AsrEngineConfig.SPEECH_PREVIEW_MS)
        val baseline = mutableMapOf<String, String>()
        for (earlyMs in earlyCandidates) {
            val config = AsrEngineConfig(earlyFirstWindowMs = earlyMs)
            val engine = withTimeout(240_000) {
                SenseVoiceAndroidRuntime.createEngine(targetContext, config = config).getOrThrow()
            }
            val initialized = withTimeout(240_000) { engine.initialize() }
            assertTrue("init failed: ${initialized.exceptionOrNull()}", initialized.isSuccess)
            try {
                val wallLatencies = mutableListOf<Long>()
                val audioLatencies = mutableListOf<Long>()
                val firstTexts = mutableListOf<String>()
                for (clip in clips) {
                    val audio = readWav("phase8/${clip.id}.wav")
                    assertTrue(engine.startSession().isSuccess)
                    val sessionStart = SystemClock.elapsedRealtime()
                    var offset = 0
                    var fedSamples = 0
                    var firstWallMs = -1L
                    var firstAudioMs = -1L
                    var firstText = ""
                    var lastWindowCount = 0
                    var firstInferenceMs = -1L
                    val final = withTimeout(180_000) {
                        while (offset < audio.size) {
                            val end = minOf(offset + CHUNK_SAMPLES, audio.size)
                            // Deliver each chunk only after its last sample has been captured.
                            val due = sessionStart + end * 1_000L / SAMPLE_RATE
                            val waitMs = due - SystemClock.elapsedRealtime()
                            if (waitMs > 0) SystemClock.sleep(waitMs)
                            val result = engine.acceptAudio(audio.copyOfRange(offset, end))
                            fedSamples += end - offset
                            val windowCount = engine.performance.value.windowCount
                            if (windowCount > lastWindowCount) {
                                if (firstInferenceMs < 0) firstInferenceMs = SystemClock.elapsedRealtime() - sessionStart
                                lastWindowCount = windowCount
                            }
                            if (firstAudioMs < 0 && result.text.isNotBlank()) {
                                firstAudioMs = fedSamples * 1_000L / SAMPLE_RATE
                                firstWallMs = SystemClock.elapsedRealtime() - sessionStart
                                firstText = result.text
                            }
                            offset = end
                        }
                        engine.finishSession()
                    }
                    assertTrue("Missing output for ${clip.id}", firstWallMs >= 0 && final.text.isNotBlank())
                    if (earlyMs == 0) baseline[clip.id] = final.text
                    else org.junit.Assert.assertEquals(clip.id, baseline.getValue(clip.id), final.text)
                    wallLatencies += firstWallMs
                    audioLatencies += firstAudioMs
                    firstTexts += firstText
                    Log.i(
                        tag,
                        "REALTIME clip=${clip.id} earlyMs=$earlyMs firstAudioMs=$firstAudioMs " +
                            "firstWallMs=$firstWallMs firstInferMs=$firstInferenceMs firstText=$firstText",
                    )
                }
                Log.i(
                    tag,
                    "REALTIME_SUMMARY earlyMs=$earlyMs firstWallMs=${wallLatencies.sorted()} " +
                        "firstAudioMs=${audioLatencies.sorted()} texts=$firstTexts",
                )
                assertTrue(engine.state.value == AsrEngineState.Ready)
            } finally {
                engine.close()
            }
        }
    }

    private suspend fun evaluate(
        engine: com.memento.speech.engine.SenseVoiceStreamingEngine,
        clip: Clip,
        audio: FloatArray,
        earlyMs: Int,
    ): Result {
        assertTrue(engine.startSession().isSuccess)
        val sessionStart = SystemClock.elapsedRealtime()
        var offset = 0
        var fedSamples = 0
        var firstAudioMs = -1L
        var firstWallMs = -1L
        var firstInferenceMs = -1L
        var firstPartial = ""
        var lastWindowCount = 0
        var lastResult = RecognitionResult()
        withTimeout(180_000) {
            while (offset < audio.size) {
                val end = minOf(offset + CHUNK_SAMPLES, audio.size)
                val result = engine.acceptAudio(audio.copyOfRange(offset, end))
                fedSamples += end - offset
                lastResult = result
                val windowCount = engine.performance.value.windowCount
                if (windowCount > lastWindowCount) {
                    // The inference for the newly completed window finished inside this acceptAudio.
                    if (firstInferenceMs < 0) firstInferenceMs = SystemClock.elapsedRealtime() - sessionStart
                    lastWindowCount = windowCount
                }
                if (firstAudioMs < 0 && result.text.isNotBlank()) {
                    firstAudioMs = fedSamples * 1_000L / SAMPLE_RATE
                    firstWallMs = SystemClock.elapsedRealtime() - sessionStart
                    firstPartial = result.text
                }
                offset = end
            }
            engine.finishSession()
        }
        val finalResult = engine.results.value
        val stats = engine.performance.value
        val cer = characterErrorRate(normalizeChars(clip.reference), normalizeChars(finalResult.text))
        val wer = wordErrorRate(words(clip.reference), words(finalResult.text))
        Log.i(
            tag,
            "clip=${clip.id} lang=${clip.language} earlyMs=$earlyMs firstAudioMs=$firstAudioMs " +
                "firstWallMs=$firstWallMs firstInferMs=$firstInferenceMs cer=${fmt(cer)} wer=${fmt(wer)} " +
                "rtf=${fmt(stats.realTimeFactor)} windows=${stats.windowCount} " +
                "firstPartial=$firstPartial final=${finalResult.text}",
        )
        return Result(
            id = clip.id,
            earlyMs = earlyMs,
            firstOutputAudioMs = firstAudioMs,
            firstOutputWallMs = firstWallMs,
            firstInferenceMs = firstInferenceMs,
            cer = cer,
            wer = wer,
            rtf = stats.realTimeFactor,
            windows = stats.windowCount,
            text = finalResult.text,
            firstPartial = firstPartial,
        )
    }

    private fun selectClips(): List<Clip> {
        val array = JSONArray(testContext.assets.open("phase8/manifest.json").bufferedReader().use { it.readText() })
        val all = (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            Clip(item.getString("id"), item.getString("language"), item.getString("reference"))
        }
        val zh = all.filter { it.language == "zh" }.take(3)
        val en = all.filter { it.language == "en" }.take(3)
        return zh + en
    }

    private fun readWav(assetPath: String): FloatArray {
        val bytes = testContext.assets.open(assetPath).use { it.readBytes() }
        require(String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF") { "$assetPath is not RIFF" }
        require(String(bytes, 8, 4, Charsets.US_ASCII) == "WAVE") { "$assetPath is not WAVE" }
        var offset = 12
        var pcmOffset = -1
        var pcmLength = 0
        var audioFormat = 0
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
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
        require(audioFormat == 1 && channels == 1 && sampleRate == SAMPLE_RATE && bitsPerSample == 16) {
            "$assetPath: unexpected WAV format fmt=$audioFormat ch=$channels rate=$sampleRate bits=$bitsPerSample"
        }
        require(pcmOffset >= 0 && pcmLength > 0)
        return FloatArray(pcmLength / 2) { index ->
            buffer.getShort(pcmOffset + index * 2).toFloat() / 32768f
        }
    }

    private fun normalizeChars(text: String): String = text.filter { it.isLetterOrDigit() }.lowercase()

    private fun words(text: String): List<String> =
        text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }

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

    private fun wordErrorRate(reference: List<String>, hypothesis: List<String>): Double {
        if (reference.isEmpty()) return if (hypothesis.isEmpty()) 0.0 else 1.0
        var previous = IntArray(hypothesis.size + 1) { it }
        for (i in 1..reference.size) {
            val current = IntArray(hypothesis.size + 1)
            current[0] = i
            for (j in 1..hypothesis.size) {
                val substitution = previous[j - 1] + if (reference[i - 1] == hypothesis[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, substitution)
            }
            previous = current
        }
        return previous[hypothesis.size].toDouble() / reference.size
    }

    private fun fmt(value: Double): String = String.format(Locale.US, "%.4f", value)

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val CHUNK_SAMPLES = 320
    }
}
