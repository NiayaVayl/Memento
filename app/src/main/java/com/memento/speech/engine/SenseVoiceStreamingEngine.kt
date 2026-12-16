package com.memento.speech.engine

import com.memento.speech.inference.ModelUnavailableException
import com.memento.speech.inference.SenseVoiceModelRunner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Real local streaming engine for SenseVoice-Small Q8 (TFLite/LiteRT):
 *
 * AudioRecord-style normalized PCM chunks -> 1 s window ticks over the trailing 3.7 s ->
 * Android/Kotlin fbank + LFR + CMVN -> LiteRT `sv_63` inference -> CTC decode ->
 * [SenseVoiceTranscriptAssembler] stable-prefix stitch -> StateFlow partial/final updates.
 *
 * SenseVoice is not a native streaming model: each tick is a fresh window decode. The engine
 * therefore owns windowing and stable-prefix assembly. Inference runs on [dispatcher] and is
 * serialized by a mutex so callers may safely drive it from a ViewModel/coroutine without
 * blocking the main thread.
 */
class SenseVoiceStreamingEngine(
    private val environment: SenseVoiceEngineEnvironment,
    private val config: AsrEngineConfig = AsrEngineConfig(),
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : AsrEngine {
    private val mutex = Mutex()
    private val assembler = SenseVoiceTranscriptAssembler(environment.decoder, config)

    private val _state = MutableStateFlow<AsrEngineState>(AsrEngineState.Uninitialized)
    override val state: StateFlow<AsrEngineState> = _state.asStateFlow()

    private val _results = MutableStateFlow(RecognitionResult())
    override val results: StateFlow<RecognitionResult> = _results.asStateFlow()

    private val _performance = MutableStateFlow(AsrPerformanceStats())
    override val performance: StateFlow<AsrPerformanceStats> = _performance.asStateFlow()

    private var runner: SenseVoiceModelRunner? = null
    private var released = false
    private var sessionActive = false
    private var sessionFailed = false

    private var audio = FloatArray(0)
    private var audioLength = 0
    private var nextWindowEndSample = 0
    private var lastProcessedEndSample = 0

    override suspend fun initialize(): Result<Unit> = mutex.withLock {
        if (released) {
            return@withLock Result.failure(
                AsrEngineException(AsrEngineError.RELEASED, "Engine has been released"),
            )
        }
        if (runner != null) {
            if (_state.value !is AsrEngineState.Listening) _state.value = AsrEngineState.Ready
            return@withLock Result.success(Unit)
        }
        _state.value = AsrEngineState.Initializing
        try {
            val created = withContext(dispatcher) { environment.modelFactory.create() }
            runner = created
            _state.value = AsrEngineState.Ready
            Result.success(Unit)
        } catch (cancelled: CancellationException) {
            _state.value = AsrEngineState.Uninitialized
            throw cancelled
        } catch (error: ModelUnavailableException) {
            failInitialization(AsrEngineError.MODEL_UNAVAILABLE, error.message, error)
        } catch (error: Exception) {
            failInitialization(AsrEngineError.INITIALIZATION_FAILED, error.message, error)
        }
    }

    override suspend fun startSession(): Result<Unit> = mutex.withLock {
        if (released) {
            return@withLock Result.failure(
                AsrEngineException(AsrEngineError.RELEASED, "Engine has been released"),
            )
        }
        if (runner == null) {
            return@withLock Result.failure(
                AsrEngineException(AsrEngineError.NOT_INITIALIZED, "Call initialize() before startSession()"),
            )
        }
        if (sessionActive) {
            return@withLock Result.failure(
                AsrEngineException(AsrEngineError.SESSION_ACTIVE, "A session is already active"),
            )
        }
        resetSessionState()
        _results.value = RecognitionResult()
        _performance.value = AsrPerformanceStats()
        sessionActive = true
        sessionFailed = false
        _state.value = AsrEngineState.Listening
        Result.success(Unit)
    }

    override suspend fun acceptAudio(samples: FloatArray): RecognitionResult = mutex.withLock {
        if (released) return@withLock _results.value.copy(partialText = "", isFinal = true)
        if (!sessionActive) {
            val code = if (runner == null) AsrEngineError.NOT_INITIALIZED else AsrEngineError.INVALID_STATE
            _state.value = AsrEngineState.Error(code, "No active session; call startSession() first")
            return@withLock _results.value
        }
        if (sessionFailed) return@withLock _results.value
        val activeRunner = runner ?: return@withLock _results.value

        withContext(dispatcher) {
            appendAudio(samples)
            try {
                while (audioLength >= nextWindowEndSample) {
                    val end = nextWindowEndSample
                    val window = decodeWindow(activeRunner, end)
                    if (window != null) {
                        _results.value = assembler.accept(window)
                    }
                    lastProcessedEndSample = end
                    nextWindowEndSample += config.strideSamples
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: WindowFailure) {
                onWindowFailure(failure.code, failure.message, failure.cause)
            } catch (error: Exception) {
                onWindowFailure(AsrEngineError.INFERENCE_FAILED, error.message ?: "Window processing failed", error)
            }
            _results.value
        }
    }

    override suspend fun finishSession(): RecognitionResult = mutex.withLock {
        if (released) return@withLock _results.value.copy(partialText = "", isFinal = true)
        if (!sessionActive) {
            return@withLock _results.value.copy(partialText = "", isFinal = true)
        }
        val activeRunner = runner
        if (sessionFailed || activeRunner == null) {
            return@withLock finishAfterFailure()
        }

        var failureCode: AsrEngineError? = null
        var failureMessage: String? = null
        val result = withContext(dispatcher) {
            try {
                val finalWindow: TranscriptWindow? = when {
                    audioLength == 0 || lastProcessedEndSample == audioLength -> null
                    else -> decodeWindow(activeRunner, audioLength)
                }
                assembler.finish(finalWindow)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: WindowFailure) {
                failureCode = failure.code
                failureMessage = failure.message
                null
            } catch (error: Exception) {
                failureCode = AsrEngineError.INFERENCE_FAILED
                failureMessage = error.message ?: "Final window processing failed"
                null
            }
        }
        if (failureCode != null) {
            return@withLock finishAfterFailure(failureCode, failureMessage)
        }
        _results.value = result!!
        sessionActive = false
        sessionFailed = false
        resetAudioBuffer()
        _state.value = AsrEngineState.Ready
        result
    }

    override suspend fun close() = mutex.withLock {
        if (released) return@withLock
        val active = runner
        runner = null
        sessionActive = false
        sessionFailed = false
        resetAudioBuffer()
        assembler.reset()
        released = true
        _state.value = AsrEngineState.Released
        if (active != null) {
            withContext(dispatcher) {
                runCatching { active.close() }
            }
        }
    }

    /** Decodes one trailing window ending at [endSample]; returns null if too short for one frame. */
    private fun decodeWindow(runner: SenseVoiceModelRunner, endSample: Int): TranscriptWindow? {
        val startSample = maxOf(0, endSample - config.windowSamples)
        val count = endSample - startSample
        if (count <= 0) return null
        val segment = FloatArray(count)
        audio.copyInto(segment, 0, startSample, endSample)

        val featureStart = System.nanoTime()
        val features = try {
            environment.frontend.extract(segment, count)
        } catch (error: Exception) {
            throw WindowFailure(AsrEngineError.FEATURE_EXTRACTION_FAILED, error.message, error)
        }
        val featureMs = (System.nanoTime() - featureStart) / 1_000_000L
        if (features.frameCount == 0) return null

        val inferenceStart = System.nanoTime()
        val rawTokens = try {
            runner.infer(
                features = features.values,
                frameCount = features.frameCount,
                languageId = config.languageId,
                textnormId = config.textnormId,
            )
        } catch (error: Exception) {
            throw WindowFailure(AsrEngineError.INFERENCE_FAILED, error.message, error)
        }
        val inferenceMs = (System.nanoTime() - inferenceStart) / 1_000_000L

        val decoded = try {
            environment.decoder.decode(rawTokens)
        } catch (error: Exception) {
            throw WindowFailure(AsrEngineError.INFERENCE_FAILED, error.message, error)
        }

        val windowStartSec = startSample.toDouble() / config.sampleRateHz
        val windowEndSec = endSample.toDouble() / config.sampleRateHz
        val absoluteTokens = decoded.tokens.map { token ->
            token.copy(
                startSec = token.startSec + windowStartSec,
                endSec = token.endSec + windowStartSec,
            )
        }
        updatePerformance(
            endSampleMs = endSample * 1_000L / config.sampleRateHz,
            featureMs = featureMs,
            inferenceMs = inferenceMs,
        )
        return TranscriptWindow(
            windowStartSec = windowStartSec,
            windowEndSec = windowEndSec,
            tokens = absoluteTokens,
            detectedLanguage = decoded.detectedLanguage,
        )
    }

    private fun updatePerformance(endSampleMs: Long, featureMs: Long, inferenceMs: Long) {
        val previous = _performance.value
        _performance.value = previous.copy(
            windowCount = previous.windowCount + 1,
            audioProcessedMs = maxOf(previous.audioProcessedMs, endSampleMs),
            featureMs = previous.featureMs + featureMs,
            inferenceMs = previous.inferenceMs + inferenceMs,
        )
    }

    private fun onWindowFailure(code: AsrEngineError, message: String?, cause: Throwable?) {
        sessionFailed = true
        // Preserve confirmed text; drop the revisable partial until finishSession().
        _results.value = _results.value.copy(partialText = "")
        _state.value = AsrEngineState.Error(code, message)
        cause?.let { /* kept in the exception chain for callers that log engine errors */ }
    }

    private fun finishAfterFailure(
        code: AsrEngineError = AsrEngineError.INFERENCE_FAILED,
        message: String? = null,
    ): RecognitionResult {
        val confirmed = _results.value.confirmedText
        assembler.reset()
        val result = RecognitionResult(
            confirmedText = confirmed,
            partialText = "",
            isFinal = true,
            detectedLanguage = _results.value.detectedLanguage,
        )
        _results.value = result
        sessionActive = false
        sessionFailed = false
        resetAudioBuffer()
        _state.value = AsrEngineState.Error(code, message)
        return result
    }

    private fun appendAudio(samples: FloatArray) {
        if (samples.isEmpty()) return
        val needed = audioLength + samples.size
        if (needed > audio.size) {
            var newCapacity = if (audio.isEmpty()) 16_000 else audio.size
            while (newCapacity < needed) newCapacity *= 2
            audio = audio.copyOf(newCapacity)
        }
        samples.copyInto(audio, audioLength)
        audioLength += samples.size
    }

    private fun resetAudioBuffer() {
        audio = FloatArray(0)
        audioLength = 0
        nextWindowEndSample = 0
        lastProcessedEndSample = 0
    }

    private fun resetSessionState() {
        assembler.reset()
        resetAudioBuffer()
        audio = FloatArray(0)
        nextWindowEndSample = config.strideSamples
    }

    private fun failInitialization(code: AsrEngineError, message: String?, cause: Throwable?): Result<Unit> {
        _state.value = AsrEngineState.Error(code, message)
        return Result.failure(AsrEngineException(code, message, cause))
    }

    private class WindowFailure(
        val code: AsrEngineError,
        message: String?,
        cause: Throwable?,
    ) : Exception(message, cause)
}
