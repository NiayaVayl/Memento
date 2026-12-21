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
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Phase 7 accuracy evaluation on the real Android SenseVoice engine.
 *
 * Available real recordings from Phase 1: 6 Chinese, 4 English and 1 constructed Chinese+English
 * sequential mix. Because this workspace has no 30/20/20/10/10 natural-speech corpus, the speed
 * and noise groups are derived deterministically from five of those real clips:
 *   - speed: 0.85x and 1.15x resampled playback (10 clips)
 *   - noise: deterministic white Gaussian noise at 10 dB and 5 dB SNR (10 clips)
 * These are labelled synthetic derived variants in the results, not independent natural speech.
 * The constructed mixed clip is reported as a limitation; it is not natural code-switching.
 */
@RunWith(AndroidJUnit4::class)
class Phase7AccuracyAndroidTest {
    private val tag = "Phase7Accuracy"
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext
    private val testContext = instrumentation.context

    private data class ManifestEntry(val id: String, val file: String, val language: String, val reference: String)
    private data class EvalCase(val id: String, val group: String, val language: String, val reference: String, val audio: FloatArray)
    private data class EvalResult(
        val id: String,
        val group: String,
        val language: String,
        val cer: Double,
        val wer: Double,
        val firstOutputAudioMs: Long,
        val wallMs: Long,
        val rtf: Double,
        val text: String,
    )

    @Test
    fun evaluateAvailableSpeechSetsAndDerivedVariants(): Unit = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        val manifest = readManifest()
        val engine = withTimeout(240_000) {
            SenseVoiceAndroidRuntime.createEngine(targetContext).getOrThrow()
        }
        val initStart = SystemClock.elapsedRealtime()
        val initialized = withTimeout(240_000) { engine.initialize() }
        assertTrue("engine initialization failed: ${initialized.exceptionOrNull()}", initialized.isSuccess)
        Log.i(tag, "initializedMs=${SystemClock.elapsedRealtime() - initStart}")

        try {
            val results = mutableListOf<EvalResult>()
            val baseEntries = manifest.filter { it.language != "mixed" }
            for (entry in baseEntries) {
                val audio = readWav("phase7/${entry.file}")
                results += evaluate(engine, EvalCase(entry.id, "base", entry.language, entry.reference, audio))
            }

            val variantSources = manifest.filter { it.id in VARIANT_SOURCE_IDS }
            for (entry in variantSources) {
                val audio = readWav("phase7/${entry.file}")
                for ((factor, label) in SPEED_FACTORS) {
                    results += evaluate(
                        engine,
                        EvalCase(
                            id = "${entry.id}_speed_$label",
                            group = "speed",
                            language = entry.language,
                            reference = entry.reference,
                            audio = speedChange(audio, factor),
                        ),
                    )
                }
                for (snrDb in NOISE_SNR_DB) {
                    results += evaluate(
                        engine,
                        EvalCase(
                            id = "${entry.id}_noise_${snrDb}db",
                            group = "noise",
                            language = entry.language,
                            reference = entry.reference,
                            audio = addGaussianNoise(audio, snrDb.toDouble(), seed = entry.id.hashCode().toLong() * 31 + snrDb),
                        ),
                    )
                }
            }

            manifest.firstOrNull { it.language == "mixed" }?.let { mixed ->
                val audio = readWav("phase7/${mixed.file}")
                results += evaluate(engine, EvalCase(mixed.id, "mixed", "mixed", mixed.reference, audio))
            }

            val zhBase = results.filter { it.group == "base" && it.language == "zh" }
            val enBase = results.filter { it.group == "base" && it.language == "en" }
            val zhSpeed = results.filter { it.group == "speed" && it.language == "zh" }
            val enSpeed = results.filter { it.group == "speed" && it.language == "en" }
            val zhNoise = results.filter { it.group == "noise" && it.language == "zh" }
            val enNoise = results.filter { it.group == "noise" && it.language == "en" }
            val mixed = results.firstOrNull { it.group == "mixed" }

            val zhBaseCer = mean(zhBase) { it.cer }
            val enBaseWer = mean(enBase) { it.wer }
            val zhSpeedCer = mean(zhSpeed) { it.cer }
            val enSpeedWer = mean(enSpeed) { it.wer }
            val zhNoiseCer = mean(zhNoise) { it.cer }
            val enNoiseWer = mean(enNoise) { it.wer }
            val summary = buildString {
                append("SUMMARY ")
                append("zh_base=${zhBase.size} CER=${fmt(zhBaseCer)} ")
                append("en_base=${enBase.size} WER=${fmt(enBaseWer)} ")
                append("zh_speed=${zhSpeed.size} CER=${fmt(zhSpeedCer)} ")
                append("en_speed=${enSpeed.size} WER=${fmt(enSpeedWer)} ")
                append("zh_noise=${zhNoise.size} CER=${fmt(zhNoiseCer)} ")
                append("en_noise=${enNoise.size} WER=${fmt(enNoiseWer)} ")
                mixed?.let {
                    append("mixed_CER=${fmt(it.cer)} mixed_WER=${fmt(it.wer)} ")
                }
                append("groups(base=${baseEntries.size}, speed=${results.count { it.group == "speed" }}, ")
                append("noise=${results.count { it.group == "noise" }}, mixed=${results.count { it.group == "mixed" }})")
            }
            Log.i(tag, summary)
            assertTrue("Chinese base CER $zhBaseCer too high", zhBaseCer <= MAX_ZH_BASE_CER)
            assertTrue("English base WER $enBaseWer too high", enBaseWer <= MAX_EN_BASE_WER)
            assertTrue("Chinese speed CER $zhSpeedCer too high", zhSpeedCer <= MAX_ZH_DERIVED_CER)
            assertTrue("English speed WER $enSpeedWer too high", enSpeedWer <= MAX_EN_DERIVED_WER)
            assertTrue("Chinese noise CER $zhNoiseCer too high", zhNoiseCer <= MAX_ZH_DERIVED_CER)
            assertTrue("English noise WER $enNoiseWer too high", enNoiseWer <= MAX_EN_DERIVED_WER)
            assertTrue(
                "mixed clip should still produce some text (its known weakness is language switching, see result lines)",
                mixed?.text?.isNotBlank() == true,
            )
            assertTrue("engine should return to Ready after all sessions", engine.state.value == AsrEngineState.Ready)
        } finally {
            engine.close()
        }
    }

    private suspend fun evaluate(engine: AsrEngine, case: EvalCase): EvalResult {
        val start = withTimeout(30_000) { engine.startSession() }
        assertTrue("${case.id} startSession failed: ${start.exceptionOrNull()}", start.isSuccess)
        val wallStart = SystemClock.elapsedRealtime()
        var firstOutputAudioMs = -1L
        var offset = 0
        var fedSamples = 0
        val result = withTimeout(180_000) {
            while (offset < case.audio.size) {
                val end = minOf(offset + CHUNK_SAMPLES, case.audio.size)
                val update = engine.acceptAudio(case.audio.copyOfRange(offset, end))
                fedSamples += end - offset
                if (firstOutputAudioMs < 0 && update.text.isNotBlank()) {
                    firstOutputAudioMs = fedSamples * 1_000L / SAMPLE_RATE
                }
                offset = end
            }
            engine.finishSession()
        }
        val wallMs = SystemClock.elapsedRealtime() - wallStart
        val stats = engine.performance.value
        val cer = characterErrorRate(normalizeChars(case.reference), normalizeChars(result.text))
        val wer = wordErrorRate(words(case.reference), words(result.text))
        Log.i(
            tag,
            "clip=${case.id} group=${case.group} lang=${case.language} " +
                "cer=${fmt(cer)} wer=${fmt(wer)} firstOutputAudioMs=$firstOutputAudioMs " +
                "wallMs=$wallMs rtf=${fmt(stats.realTimeFactor)} windows=${stats.windowCount} " +
                "text=${result.text}",
        )
        return EvalResult(
            id = case.id,
            group = case.group,
            language = case.language,
            cer = cer,
            wer = wer,
            firstOutputAudioMs = firstOutputAudioMs,
            wallMs = wallMs,
            rtf = stats.realTimeFactor,
            text = result.text,
        )
    }

    private fun readManifest(): List<ManifestEntry> {
        val array = JSONArray(testContext.assets.open("phase7/manifest.json").bufferedReader().use { it.readText() })
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            ManifestEntry(
                id = item.getString("id"),
                file = item.getString("file"),
                language = item.getString("language"),
                reference = item.getString("reference"),
            )
        }
    }

    private fun readWav(path: String): FloatArray {
        val bytes = testContext.assets.open(path).use { it.readBytes() }
        require(String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF") { "$path is not RIFF" }
        require(String(bytes, 8, 4, Charsets.US_ASCII) == "WAVE") { "$path is not WAVE" }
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
            "$path: unexpected WAV format fmt=$audioFormat ch=$channels rate=$sampleRate bits=$bitsPerSample"
        }
        require(pcmOffset >= 0 && pcmLength > 0)
        return FloatArray(pcmLength / 2) { index ->
            buffer.getShort(pcmOffset + index * 2).toFloat() / 32768f
        }
    }

    /** Linear-interpolation resampling; factor > 1 is faster/shorter, < 1 slower/longer. */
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
            // Box-Muller for a standard normal value.
            val u1 = random.nextDouble().coerceAtLeast(1e-12)
            val u2 = random.nextDouble()
            val gaussian = sqrt(-2.0 * kotlin.math.ln(u1)) * kotlin.math.cos(2.0 * Math.PI * u2)
            (audio[index] + (gaussian * sigma)).toFloat().coerceIn(-1f, 1f)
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

    private fun mean(results: List<EvalResult>, selector: (EvalResult) -> Double): Double =
        if (results.isEmpty()) 0.0 else results.sumOf { selector(it) } / results.size

    private fun fmt(value: Double): String = String.format(Locale.US, "%.4f", value)

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val CHUNK_SAMPLES = 320
        val VARIANT_SOURCE_IDS = setOf(
            "fleurs_zh_01",
            "fleurs_zh_02",
            "fleurs_en_01",
            "fleurs_en_03",
            "jfk_en",
        )
        val SPEED_FACTORS = listOf(0.85 to "slow", 1.15 to "fast")
        val NOISE_SNR_DB = listOf(10, 5)

        // Thresholds are intentionally lenient gates against regression; detailed numbers are
        // reported in docs/TEST_REPORT.md §17 rather than being hidden behind pass/fail.
        const val MAX_ZH_BASE_CER = 0.20
        const val MAX_EN_BASE_WER = 0.30
        const val MAX_ZH_DERIVED_CER = 0.45
        const val MAX_EN_DERIVED_WER = 0.45
    }
}
