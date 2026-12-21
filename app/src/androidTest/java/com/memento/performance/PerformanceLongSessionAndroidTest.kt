package com.memento.performance

import android.os.Debug
import android.os.Process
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
 * Phase 7 long-session performance check on the real local model:
 * 5 minutes of real PCM audio (repeated Chinese recording) through the production streaming engine.
 *
 * Measures model load/init, wall time, engine RTF, process CPU time, PSS memory, and verifies that
 * the engine's retained audio buffer stays bounded by the sliding window after compaction.
 * Results are emulator/x86_64 numbers and are recorded as such in docs/TEST_REPORT.md.
 */
@RunWith(AndroidJUnit4::class)
class PerformanceLongSessionAndroidTest {
    private val tag = "Phase7Perf"
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext
    private val testContext = instrumentation.context

    @Test
    fun fiveMinuteAudioSession_staysBoundedAndRealTime(): Unit = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        val clip = readWav("phase3/cosyvoice_zh.wav")
        val targetSamples = TARGET_SECONDS * SAMPLE_RATE
        val pssBeforeCreateKb = Debug.getPss()
        val createStartMs = SystemClock.elapsedRealtime()
        val engine = withTimeout(240_000) {
            SenseVoiceAndroidRuntime.createEngine(targetContext).getOrThrow()
        }
        val createMs = SystemClock.elapsedRealtime() - createStartMs
        val initStartMs = SystemClock.elapsedRealtime()
        val initialized = withTimeout(240_000) { engine.initialize() }
        val initMs = SystemClock.elapsedRealtime() - initStartMs
        assertTrue("engine initialization failed: ${initialized.exceptionOrNull()}", initialized.isSuccess)
        val pssAfterInitKb = Debug.getPss()
        val nativeAfterInit = Debug.getNativeHeapAllocatedSize()

        val sessionCpuStartMs = Process.getElapsedCpuTime()
        val sessionStartMs = SystemClock.elapsedRealtime()
        val started = withTimeout(30_000) { engine.startSession() }
        assertTrue("startSession failed: ${started.exceptionOrNull()}", started.isSuccess)

        var fedSamples = 0
        var maxRetainedSamples = 0
        var clipOffset = 0
        withTimeout(600_000) {
            while (fedSamples < targetSamples) {
                val count = minOf(CHUNK_SAMPLES, targetSamples - fedSamples)
                val chunk = FloatArray(count)
                var filled = 0
                while (filled < count) {
                    val available = clip.size - clipOffset
                    val take = minOf(count - filled, available)
                    clip.copyInto(chunk, filled, clipOffset, clipOffset + take)
                    filled += take
                    clipOffset += take
                    if (clipOffset >= clip.size) clipOffset = 0
                }
                engine.acceptAudio(chunk)
                fedSamples += count
                if (engine.retainedAudioSamples > maxRetainedSamples) {
                    maxRetainedSamples = engine.retainedAudioSamples
                }
            }
        }
        val finalResult = withTimeout(120_000) { engine.finishSession() }
        val sessionWallMs = SystemClock.elapsedRealtime() - sessionStartMs
        val sessionCpuMs = Process.getElapsedCpuTime() - sessionCpuStartMs
        val pssAfterSessionKb = Debug.getPss()
        val nativeAfterSession = Debug.getNativeHeapAllocatedSize()
        val stats = engine.performance.value
        val normalizedLength = finalResult.text.count { it.isLetterOrDigit() }

        Log.i(
            tag,
            "LongSession: audioSeconds=${fedSamples / SAMPLE_RATE} createMs=$createMs initMs=$initMs " +
                "sessionWallMs=$sessionWallMs sessionCpuMs=$sessionCpuMs " +
                "pssBeforeCreateKb=$pssBeforeCreateKb pssAfterInitKb=$pssAfterInitKb " +
                "pssAfterSessionKb=$pssAfterSessionKb nativeAfterInit=$nativeAfterInit " +
                "nativeAfterSession=$nativeAfterSession finalTextChars=$normalizedLength " +
                "windowCount=${stats.windowCount} audioProcessedMs=${stats.audioProcessedMs} " +
                "featureMs=${stats.featureMs} inferenceMs=${stats.inferenceMs} " +
                "rtf=${"%.4f".format(stats.realTimeFactor)} " +
                "maxRetainedSamples=$maxRetainedSamples state=${engine.state.value}",
        )

        assertTrue("final result must be final", finalResult.isFinal)
        assertTrue("long session should produce text", finalResult.text.isNotBlank())
        assertTrue("engine should process ~5 minutes of audio", stats.audioProcessedMs >= (TARGET_SECONDS * 1_000L - 1_000L))
        assertTrue("engine should run faster than real time on this emulator, RTF=${stats.realTimeFactor}", stats.realTimeFactor < 1.0)
        assertTrue("expected at least 250 windows, got ${stats.windowCount}", stats.windowCount >= 250)
        assertTrue(
            "retained audio must stay bounded by window+stride; got $maxRetainedSamples samples",
            maxRetainedSamples <= BOUNDED_RETAINED_SAMPLES,
        )

        val closeStartMs = SystemClock.elapsedRealtime()
        engine.close()
        val closeMs = SystemClock.elapsedRealtime() - closeStartMs
        Log.i(
            tag,
            "LongSessionClose: closeMs=$closeMs pssAfterCloseKb=${Debug.getPss()} " +
                "nativeAfterClose=${Debug.getNativeHeapAllocatedSize()} state=${engine.state.value}",
        )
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
            "unexpected WAV format: fmt=$audioFormat ch=$channels rate=$sampleRate bits=$bitsPerSample"
        }
        require(pcmOffset >= 0 && pcmLength > 0)
        return FloatArray(pcmLength / 2) { index ->
            buffer.getShort(pcmOffset + index * 2).toFloat() / 32768f
        }
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val CHUNK_SAMPLES = 320
        const val TARGET_SECONDS = 300

        // window 3.7s + stride 1s + one 20ms chunk of overshoot; generous ceiling to allow scheduler
        // jitter while still proving the buffer is bounded (a non-compacting engine would retain
        // 4,800,000 samples by the end of this test).
        const val BOUNDED_RETAINED_SAMPLES = 59_200 + 16_000 + 320
    }
}
