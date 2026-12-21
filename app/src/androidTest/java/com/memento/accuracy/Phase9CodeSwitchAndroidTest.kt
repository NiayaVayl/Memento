package com.memento.accuracy

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.memento.speech.engine.AsrEngine
import com.memento.speech.engine.AsrEngineState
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
 * Phase 9: natural Mandarin-English code-switching evaluation on the real Android engine.
 *
 * Uses 20 dev clips from SEAME (AudioLLMs/seame_dev_man, extracted by benchmarks/fetch_seame.py) whose
 * reference transcripts contain both Chinese and English in the same utterance. These are real
 * intra-sentence code-switching recordings, not concatenations.
 *
 * SenseVoice-Small is a single-language-per-window CTC model; Phase 1 predicted that mixed-language
 * windows would only be partially transcribed. This test measures that gap honestly (it asserts
 * coverage/sanity thresholds only, and logs the actual numbers for docs/MODEL_REPORT.md).
 */
@RunWith(AndroidJUnit4::class)
class Phase9CodeSwitchAndroidTest {
    private val tag = "Phase9CodeSwitch"
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext
    private val testContext = instrumentation.context

    private data class Clip(val id: String, val reference: String, val duration: Double)

    private data class Result(
        val clip: Clip,
        val text: String,
        val cjkCer: Double,
        val latinWer: Double,
        val overallCer: Double,
        val detectedLanguage: String?,
        val rtf: Double,
    )

    @Test
    fun evaluateNaturalCodeSwitchingClips(): Unit = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        val clips = readManifest()
        assertTrue("expected 20 SEAME clips, got ${clips.size}", clips.size == 20)

        val engine = withTimeout(240_000) {
            SenseVoiceAndroidRuntime.createEngine(targetContext).getOrThrow()
        }
        val initialized = withTimeout(240_000) { engine.initialize() }
        assertTrue("engine initialization failed: ${initialized.exceptionOrNull()}", initialized.isSuccess)

        try {
            val results = mutableListOf<Result>()
            for (clip in clips) {
                val audio = readWav("phase9/${clip.id}.wav")
                results += evaluate(engine, clip, audio)
            }
            val evaluating = results
            val cjkCer = evaluating.map { it.cjkCer }.average()
            val latinWer = evaluating.map { it.latinWer }.average()
            val overallCer = evaluating.map { it.overallCer }.average()
            val bothRecognized = evaluating.count { result ->
                cjkChars(result.text).isNotEmpty() && latinWords(result.text).isNotEmpty()
            }
            val detectedZh = evaluating.count { it.detectedLanguage == "zh" }
            val detectedEn = evaluating.count { it.detectedLanguage == "en" }
            Log.i(
                tag,
                "SUMMARY_PHASE9 clips=${clips.size} cjkCer=${fmt(cjkCer)} latinWer=${fmt(latinWer)} " +
                    "overallCer=${fmt(overallCer)} bothScriptsRecognized=$bothRecognized/${clips.size} " +
                    "detectedZh=$detectedZh detectedEn=$detectedEn " +
                    "meanRtf=${fmt(evaluating.map { it.rtf }.average())}",
            )
            val nonEmpty = evaluating.count { it.text.isNotBlank() }
            Log.i(tag, "MIXED_NOTE clipsWithText=$nonEmpty/${clips.size} (natural intra-sentence code-switching)")
            assertTrue("engine should return to Ready", engine.state.value == AsrEngineState.Ready)
            assertTrue("at least some clips must produce output text", nonEmpty >= clips.size / 2)
        } finally {
            engine.close()
        }
    }

    private suspend fun evaluate(engine: AsrEngine, clip: Clip, audio: FloatArray): Result {
        val started = withTimeout(30_000) { engine.startSession() }
        assertTrue("${clip.id} startSession failed: ${started.exceptionOrNull()}", started.isSuccess)
        var offset = 0
        val result = withTimeout(180_000) {
            while (offset < audio.size) {
                val end = minOf(offset + CHUNK_SAMPLES, audio.size)
                engine.acceptAudio(audio.copyOfRange(offset, end))
                offset = end
            }
            engine.finishSession()
        }
        val stats = engine.performance.value
        val cjkCer = characterErrorRate(cjkChars(clip.reference), cjkChars(result.text))
        val latinWer = wordErrorRate(latinWords(clip.reference), latinWords(result.text))
        // Overall CER over concatenated alphanumerics (both scripts) for a single comparable number.
        val overallCer = characterErrorRate(overallChars(clip.reference), overallChars(result.text))
        Log.i(
            tag,
            "clip=${clip.id} cjkCer=${fmt(cjkCer)} latinWer=${fmt(latinWer)} overallCer=${fmt(overallCer)} " +
                "lang=${result.detectedLanguage} rtf=${fmt(stats.realTimeFactor)} text=${result.text}",
        )
        return Result(clip, result.text, cjkCer, latinWer, overallCer, result.detectedLanguage, stats.realTimeFactor)
    }

    private fun readManifest(): List<Clip> {
        val array = JSONArray(testContext.assets.open("phase9/manifest.json").bufferedReader().use { it.readText() })
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            Clip(
                id = item.getString("id"),
                reference = cleanReference(item.getString("reference")),
                duration = item.optDouble("duration_s", 0.0),
            )
        }
    }

    /**
     * SEAME annotation cleanup: drop filler parentheticals like (em), (ppb), drop annotation tags
     * in square brackets ([lah], [hum], [啊]), and remove ornamental #...# markers.
     */
    private fun cleanReference(raw: String): String {
        var text = raw
        text = Regex("\\([^)]*\\)").replace(text, " ")
        text = Regex("\\[[^]]*]").replace(text, " ")
        text = Regex("[#*~]").replace(text, " ")
        return text.replace(Regex("\\s+"), " ").trim()
    }

    private fun cjkChars(text: String): String =
        text.filter { it.code in 0x4e00..0x9fff || it.code in 0x3400..0x4dbf }.lowercase()

    private fun latinWords(text: String): List<String> =
        text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }

    private fun overallChars(text: String): String =
        text.filter { it.isLetterOrDigit() }.lowercase()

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

    private fun fmt(value: Double): String = String.format(Locale.US, "%.4f", value)

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val CHUNK_SAMPLES = 320
    }
}
