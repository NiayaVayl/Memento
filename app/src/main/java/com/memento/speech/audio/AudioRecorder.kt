package com.memento.speech.audio

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Real Android AudioRecord capture with:
 *  - 16 kHz mono PCM16 (configurable, defaults match the validated SenseVoice input),
 *  - app-side chunking (20 ms chunks by default),
 *  - a five-second ring buffer for the Phase 3 sliding window,
 *  - RMS / peak / dBFS volume detection per chunk,
 *  - explicit permission and lifecycle handling.
 *
 * AudioRecord runs on [dispatcher] (IO by default); callers never perform reads on the main
 * thread. [chunks] drops the oldest queued chunk if a consumer falls behind, while the ring
 * buffer always retains the latest audio.
 */
class AudioRecorder(
    private val factory: AudioInputFactory,
    val config: AudioConfig = AudioConfig(),
    private val permissionCheck: () -> Boolean = { true },
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val idlePollDelayMs: Long = 2L,
    /**
     * Optional synchronous listener for every captured chunk. It is invoked on the capture
     * coroutine before the SharedFlow emit path and is never dropped when a Flow consumer falls
     * behind. The recording ViewModel uses it to enqueue chunks for sequential ASR processing so
     * no audio is lost while a window is being inferred.
     */
    private val onChunk: ((AudioChunk) -> Unit)? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val lifecycleMutex = Mutex()
    private val buffer = PcmRingBuffer(config.ringBufferCapacitySamples)

    private val _state = MutableStateFlow<AudioRecorderState>(AudioRecorderState.Idle)
    val state: StateFlow<AudioRecorderState> = _state.asStateFlow()

    private val _chunks = MutableSharedFlow<AudioChunk>(
        extraBufferCapacity = CHUNK_BUFFER_CAPACITY,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val chunks: SharedFlow<AudioChunk> = _chunks.asSharedFlow()

    @Volatile
    private var input: AudioInput? = null

    @Volatile
    private var captureJob: Job? = null

    @Volatile
    private var released: Boolean = false

    private var sequence: Long = 0L

    /**
     * Checks permission, creates and starts AudioRecord, then launches the capture loop. Returns
     * a failure with [AudioRecorderException] and publishes an Error state instead of throwing.
     */
    suspend fun start(): Result<Unit> = lifecycleMutex.withLock {
        if (released) {
            return@withLock Result.failure(
                AudioRecorderException(
                    AudioRecorderError.RELEASED,
                    "AudioRecorder has been released",
                ),
            )
        }
        if (captureJob?.isActive == true || _state.value == AudioRecorderState.Recording) {
            return@withLock Result.failure(
                AudioRecorderException(
                    AudioRecorderError.ALREADY_RUNNING,
                    "AudioRecorder is already recording",
                ),
            )
        }
        if (!permissionCheck()) {
            return@withLock failPermissionDenied("RECORD_AUDIO permission is not granted")
        }

        val created = try {
            factory.create(config)
        } catch (error: SecurityException) {
            return@withLock failPermissionDenied("Microphone permission denied")
        } catch (error: Exception) {
            return@withLock failWith(
                AudioRecorderError.INITIALIZATION_FAILED,
                error.message ?: "AudioRecord creation failed",
                error,
            )
        }

        try {
            withContext(dispatcher) { created.start() }
        } catch (error: SecurityException) {
            runCatching { created.release() }
            return@withLock failPermissionDenied("Microphone permission denied")
        } catch (error: AudioRecorderException) {
            runCatching { created.release() }
            return@withLock failWith(error.error, error.message.orEmpty(), error)
        } catch (error: Exception) {
            runCatching { created.release() }
            return@withLock failWith(
                AudioRecorderError.INITIALIZATION_FAILED,
                error.message ?: "AudioRecord.startRecording failed",
                error,
            )
        }

        input = created
        buffer.clear()
        sequence = 0L
        _state.value = AudioRecorderState.Recording
        captureJob = scope.launch { captureLoop(created) }
        Result.success(Unit)
    }

    /**
     * Stops capture, releases AudioRecord and returns to Idle. Recent samples remain available
     * through [recentSamples] for a final transcription pass. Idempotent.
     */
    suspend fun stop(): Boolean = lifecycleMutex.withLock {
        if (released) return@withLock false
        stopLocked()
        true
    }

    /**
     * Stops any active capture, cancels the module scope, clears the buffer and enters the
     * terminal Released state. Further [start] calls fail with [AudioRecorderError.RELEASED].
     */
    suspend fun release() = lifecycleMutex.withLock {
        if (released) return@withLock
        stopLocked()
        released = true
        scope.cancel()
        buffer.clear()
        _state.value = AudioRecorderState.Released
    }

    /** Latest normalized samples in chronological order, up to [maxSamples]. */
    fun recentSamples(maxSamples: Int = config.ringBufferCapacitySamples): FloatArray =
        buffer.snapshot(maxSamples)

    private suspend fun stopLocked() {
        val activeInput = input
        val activeJob = captureJob
        input = null
        captureJob = null
        activeJob?.cancel()
        if (activeInput != null) {
            withContext(dispatcher) {
                runCatching { activeInput.stop() }
                runCatching { activeInput.release() }
            }
        }
        activeJob?.join()
        if (!released) {
            _state.value = AudioRecorderState.Idle
        }
    }

    private suspend fun captureLoop(source: AudioInput) {
        val pcm = ShortArray(config.chunkSizeSamples)
        try {
            while (currentCoroutineContext().isActive) {
                val count = source.read(pcm, 0, pcm.size)
                if (!currentCoroutineContext().isActive) return
                if (count < 0) {
                    handleCaptureFailure(
                        source,
                        AudioRecorderError.READ_FAILED,
                        "AudioRecord.read returned $count",
                    )
                    return
                }
                if (count == 0) {
                    delay(idlePollDelayMs)
                    continue
                }
                val samples = PcmAudio.int16ToFloat(pcm, 0, count)
                buffer.write(samples, samples.size)
                val rms = PcmAudio.rms(samples)
                val peak = PcmAudio.peak(samples)
                val chunk = AudioChunk(
                    sequence = sequence++,
                    samples = samples,
                    sampleRateHz = config.sampleRateHz,
                    rms = rms,
                    peak = peak,
                    rmsDb = PcmAudio.dbFromAmplitude(rms),
                )
                _chunks.tryEmit(chunk)
                onChunk?.let { callback -> runCatching { callback(chunk) } }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: SecurityException) {
            if (!currentCoroutineContext().isActive) return
            handleCaptureFailure(
                source,
                AudioRecorderError.PERMISSION_DENIED,
                "Microphone permission was revoked",
            )
        } catch (error: Exception) {
            if (!currentCoroutineContext().isActive) return
            handleCaptureFailure(
                source,
                AudioRecorderError.READ_FAILED,
                error.message ?: "AudioRecord read failed",
            )
        }
    }

    private fun handleCaptureFailure(source: AudioInput, error: AudioRecorderError, message: String) {
        runCatching { source.stop() }
        runCatching { source.release() }
        if (input === source) {
            input = null
            captureJob = null
        }
        if (!released) {
            _state.value = AudioRecorderState.Error(error, message)
        }
    }

    private fun failPermissionDenied(message: String): Result<Unit> {
        _state.value = AudioRecorderState.Error(AudioRecorderError.PERMISSION_DENIED, message)
        return Result.failure(AudioRecorderException(AudioRecorderError.PERMISSION_DENIED, message))
    }

    private fun failWith(error: AudioRecorderError, message: String, cause: Throwable? = null): Result<Unit> {
        _state.value = AudioRecorderState.Error(error, message)
        return Result.failure(AudioRecorderException(error, message, cause))
    }

    companion object {
        private const val CHUNK_BUFFER_CAPACITY = 64
    }
}
