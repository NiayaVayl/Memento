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
 * Phase 9: real ambient noise evaluation.
 *
 * Mixes 10 Chinese + 10 English FLEURS clips (Phase 8, real recordings) with six real ambient
 * crowd-noise recordings (phase9/noise/ambient_*.wav, from the CC-licensed ambient noise
 * collection) at 10 dB and 5 dB SNR, then evaluates the production streaming engine.
 *
 * This complements the Phase 8 synthetic white-noise variants: the noise here is recorded
 * crowd ambience, looped/tiled to cover the speech clip length.
 */
@RunWith(AndroidJUnit4::class)
class Phase9RealNoiseAndroidTest {
    private val tag = "Phase9RealNoise"
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext
    private val testContext = instrumentation.context

    private data class Clip(val id: String, val language: String, val reference: String)

    private data class Sample(
        val id: String,
        val language: String,
        val snrDb: Int,
        val cer: Double,
        val wer: Double,
        val rtf: Double,
    )

    @Test
    fun evaluateWithRecordedCrowdNoise(): Unit = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        val clips = readManifest("phase8/manifest.json")
        val zh = clips.filter { it.language == "zh" }.take(10)
        val en = clips.filter { it.language == "en" }.take(10)
        val noiseFiles = readNoiseFiles()
        assertTrue("expected 10 zh clips", zh.size == 10)
        assertTrue("expected 10 en clips", en.size == 10)
        assertTrue("expected ambient noise clips", noiseFiles.isNotEmpty())

        val engine = withTimeout(240_000) {
            SenseVoiceAndroidRuntime.createEngine(targetContext).getOrThrow()
        }
        val initialized = withTimeout(240_000) { engine.initialize() }
        assertTrue("engine initialization failed: ${initialized.exceptionOrNull()}", initialized.isSuccess)

        try {
            val samples = mutableListOf<Sample>()
            var noiseIndex = 0
            for (snrDb in SNR_DB) {
                for (clip in zh + en) {
                    val speech = readWav("phase8/${clip.id}.wav")
                    val noise = readWav(noiseFiles[noiseIndex++ % noiseFiles.size])
                    val mixed = mixAtSnr(speech, noise, snrDb)
                    val text = transcribe(engine, mixed)
                    val cer = characterErrorRate(normalizeChars(clip.reference), normalizeChars(text))
                    val wer = wordErrorRate(words(clip.reference), words(text))
                    val rtf = engine.performance.value.realTimeFactor
                    Log.i(
                        tag,
                        "clip=${clip.id} snrDb=$snrDb cer=${fmt(cer)} wer=${fmt(wer)} rtf=${fmt(rtf)} text=$text",
                    )
                    samples += Sample(clip.id, clip.language, snrDb, cer, wer, rtf)
                }
            }
            val zh10 = samples.filter { it.language == "zh" && it.snrDb == 10 }
            val en10 = samples.filter { it.language == "en" && it.snrDb == 10 }
            val zh5 = samples.filter { it.language == "zh" && it.snrDb == 5 }
            val en5 = samples.filter { it.language == "en" && it.snrDb == 5 }
            val summary = buildString {
                append("SUMMARY_PHASE9_NOISE")
                append(" zh10dB(n=${zh10.size},cer=${fmt(zh10.map { it.cer }.average())})")
                append(" en10dB(n=${en10.size},wer=${fmt(en10.map { it.wer }.average())})")
                append(" zh5dB(n=${zh5.size},cer=${fmt(zh5.map { it.cer }.average())},cerAll=${fmt(zh5.map { it.cer }.average())})")
                append(" en5dB(n=${en5.size},wer=${fmt(en5.map { it.wer }.average())})")
                append(" meanRtf=${fmt(samples.map { it.rtf }.average())}")
                append(" totalClips=${samples.size}")
            }
            Log.i(tag, summary)
            assertTrue("engine should return to Ready", engine.state.value == AsrEngineState.Ready)
            assertTrue("at least half the clips should produce text", samples.count { it.cer.isFinite() } >= samples.size / 2)
        } finally {
            engine.close()
        }
    }

    private suspend fun transcribe(engine: AsrEngine, audio: FloatArray): String {
        val started = withTimeout(30_000) { engine.startSession() }
        assertTrue("startSession failed: ${started.exceptionOrNull()}", started.isSuccess)
        var offset = 0
        val result = withTimeout(180_000) {
            while (offset < audio.size) {
                val end = minOf(offset + CHUNK_SAMPLES, audio.size)
                engine.acceptAudio(audio.copyOfRange(offset, end))
                offset = end
            }
            engine.finishSession()
        }
        return result.text
    }

    /** Mix speech with noise (tiled) so that the noise RMS is speechRms / 10^(snr/20). */
    private fun mixAtSnr(speech: FloatArray, noise: FloatArray, snrDb: Int): FloatArray {
        var speechPower = 0.0
        for (s in speech) speechPower += s.toDouble() * s
        speechPower /= maxOf(1, speech.size)
        if (speechPower <= 0.0 || noise.isEmpty()) return speech
        var noisePower = 0.0
        for (n in noise) noisePower += n.toDouble() * n
        noisePower /= maxOf(1, noise.size)
        if (noisePower <= 0.0) return speech
        val targetNoisePower = speechPower / Math.pow(10.0, snrDb / 10.0)
        val gain = kotlin.math.sqrt(targetNoisePower / noisePower)
        return FloatArray(speech.size) { i ->
            val n = noise[i % noise.size] * gain.toFloat()
            (speech[i] + n).coerceIn(-1f, 1f)
        }
    }

    private fun readManifest(assetPath: String): List<Clip> {
        val array = JSONArray(testContext.assets.open(assetPath).bufferedReader().use { it.readText() })
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            Clip(item.getString("id"), item.getString("language"), item.getString("reference"))
        }
    }

    private fun readNoiseFiles(): List<String> {
        val files = testContext.assets.list("phase9/noise").orEmpty()
            .filter { it.endsWith(".wav") }
            .sorted()
        return files.map { "phase9/noise/$it" }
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
        val SNR_DB = listOf(10, 5)
    }
}
