package com.memento.speech.audio

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class AudioRecorderTest {
    private class FakeAudioInput(
        queued: List<ShortArray>,
        private val startFailure: Throwable? = null,
        private val failReadAfterQueueEmpties: Boolean = false,
    ) : AudioInput {
        private val queue = ArrayDeque(queued)
        val started = AtomicBoolean(false)
        val stopped = AtomicBoolean(false)
        val released = AtomicBoolean(false)
        private val readCalls = AtomicInteger(0)

        override fun start() {
            startFailure?.let { throw it }
            started.set(true)
        }

        override fun read(buffer: ShortArray, offset: Int, size: Int): Int {
            val result = synchronized(queue) {
                readCalls.incrementAndGet()
                if (queue.isNotEmpty()) {
                    val next = queue.removeFirst()
                    val count = minOf(size, next.size)
                    next.copyInto(buffer, offset, 0, count)
                    count
                } else if (failReadAfterQueueEmpties) {
                    -1
                } else {
                    null
                }
            }
            if (result != null) return result
            Thread.sleep(5)
            return 0
        }

        override fun stop() {
            stopped.set(true)
        }

        override fun release() {
            released.set(true)
        }
    }

    private fun fakeFactory(input: FakeAudioInput, calls: AtomicInteger = AtomicInteger(0)) =
        AudioInputFactory {
            calls.incrementAndGet()
            input
        }

    @Test
    fun start_deliversChunkWithVolumeAndRingBuffer() = runBlocking {
        val input = FakeAudioInput(listOf(ShortArray(320) { 16_384 }))
        val recorder = AudioRecorder(
            factory = fakeFactory(input),
            dispatcher = Dispatchers.Default,
        )
        try {
            val firstChunk = async(start = CoroutineStart.UNDISPATCHED) { recorder.chunks.first() }
            val result = recorder.start()
            assertTrue(result.isSuccess)
            assertEquals(AudioRecorderState.Recording, recorder.state.value)

            val chunk = withTimeout(2_000) { firstChunk.await() }
            assertEquals(0L, chunk.sequence)
            assertEquals(320, chunk.sampleCount)
            assertEquals(0.5f, chunk.samples[0], 1e-4f)
            assertEquals(0.5f, chunk.peak, 1e-4f)
            assertEquals(0.5f, chunk.rms, 1e-3f)
            assertEquals(-6.02f, chunk.rmsDb, 0.1f)
            assertEquals(16_000, chunk.sampleRateHz)

            val recent = recorder.recentSamples()
            assertEquals(320, recent.size)
            assertEquals(0.5f, recent[0], 1e-4f)

            assertTrue(recorder.stop())
            assertTrue(input.stopped.get())
            assertTrue(input.released.get())
            assertEquals(AudioRecorderState.Idle, recorder.state.value)
        } finally {
            recorder.release()
        }
        assertEquals(AudioRecorderState.Released, recorder.state.value)
    }

    @Test
    fun onChunkCallback_receivesEveryChunkEvenWithoutFlowCollector() = runBlocking {
        val input = FakeAudioInput(
            listOf(
                ShortArray(320) { 1_000 },
                ShortArray(320) { 2_000 },
                ShortArray(320) { 3_000 },
            ),
        )
        val received = CopyOnWriteArrayList<Long>()
        val recorder = AudioRecorder(
            factory = fakeFactory(input),
            dispatcher = Dispatchers.Default,
            onChunk = { chunk -> received.add(chunk.sequence) },
        )
        try {
            assertTrue(recorder.start().isSuccess)
            withTimeout(2_000) {
                while (received.size < 3) delay(10)
            }
            assertEquals(listOf(0L, 1L, 2L), received.toList())
            assertEquals(3, recorder.recentSamples().size / 320)
            assertTrue(recorder.stop())
        } finally {
            recorder.release()
        }
    }

    @Test
    fun chunks_areSequencedAndRingBufferKeepsNewestAudio() = runBlocking {
        val first = ShortArray(320) { 16_384 }
        val second = ShortArray(320) { -16_384 }
        val input = FakeAudioInput(listOf(first, second))
        val recorder = AudioRecorder(
            factory = fakeFactory(input),
            config = AudioConfig(chunkDurationMs = 20, bufferDurationMs = 20),
            dispatcher = Dispatchers.Default,
        )
        try {
            val emitted = async(start = CoroutineStart.UNDISPATCHED) { recorder.chunks.take(2).toList() }
            assertTrue(recorder.start().isSuccess)
            val chunks = withTimeout(2_000) { emitted.await() }

            assertEquals(listOf(0L, 1L), chunks.map { it.sequence })
            assertEquals(0.5f, chunks[0].samples[0], 1e-4f)
            assertEquals(-0.5f, chunks[1].samples[0], 1e-4f)

            // The 20 ms ring buffer only retains the newest chunk once both were written.
            val recent = recorder.recentSamples()
            assertEquals(320, recent.size)
            assertEquals(-0.5f, recent[0], 1e-4f)

            assertTrue(recorder.stop())
            assertEquals(AudioRecorderState.Idle, recorder.state.value)
        } finally {
            recorder.release()
        }
    }

    @Test
    fun permissionDenied_failsBeforeCreatingInput() = runBlocking {
        val calls = AtomicInteger(0)
        val input = FakeAudioInput(emptyList())
        val recorder = AudioRecorder(
            factory = fakeFactory(input, calls),
            permissionCheck = { false },
        )
        try {
            val result = recorder.start()
            assertTrue(result.isFailure)
            val exception = result.exceptionOrNull() as AudioRecorderException
            assertEquals(AudioRecorderError.PERMISSION_DENIED, exception.error)
            assertEquals(0, calls.get())
            assertFalse(input.started.get())
            assertEquals(
                AudioRecorderError.PERMISSION_DENIED,
                (recorder.state.value as AudioRecorderState.Error).error,
            )
        } finally {
            recorder.release()
        }
    }

    @Test
    fun securityExceptionDuringStart_isMappedToPermissionDenied() = runBlocking {
        val input = FakeAudioInput(emptyList(), startFailure = SecurityException("revoked"))
        val recorder = AudioRecorder(factory = fakeFactory(input), dispatcher = Dispatchers.Default)
        try {
            val result = recorder.start()
            assertTrue(result.isFailure)
            assertEquals(AudioRecorderError.PERMISSION_DENIED, (result.exceptionOrNull() as AudioRecorderException).error)
            assertTrue(input.released.get())
            assertEquals(
                AudioRecorderError.PERMISSION_DENIED,
                (recorder.state.value as AudioRecorderState.Error).error,
            )
        } finally {
            recorder.release()
        }
    }

    @Test
    fun initializationFailure_isReportedAndInputReleased() = runBlocking {
        val input = FakeAudioInput(emptyList(), startFailure = IllegalStateException("no audio hardware"))
        val recorder = AudioRecorder(factory = fakeFactory(input), dispatcher = Dispatchers.Default)
        try {
            val result = recorder.start()
            assertTrue(result.isFailure)
            assertEquals(AudioRecorderError.INITIALIZATION_FAILED, (result.exceptionOrNull() as AudioRecorderException).error)
            assertTrue(input.released.get())
            assertEquals(
                AudioRecorderError.INITIALIZATION_FAILED,
                (recorder.state.value as AudioRecorderState.Error).error,
            )
        } finally {
            recorder.release()
        }
    }

    @Test
    fun readFailure_releasesInputAndPublishesError() = runBlocking {
        val input = FakeAudioInput(emptyList(), failReadAfterQueueEmpties = true)
        val recorder = AudioRecorder(factory = fakeFactory(input), dispatcher = Dispatchers.Default)
        try {
            assertTrue(recorder.start().isSuccess)
            val state = withTimeout(2_000) {
                recorder.state.first { it is AudioRecorderState.Error }
            } as AudioRecorderState.Error
            assertEquals(AudioRecorderError.READ_FAILED, state.error)
            assertTrue(input.stopped.get())
            assertTrue(input.released.get())
        } finally {
            recorder.release()
        }
    }

    @Test
    fun startWhileRecording_failsWithAlreadyRunning() = runBlocking {
        val calls = AtomicInteger(0)
        val input = FakeAudioInput(emptyList())
        val recorder = AudioRecorder(factory = fakeFactory(input, calls), dispatcher = Dispatchers.Default)
        try {
            assertTrue(recorder.start().isSuccess)
            val second = recorder.start()
            assertTrue(second.isFailure)
            assertEquals(AudioRecorderError.ALREADY_RUNNING, (second.exceptionOrNull() as AudioRecorderException).error)
            assertEquals(1, calls.get())
            assertTrue(recorder.stop())
        } finally {
            recorder.release()
        }
    }

    @Test
    fun stopThenStart_createsANewInput_session() = runBlocking {
        val calls = AtomicInteger(0)
        val input = FakeAudioInput(emptyList())
        val recorder = AudioRecorder(factory = fakeFactory(input, calls), dispatcher = Dispatchers.Default)
        try {
            assertTrue(recorder.start().isSuccess)
            assertTrue(recorder.stop())
            assertEquals(AudioRecorderState.Idle, recorder.state.value)
            assertTrue(recorder.start().isSuccess)
            assertEquals(2, calls.get())
            assertTrue(recorder.stop())
        } finally {
            recorder.release()
            recorder.release()
        }
        assertEquals(AudioRecorderState.Released, recorder.state.value)
        val afterRelease = recorder.start()
        assertTrue(afterRelease.isFailure)
        assertEquals(AudioRecorderError.RELEASED, (afterRelease.exceptionOrNull() as AudioRecorderException).error)
    }
}
