package com.memento.speech.engine

import com.memento.speech.decoder.SenseVoiceDecoder
import com.memento.speech.decoder.SenseVoiceTokens
import com.memento.speech.inference.ModelUnavailableException
import com.memento.speech.inference.SenseVoiceModelRunner
import com.memento.speech.inference.SenseVoiceModelRunnerFactory
import com.memento.speech.preprocessing.CmvnData
import com.memento.speech.preprocessing.SenseVoiceFrontend
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class SenseVoiceStreamingEngineTest {
    private val tokens = SenseVoiceTokens(
        mapOf(3 to "▁你", 4 to "▁好", 24884 to "<|zh|>"),
    )

    private class FakeRunner(
        var tokenId: Int = 3,
        var failOnCall: Int? = null,
    ) : SenseVoiceModelRunner {
        var calls = 0
        var closed = false

        override fun infer(
            features: FloatArray,
            frameCount: Int,
            languageId: Int,
            textnormId: Int,
        ): IntArray {
            calls++
            if (calls == failOnCall) throw IllegalStateException("simulated inference failure")
            // Emit one speech token at the first LFR frame of the window; everything else blank.
            return IntArray(frameCount + 4).also { it[4] = tokenId }
        }

        override fun close() {
            closed = true
        }
    }

    private val frontend = SenseVoiceFrontend(
        CmvnData(shift = FloatArray(CmvnData.DIM), scale = FloatArray(CmvnData.DIM) { 1f }),
    )

    private fun environment(
        runner: FakeRunner,
        factoryCalls: IntArray = IntArray(1),
    ): SenseVoiceEngineEnvironment = SenseVoiceEngineEnvironment(
        modelFactory = SenseVoiceModelRunnerFactory {
            factoryCalls[0]++
            runner
        },
        frontend = frontend,
        decoder = SenseVoiceDecoder(tokens),
    )

    private fun engine(runner: FakeRunner = FakeRunner()) =
        SenseVoiceStreamingEngine(environment(runner))

    private fun sine(seconds: Double, frequencyHz: Double = 440.0): FloatArray {
        val count = (seconds * 16_000).toInt()
        return FloatArray(count) { index ->
            (0.25 * sin(2.0 * PI * frequencyHz * index / 16_000.0)).toFloat()
        }
    }

    private suspend fun feed(
        engine: SenseVoiceStreamingEngine,
        audio: FloatArray,
        chunkSize: Int = 320,
    ): RecognitionResult {
        var offset = 0
        var result = engine.results.value
        while (offset < audio.size) {
            val end = minOf(offset + chunkSize, audio.size)
            result = engine.acceptAudio(audio.copyOfRange(offset, end))
            offset = end
        }
        return result
    }

    @Test
    fun initialize_isIdempotentAndLoadsRunnerOnce() = runBlocking {
        val runner = FakeRunner()
        val calls = IntArray(1)
        val engine = SenseVoiceStreamingEngine(environment(runner, calls))
        assertEquals(AsrEngineState.Uninitialized, engine.state.value)

        assertTrue(engine.initialize().isSuccess)
        assertEquals(AsrEngineState.Ready, engine.state.value)
        assertEquals(1, calls[0])

        assertTrue(engine.initialize().isSuccess)
        assertEquals(1, calls[0])
        engine.close()
        assertEquals(AsrEngineState.Released, engine.state.value)
        assertTrue(runner.closed)
        val afterClose = engine.initialize()
        assertTrue(afterClose.isFailure)
        assertEquals(
            AsrEngineError.RELEASED,
            (afterClose.exceptionOrNull() as AsrEngineException).code,
        )
    }

    @Test
    fun uninitializedAndInactiveSession_areRejected() = runBlocking {
        val engine = engine()
        val startBeforeInit = engine.startSession()
        assertTrue(startBeforeInit.isFailure)
        assertEquals(
            AsrEngineError.NOT_INITIALIZED,
            (startBeforeInit.exceptionOrNull() as AsrEngineException).code,
        )
        val acceptedBeforeStart = engine.acceptAudio(sine(0.1))
        assertTrue(acceptedBeforeStart.text.isEmpty())
        assertEquals(
            AsrEngineError.NOT_INITIALIZED,
            (engine.state.value as AsrEngineState.Error).code,
        )
        assertTrue(engine.initialize().isSuccess)
        assertTrue(engine.startSession().isSuccess)
        assertEquals(AsrEngineState.Listening, engine.state.value)
        // acceptAudio before initialize was rejected; once started a session it works.
        val active = engine.acceptAudio(sine(0.1))
        assertFalse(active.isFinal)
        assertEquals(AsrEngineState.Listening, engine.state.value)
        engine.close()
    }

    @Test
    fun streamsChunks_emitsPartialAndFinal_andResetsForNextSession() = runBlocking {
        val runner = FakeRunner(tokenId = 3)
        val engine = engine(runner)
        assertTrue(engine.initialize().isSuccess)
        assertTrue(engine.startSession().isSuccess)

        val beforeFinish = feed(engine, sine(2.5))
        assertFalse(beforeFinish.isFinal)
        assertEquals("", beforeFinish.confirmedText)
        assertEquals("你", beforeFinish.partialText)
        assertEquals("你", beforeFinish.text)
        assertEquals(2, engine.performance.value.windowCount) // ticks at 1 s and 2 s

        val finished = engine.finishSession()
        assertTrue(finished.isFinal)
        assertEquals("你", finished.confirmedText)
        assertEquals("", finished.partialText)
        assertEquals(AsrEngineState.Ready, engine.state.value)
        assertEquals(3, engine.performance.value.windowCount) // + final window at 2.5 s
        assertEquals(2_500L, engine.performance.value.audioProcessedMs)
        assertTrue(engine.performance.value.featureMs >= 0)
        assertTrue(engine.performance.value.inferenceMs >= 0)

        // A new session uses a clean result/performance state and different model output.
        runner.tokenId = 4
        assertTrue(engine.startSession().isSuccess)
        assertEquals(RecognitionResult(), engine.results.value)
        assertEquals(AsrPerformanceStats(), engine.performance.value)
        val second = feed(engine, sine(1.5))
        assertFalse(second.isFinal)
        assertEquals("", second.confirmedText)
        assertEquals("好", second.partialText)
        val secondFinal = engine.finishSession()
        assertTrue(secondFinal.isFinal)
        assertEquals("好", secondFinal.confirmedText)
        assertFalse(secondFinal.text.contains("你"))
        engine.close()
    }

    @Test
    fun earlyFirstWindow_onlyAddsProvisionalFirstTick_andKeepsFinalTranscript() = runBlocking {
        val baselineRunner = FakeRunner(tokenId = 3)
        val baseline = SenseVoiceStreamingEngine(environment(baselineRunner))
        val earlyRunner = FakeRunner(tokenId = 3)
        val early = SenseVoiceStreamingEngine(
            environment(earlyRunner),
            config = AsrEngineConfig(earlyFirstWindowMs = 500),
        )
        assertTrue(baseline.initialize().isSuccess)
        assertTrue(early.initialize().isSuccess)
        assertTrue(baseline.startSession().isSuccess)
        assertTrue(early.startSession().isSuccess)

        val audio = sine(2.5)
        // Before 1 s the baseline has no window; the early config already produced one at 500 ms.
        val baselineBefore = feed(baseline, audio.copyOfRange(0, 12_800))
        assertEquals(0, baseline.performance.value.windowCount)
        assertEquals("", baselineBefore.text)
        val earlyBefore = feed(early, audio.copyOfRange(0, 12_800))
        assertEquals(1, early.performance.value.windowCount)
        assertEquals("你", earlyBefore.text)

        // 2.5 s: early ticks are at 0.5, 1.0, 2.0 s; baseline ticks are at 1.0, 2.0 s.
        feed(baseline, audio.copyOfRange(12_800, audio.size))
        feed(early, audio.copyOfRange(12_800, audio.size))
        assertEquals(2, baseline.performance.value.windowCount)
        assertEquals(3, early.performance.value.windowCount)

        val baselineFinal = baseline.finishSession()
        val earlyFinal = early.finishSession()
        assertTrue(baselineFinal.isFinal)
        assertTrue(earlyFinal.isFinal)
        assertEquals(baselineFinal.confirmedText, earlyFinal.confirmedText)
        assertEquals(baselineFinal.text, earlyFinal.text)
        baseline.close()
        early.close()
    }

    @Test
    fun previewAfterSilenceIsProvisionalAndCannotLeakIntoFinalText() = runBlocking {
        val runner = FakeRunner()
        val engine = SenseVoiceStreamingEngine(environment(runner), AsrEngineConfig(earlyFirstWindowMs = 640))
        engine.initialize().getOrThrow()
        engine.startSession().getOrThrow()
        feed(engine, FloatArray(32_000))
        assertEquals(0, runner.calls)
        assertEquals(2, engine.performance.value.skippedSilentWindows)
        val preview = feed(engine, sine(0.64))
        assertEquals("你", preview.partialText)
        assertEquals("", preview.confirmedText)
        runner.tokenId = 4
        assertEquals("好", engine.finishSession().text)
        assertEquals(2, runner.calls)
        engine.startSession().getOrThrow()
        feed(engine, FloatArray(16_000))
        assertEquals("", engine.finishSession().text)
        assertEquals(2, runner.calls)
        engine.close()
    }

    @Test
    fun previewDoesNotTrimQuietLeadInOrSuppressSpeechLaterInStride() = runBlocking {
        val runner = FakeRunner()
        val engine = SenseVoiceStreamingEngine(environment(runner), AsrEngineConfig(earlyFirstWindowMs = 640))
        engine.initialize().getOrThrow()
        engine.startSession().getOrThrow()
        feed(engine, FloatArray(10_240))
        assertEquals(0, runner.calls)
        assertEquals("你", feed(engine, sine(0.36)).text)
        assertEquals("你", engine.finishSession().text)
        assertEquals(1, runner.calls)
        engine.close()
    }

    @Test
    fun previewAndRegularWindowsShareDetectorFramesWithoutReplayingSamples() = runBlocking {
        var frames = 0
        val detector = object : VoiceDetector {
            override fun probability(frame: FloatArray): Float {
                frames++
                return 1f
            }
            override fun reset() { frames = 0 }
        }
        val env = environment(FakeRunner()).copy(detectorFactory = { detector })
        val engine = SenseVoiceStreamingEngine(env, AsrEngineConfig(earlyFirstWindowMs = 640))
        engine.initialize().getOrThrow()
        engine.startSession().getOrThrow()
        feed(engine, sine(1.0))
        assertEquals(31, frames) // 16,000 samples, with 128 carried forward.
        feed(engine, sine(0.02))
        engine.finishSession()
        assertEquals(32, frames)
        engine.close()
    }

    @Test
    fun previewFailureStillAllowsTheRegularWindow() = runBlocking {
        val runner = FakeRunner(failOnCall = 1)
        val engine = SenseVoiceStreamingEngine(environment(runner), AsrEngineConfig(earlyFirstWindowMs = 640))
        engine.initialize().getOrThrow()
        engine.startSession().getOrThrow()
        assertEquals("", feed(engine, sine(0.64)).text)
        assertEquals(AsrEngineState.Listening, engine.state.value)
        assertEquals("你", feed(engine, sine(0.36)).text)
        assertEquals("你", engine.finishSession().text)
        assertEquals(2, runner.calls)
        engine.close()
    }

    @Test
    fun earlyFirstWindow_zeroIsDefault_andInvalidValuesAreRejected() {
        assertEquals(0, AsrEngineConfig().earlyFirstWindowMs)
        assertEquals(8_000, AsrEngineConfig(earlyFirstWindowMs = 500).earlyFirstWindowSamples)
        assertTrue(
            runCatching { AsrEngineConfig(earlyFirstWindowMs = 1_000) }.isFailure,
        )
        assertTrue(
            runCatching { AsrEngineConfig(earlyFirstWindowMs = -1) }.isFailure,
        )
        // Any non-negative value below the stride maps to whole samples at 16 kHz.
        assertEquals(2_400, AsrEngineConfig(earlyFirstWindowMs = 150).earlyFirstWindowSamples)
    }

    @Test
    fun inferenceFailure_preservesConfirmedText_andAllowsAnotherSession() = runBlocking {
        val runner = FakeRunner(tokenId = 3, failOnCall = 5)
        val engine = engine(runner)
        assertTrue(engine.initialize().isSuccess)
        assertTrue(engine.startSession().isSuccess)

        val afterFailure = feed(engine, sine(5.0))
        assertFalse(afterFailure.isFinal)
        assertEquals("你", afterFailure.confirmedText)
        assertEquals("", afterFailure.partialText)
        val errorState = engine.state.value as AsrEngineState.Error
        assertEquals(AsrEngineError.INFERENCE_FAILED, errorState.code)
        assertEquals(5, runner.calls)

        val final = engine.finishSession()
        assertTrue(final.isFinal)
        assertEquals("你", final.confirmedText)
        assertEquals("", final.partialText)
        assertEquals(AsrEngineError.INFERENCE_FAILED, (engine.state.value as AsrEngineState.Error).code)

        // Recovery: fix the model failure and start another session; old text is not retained.
        runner.failOnCall = null
        runner.tokenId = 4
        assertTrue(engine.startSession().isSuccess)
        assertEquals(AsrEngineState.Listening, engine.state.value)
        assertEquals("", engine.results.value.confirmedText)
        feed(engine, sine(1.5))
        val recovered = engine.finishSession()
        assertEquals("好", recovered.confirmedText)
        assertEquals(AsrEngineState.Ready, engine.state.value)
        engine.close()
    }

    @Test
    fun silentTicksAndFinalRemainderNeverReachTheRunner() = runBlocking {
        val runner = FakeRunner()
        val engine = engine(runner)
        engine.initialize().getOrThrow()
        for (duration in listOf(.3, 1.0, 3.7, 9.25)) {
            engine.startSession().getOrThrow()
            val dc = FloatArray((duration * 16_000).toInt()) { 0.01f }
            dc[100] = 0.9f // a single click should not open the gate
            assertEquals("", feed(engine, dc, chunkSize = 317).text)
            assertEquals("", engine.finishSession().text)
            assertEquals(0, runner.calls)
            assertEquals((duration * 1000).toLong(), engine.performance.value.audioProcessedMs)
        }
        engine.close()
    }

    @Test
    fun failedDetectorFallsBackOnceAndRecordingContinues() = runBlocking {
        val runner = FakeRunner()
        var attempts = 0
        val detector = object : VoiceDetector {
            override fun reset() = Unit
            override fun probability(frame: FloatArray): Float {
                attempts++
                throw UnsatisfiedLinkError("native detector unavailable")
            }
            override fun close() = error("native cleanup failed")
        }
        val engine = SenseVoiceStreamingEngine(environment(runner).copy(detectorFactory = { detector }))
        engine.initialize().getOrThrow()
        engine.startSession().getOrThrow()
        assertEquals("", engine.acceptAudio(FloatArray(16_000)).text)
        assertEquals("你", engine.acceptAudio(sine(1.0)).text)
        assertEquals("你", engine.finishSession().text)
        assertEquals(1, attempts)
        assertEquals(1, runner.calls)
        engine.close()
    }

    @Test
    fun pausesKeepPreviousTextAndPermitNewSpeech() = runBlocking {
        val runner = FakeRunner()
        val engine = engine(runner)
        engine.initialize().getOrThrow()
        engine.startSession().getOrThrow()
        val quiet = FloatArray(4 * 16_000)
        val voice = sine(.45) + FloatArray(8_800)
        assertEquals("你", engine.acceptAudio(quiet + voice + quiet).confirmedText)
        assertEquals(1, runner.calls)
        runner.tokenId = 4
        assertEquals("你好", engine.acceptAudio(voice).text)
        assertEquals("你好", engine.finishSession().text)
        assertEquals(2, runner.calls)
        engine.startSession().getOrThrow()
        assertEquals("", engine.acceptAudio(quiet).text)
        assertEquals("", engine.finishSession().text)
        engine.close()
    }

    @Test
    fun modelUnavailable_isReportedAsModelUnavailable() = runBlocking {
        val engine = SenseVoiceStreamingEngine(
            SenseVoiceEngineEnvironment(
                modelFactory = SenseVoiceModelRunnerFactory {
                    throw ModelUnavailableException("missing asset")
                },
                frontend = frontend,
                decoder = SenseVoiceDecoder(tokens),
            ),
        )
        val result = engine.initialize()
        assertTrue(result.isFailure)
        assertEquals(
            AsrEngineError.MODEL_UNAVAILABLE,
            (result.exceptionOrNull() as AsrEngineException).code,
        )
        assertEquals(
            AsrEngineError.MODEL_UNAVAILABLE,
            (engine.state.value as AsrEngineState.Error).code,
        )
        engine.close()
        assertEquals(AsrEngineState.Released, engine.state.value)
    }

    @Test
    fun close_releasesRunnerAndRejectsFurtherSessions() = runBlocking {
        val runner = FakeRunner()
        val engine = engine(runner)
        assertTrue(engine.initialize().isSuccess)
        engine.close()
        assertTrue(runner.closed)
        assertEquals(AsrEngineState.Released, engine.state.value)
        assertTrue(engine.startSession().isFailure)
        assertEquals(AsrEngineState.Released, engine.state.value)
        assertTrue(engine.acceptAudio(sine(0.1)).isFinal)
        engine.close() // idempotent
    }
}
