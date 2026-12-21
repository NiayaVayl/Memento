package com.memento.performance

import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.memento.speech.model.SenseVoiceAndroidRuntime
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Phase 8 tuning probe: measure PSS/native/RTF for different LiteRT thread counts in isolated
 * instrumentation runs. Pass `-e threads 2`; run each value after force-stopping the app so PSS
 * baselines are independent. This is a diagnostic test, not part of the app's behavior.
 */
@RunWith(AndroidJUnit4::class)
class EngineThreadTuningAndroidTest {
    private val tag = "Phase8Tuning"
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext
    private val testContext = instrumentation.context

    @Test
    fun probeThreadCount(): Unit = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        val threads = InstrumentationRegistry.getArguments().getString("threads")?.toIntOrNull() ?: 4
        val clip = readWav("phase3/cosyvoice_zh.wav")
        val pssBefore = Debug.getPss()
        val createStart = SystemClock.elapsedRealtime()
        val engine = withTimeout(240_000) {
            SenseVoiceAndroidRuntime.createEngine(targetContext, numThreads = threads).getOrThrow()
        }
        val createMs = SystemClock.elapsedRealtime() - createStart
        val initStart = SystemClock.elapsedRealtime()
        val initialized = withTimeout(240_000) { engine.initialize() }
        val initMs = SystemClock.elapsedRealtime() - initStart
        assertTrue("init failed: ${initialized.exceptionOrNull()}", initialized.isSuccess)
        val pssAfterInit = Debug.getPss()
        val nativeAfterInit = Debug.getNativeHeapAllocatedSize()

        val targetSamples = 30 * 16_000
        val sessionStart = SystemClock.elapsedRealtime()
        assertTrue(engine.startSession().isSuccess)
        var fed = 0
        var offset = 0
        withTimeout(300_000) {
            while (fed < targetSamples) {
                val count = minOf(320, targetSamples - fed)
                val chunk = FloatArray(count)
                var filled = 0
                while (filled < count) {
                    val take = minOf(count - filled, clip.size - offset)
                    clip.copyInto(chunk, filled, offset, offset + take)
                    filled += take
                    offset += take
                    if (offset >= clip.size) offset = 0
                }
                engine.acceptAudio(chunk)
                fed += count
            }
        }
        engine.finishSession()
        val sessionWallMs = SystemClock.elapsedRealtime() - sessionStart
        val stats = engine.performance.value
        val pssAfterSession = Debug.getPss()
        Log.i(
            tag,
            "threads=$threads createMs=$createMs initMs=$initMs pssBefore=$pssBefore " +
                "pssAfterInit=$pssAfterInit pssAfterSession=$pssAfterSession " +
                "nativeAfterInit=$nativeAfterInit rtf=${"%.4f".format(stats.realTimeFactor)} " +
                "sessionWallMs=$sessionWallMs featureMs=${stats.featureMs} inferenceMs=${stats.inferenceMs}",
        )
        engine.close()
        Log.i(tag, "threads=$threads afterClosePss=${Debug.getPss()}")
    }

    private fun readWav(path: String): FloatArray {
        val bytes = testContext.assets.open(path).use { it.readBytes() }
        require(String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF")
        require(String(bytes, 8, 4, Charsets.US_ASCII) == "WAVE")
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
        require(audioFormat == 1 && channels == 1 && sampleRate == 16_000 && bitsPerSample == 16)
        return FloatArray(pcmLength / 2) { index ->
            buffer.getShort(pcmOffset + index * 2).toFloat() / 32768f
        }
    }
}
