package com.memento.accuracy

import android.os.SystemClock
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
import java.util.Random
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Phase 8 larger real-speech evaluation (Phase 7 follow-up):
 *   - 30 Chinese + 20 English real FLEURS test clips (CC-BY-4.0, 2–11s each), fetched by
 *     benchmarks/fetch_fleurs_corpus.py; test-only assets under assets/phase8.
 *   - 10 speed variants (0.85x/1.15x) and 10 white-noise variants (10dB/5dB) derived from 5
 *     selected real clips.
 *   - 20 constructed sequential mixed pairs (Chinese clip + 0.35s silence + English clip).
 *
 * The 20 mixed items are explicitly sequential concatenations, NOT natural intra-sentence
 * Chinese-English code-switching. Noise is synthetic white Gaussian noise, not recorded ambient
 * noise. Results are logged under the Phase8Corpus tag for docs/TEST_REPORT.md.
 */
@RunWith(AndroidJUnit4::class)
class Phase8CorpusAndroidTest {
    private val tag = "Phase8Corpus"
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext
    private val testContext = instrumentation.context

    private data class Clip(
        val id: String,
        val language: String,
        val reference: String,
        val file: String,
        val duration: Double,
    )

    private data class GroupMetric(
        val count: Int,
        val cer: Double,
        val wer: Double,
        val minFirstOutputMs: Long,
        val maxFirstOutputMs: Long,
        val meanRtf: Double,
        val nonEmptyCount: Int,
    )

    @Test
    fun evaluateLargerFleursSetAndConstructedMixedPairs(): Unit = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        val clips = readManifest()
        val zhBase = clips.filter { it.language == "zh" }
        val enBase = clips.filter { it.language == "en" }
        assertTrue("expected 30 Chinese clips, got ${zhBase.size}", zhBase.size == 30)
        assertTrue("expected 20 English clips, got ${enBase.size}", enBase.size == 20)

        val engine = withTimeout(240_000) {
            SenseVoiceAndroidRuntime.createEngine(targetContext).getOrThrow()
        }
        val initStart = SystemClock.elapsedRealtime()
        val initialized = withTimeout(240_000) { engine.initialize() }
        assertTrue("engine initialization failed: ${initialized.exceptionOrNull()}", initialized.isSuccess)
        Log.i(tag, "initMs=${SystemClock.elapsedRealtime() - initStart} initPssKb=${android.os.Debug.getPss()}")

        try {
            val base = mutableListOf<Sample>()
            for (clip in clips) {
                base += evaluate(engine, clip.id, "base", clip.language, clip.reference, readWav(clip.file))
            }

            // 5 real source clips (3 zh + 2 en), each with both speed factors and both SNRs.
            val sources = zhBase.sortedBy { it.duration }.take(3) + enBase.sortedBy { it.duration }.take(2)
            val derived = mutableListOf<Sample>()
            for (clip in sources) {
                val audio = readWav(clip.file)
                for ((factor, label) in SPEED_FACTORS) {
                    derived += evaluate(
                        engine,
                        "${clip.id}_speed_$label",
                        "speed",
                        clip.language,
                        clip.reference,
                        speedChange(audio, factor),
                    )
                }
                for (snrDb in NOISE_SNR_DB) {
                    derived += evaluate(
                        engine,
                        "${clip.id}_noise_${snrDb}db",
                        "noise",
                        clip.language,
                        clip.reference,
                        addGaussianNoise(audio, snrDb.toDouble(), entrySeed(clip.id, snrDb)),
                    )
                }
            }

            // 20 constructed sequential mixed pairs using the first 20 zh + 20 en clips.
            val mixed = mutableListOf<Sample>()
            for (index in 0 until 20) {
                val zh = zhBase[index]
                val en = enBase[index]
                val zhAudio = readWav(zh.file)
                val enAudio = readWav(en.file)
                val gap = FloatArray((0.35 * SAMPLE_RATE).toInt())
                val audio = zhAudio + gap + enAudio
                mixed += evaluate(
                    engine,
                    "mixed_${zh.id}_${en.id}",
                    "mixed",
                    "mixed",
                    "${zh.reference} ${en.reference}",
                    audio,
                )
            }

            fun group(samples: List<Sample>, filter: (Sample) -> Boolean): GroupMetric {
                val selected = samples.filter(filter)
                fun mean(selector: (Sample) -> Double): Double =
                    if (selected.isEmpty()) 0.0 else selected.sumOf(selector) / selected.size
                return GroupMetric(
                    count = selected.size,
                    cer = mean { it.cer },
                    wer = mean { it.wer },
                    minFirstOutputMs = selected.minOfOrNull { it.firstOutputAudioMs } ?: -1,
                    maxFirstOutputMs = selected.maxOfOrNull { it.firstOutputAudioMs } ?: -1,
                    meanRtf = mean { it.rtf },
                    nonEmptyCount = selected.count { it.text.isNotBlank() },
                )
            }

            val metrics = listOf(
                "zh_base" to group(base) { it.group == "base" && it.language == "zh" },
                "en_base" to group(base) { it.group == "base" && it.language == "en" },
                "zh_speed" to group(derived) { it.group == "speed" && it.language == "zh" },
                "en_speed" to group(derived) { it.group == "speed" && it.language == "en" },
                "zh_noise" to group(derived) { it.group == "noise" && it.language == "zh" },
                "en_noise" to group(derived) { it.group == "noise" && it.language == "en" },
                "mixed20" to group(mixed) { it.group == "mixed" },
            )
            val summary = buildString {
                append("SUMMARY_PHASE8")
                for ((name, m) in metrics) {
                    append(" $name(n=${m.count},cer=${fmt(m.cer)},wer=${fmt(m.wer)},")
                    append("firstMs=${m.minFirstOutputMs}-${m.maxFirstOutputMs},rtf=${fmt(m.meanRtf)},")
                    append("nonEmpty=${m.nonEmptyCount})")
                }
                append(" totalClips=${base.size + derived.size + mixed.size}")
            }
            Log.i(tag, summary)

            val zhBaseMetric = metrics.first { it.first == "zh_base" }.second
            val enBaseMetric = metrics.first { it.first == "en_base" }.second
            val zhSpeed = metrics.first { it.first == "zh_speed" }.second
            val enSpeed = metrics.first { it.first == "en_speed" }.second
            val zhNoise = metrics.first { it.first == "zh_noise" }.second
            val enNoise = metrics.first { it.first == "en_noise" }.second
            val mixedMetric = metrics.first { it.first == "mixed20" }.second

            assertTrue("zh base CER ${zhBaseMetric.cer} too high", zhBaseMetric.cer <= MAX_ZH_BASE_CER)
            assertTrue("en base WER ${enBaseMetric.wer} too high", enBaseMetric.wer <= MAX_EN_BASE_WER)
            assertTrue("zh speed CER ${zhSpeed.cer} too high", zhSpeed.cer <= MAX_DERIVED_CER)
            assertTrue("en speed WER ${enSpeed.wer} too high", enSpeed.wer <= MAX_DERIVED_WER)
            assertTrue("zh noise CER ${zhNoise.cer} too high", zhNoise.cer <= MAX_DERIVED_CER)
            assertTrue("en noise WER ${enNoise.wer} too high", enNoise.wer <= MAX_DERIVED_WER)
            assertTrue("mixed pairs should produce text", mixedMetric.nonEmptyCount == mixedMetric.count)
            assertTrue("engine should return to Ready after all sessions", engine.state.value == AsrEngineState.Ready)
            // The mixed20 numbers are reported, not required to be low: these are sequential
            // concatenations, and natural code-switching is a known unresolved limitation.
            Log.i(tag, "MIXED_NOTE count=${mixedMetric.count} cer=${fmt(mixedMetric.cer)} wer=${fmt(mixedMetric.wer)} (constructed sequential only)")
        } finally {
            engine.close()
        }
    }

    private data class Sample(
        val id: String,
        val group: String,
        val language: String,
        val cer: Double,
        val wer: Double,
        val firstOutputAudioMs: Long,
        val rtf: Double,
        val text: String,
    )

    private suspend fun evaluate(
        engine: AsrEngine,
        id: String,
        group: String,
        language: String,
        reference: String,
        audio: FloatArray,
    ): Sample {
        val started = withTimeout(30_000) { engine.startSession() }
        assertTrue("$id startSession failed: ${started.exceptionOrNull()}", started.isSuccess)
        var firstOutputAudioMs = -1L
        var offset = 0
        var fedSamples = 0
        val result = withTimeout(240_000) {
            while (offset < audio.size) {
                val end = minOf(offset + CHUNK_SAMPLES, audio.size)
                val update = engine.acceptAudio(audio.copyOfRange(offset, end))
                fedSamples += end - offset
                if (firstOutputAudioMs < 0 && update.text.isNotBlank()) {
                    firstOutputAudioMs = fedSamples * 1_000L / SAMPLE_RATE
                }
                offset = end
            }
            engine.finishSession()
        }
        val stats = engine.performance.value
        val cer = characterErrorRate(normalizeChars(reference), normalizeChars(result.text))
        val wer = wordErrorRate(words(reference), words(result.text))
        Log.i(
            tag,
            "clip=$id group=$group lang=$language cer=${fmt(cer)} wer=${fmt(wer)} " +
                "firstMs=$firstOutputAudioMs rtf=${fmt(stats.realTimeFactor)} text=${result.text}",
        )
        return Sample(id, group, language, cer, wer, firstOutputAudioMs, stats.realTimeFactor, result.text)
    }

    private fun readManifest(): List<Clip> {
        val array = JSONArray(testContext.assets.open("phase8/manifest.json").bufferedReader().use { it.readText() })
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            Clip(
                id = item.getString("id"),
                language = item.getString("language"),
                reference = item.getString("reference"),
                file = "phase8/${item.getString("file")}",
                duration = item.optDouble("duration_s", 0.0),
            )
        }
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

    private fun speedChange(audio: FloatArray, factor: Double): FloatArray {
        val outSize = maxOf(1, ceil(audio.size / factor).toInt())
        return FloatArray(outSize) { i ->
            val position = i * factor
            val base = floor(position).toInt().coerceAtMost(audio.lastIndex)
            val next = (base + 1).coerceAtMost(audio.lastIndex)
            val fraction = (position - base).toFloat()
            audio[base] * (1f - fraction) + audio[next] * fraction
        }
    }

    private fun addGaussianNoise(audio: FloatArray, snrDb: Double, seed: Long): FloatArray {
        var signalPower = 0.0
        for (sample in audio) signalPower += sample.toDouble() * sample
        signalPower /= maxOf(1, audio.size)
        val noisePower = if (signalPower > 0.0) signalPower / 10.0.pow(snrDb / 10.0) else 0.0
        val sigma = sqrt(noisePower)
        val random = Random(seed)
        return FloatArray(audio.size) { index ->
            val u1 = random.nextDouble().coerceAtLeast(1e-12)
            val u2 = random.nextDouble()
            val gaussian = sqrt(-2.0 * ln(u1)) * cos(2.0 * Math.PI * u2)
            (audio[index] + gaussian * sigma).toFloat().coerceIn(-1f, 1f)
        }
    }

    private fun entrySeed(id: String, snrDb: Int): Long = id.hashCode().toLong() * 31 + snrDb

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
        val SPEED_FACTORS = listOf(0.85 to "slow", 1.15 to "fast")
        val NOISE_SNR_DB = listOf(10, 5)
        const val MAX_ZH_BASE_CER = 0.20
        const val MAX_EN_BASE_WER = 0.30
        const val MAX_DERIVED_CER = 0.50
        const val MAX_DERIVED_WER = 0.50
    }
}
