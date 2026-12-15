package com.memento.speech.audio

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Phase 2 real-AudioRecord smoke test (not a CI-safe test: it needs a microphone and runtime
 * permission). Before running:
 *
 *   adb shell pm grant com.memento.app android.permission.RECORD_AUDIO
 *   adb shell pm grant com.memento.app.test android.permission.RECORD_AUDIO
 *   adb shell am instrument -w -r \
 *     -e class com.memento.speech.audio.AudioRecorderAndroidTest \
 *     com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
 *
 * On an emulator launched without `-no-audio`, the host microphone is the real input source.
 */
@RunWith(AndroidJUnit4::class)
class AudioRecorderAndroidTest {
    private val tag = "Phase2AudioCapture"

    @Test
    fun realAudioRecord_deliversChunksAndReleasesResources() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val targetContext = instrumentation.targetContext
        assumeTrue(
            "RECORD_AUDIO not granted; grant it to com.memento.app and com.memento.app.test first",
            AudioPermission.hasPermission(targetContext),
        )

        val recorder = AudioRecorder.android(targetContext)
        try {
            val collected = async(start = CoroutineStart.UNDISPATCHED) {
                recorder.chunks.take(5).toList()
            }
            val startResult = recorder.start()
            assertTrue("AudioRecord start failed: ${startResult.exceptionOrNull()}", startResult.isSuccess)
            assertEquals(AudioRecorderState.Recording, recorder.state.value)

            val chunks = withTimeout(12_000) { collected.await() }
            assertTrue("no audio chunks captured", chunks.isNotEmpty())
            assertTrue(chunks.all { it.sampleRateHz == 16_000 })
            assertTrue(chunks.all { it.samples.isNotEmpty() })
            assertTrue(chunks.zipWithNext().all { (a, b) -> b.sequence == a.sequence + 1L })
            Log.i(
                tag,
                "captured ${chunks.sumOf { it.sampleCount }} samples in ${chunks.size} chunks; " +
                    "rmsDb=${chunks.map { it.rmsDb }} maxPeak=${chunks.maxOf { it.peak }}",
            )

            assertTrue(recorder.stop())
            assertEquals(AudioRecorderState.Idle, recorder.state.value)
        } finally {
            recorder.release()
        }
        assertEquals(AudioRecorderState.Released, recorder.state.value)
    }
}
