package com.memento.performance

import android.os.Build
import android.os.Debug
import android.os.SystemClock
import android.view.WindowManager
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.memento.app.MainActivity
import com.memento.data.database.AppDatabase
import com.memento.data.repository.NoteRepositoryImpl
import com.memento.domain.usecase.NoteAutoSaver
import com.memento.speech.engine.AsrEngineConfig
import com.memento.speech.engine.AsrEngineState
import com.memento.speech.engine.SenseVoiceEngineEnvironment
import com.memento.speech.engine.SenseVoiceStreamingEngine
import com.memento.speech.engine.SpeechGate
import com.memento.speech.inference.SenseVoiceModelRunner
import com.memento.speech.inference.SenseVoiceModelRunnerFactory
import com.memento.speech.model.SenseVoiceAndroidRuntime
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Opt-in, fixture-only experiment. No microphone, WAV writer, production DB or model changes. */
class PunctuationReplayTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext
    private val assets = instrumentation.context.assets
    private val args = InstrumentationRegistry.getArguments()
    private val leadMs = args.getString("leadMs", "0").toInt()
    private var maxPss = 0L

    @Test
    fun replay(): Unit = runBlocking {
        assumeTrue(app.packageName.endsWith(".papercheck") && args.containsKey("window"))
        val mode = args.getString("window")!!
        require(mode in setOf("3700", "7500", "15000", "natural"))
        require(leadMs in 0..980 && leadMs % 20 == 0)
        // Some phones suspend background instrumentation between decoding ticks.
        // Keep only the isolated test window awake, without changing system settings.
        val foreground = if (args.getString("foreground") == "true") {
            ActivityScenario.launch(MainActivity::class.java)
        } else null
        foreground.use { activity ->
            activity?.onActivity { it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            replayCases(mode)
        }
    }

    private suspend fun replayCases(mode: String) {
        val env = SenseVoiceAndroidRuntime.prepare(app).getOrThrow()
        val model = env.modelFactory.create()
        val db = AppDatabase.create(app, "punctuation-test.db")
        try {
            val repo = NoteRepositoryImpl(db.noteDao())
            db.noteDao().count()
            val cases = JSONArray(assets.open("punctuation.json").bufferedReader().use { it.readText() })
            val dest = File(app.filesDir, "punctuation-$mode.jsonl")
            dest.bufferedWriter().use { out ->
                for (index in 0 until cases.length()) {
                    val spec = cases.getJSONObject(index)
                    val data = session(spec, mode, env, model, NoteAutoSaver(repo))
                    out.appendLine(data.toString())
                    out.flush()
                }
            }
        } finally {
            model.close()
            db.close()
            app.deleteDatabase("punctuation-test.db")
        }
    }

    // Keep the real engine in charge of gating, timestamps, compacting and joining.
    private class Tap(val model: SenseVoiceModelRunner) : SenseVoiceModelRunner {
        var raw: IntArray? = null
        override fun infer(features: FloatArray, frameCount: Int, languageId: Int, textnormId: Int): IntArray {
            check(raw == null)
            return model.infer(features, frameCount, languageId, textnormId).also { raw = it }
        }
    }

    private suspend fun session(
        spec: JSONObject,
        mode: String,
        env: SenseVoiceEngineEnvironment,
        model: SenseVoiceModelRunner,
        saver: NoteAutoSaver,
    ): JSONObject {
        val config = AsrEngineConfig(
            windowDurationMs = mode.toIntOrNull() ?: 15_000,
            earlyFirstWindowMs = AsrEngineConfig.SPEECH_PREVIEW_MS,
        )
        val tap = Tap(model)
        val engine = if (mode == "natural") null else SenseVoiceStreamingEngine(
            env.copy(
                modelFactory = SenseVoiceModelRunnerFactory { tap },
                detectorFactory = { checkNotNull(env.detectorFactory?.invoke()) },
            ),
            config,
        )
        val segments = if (engine == null) Segments(env, tap) else null
        val events = JSONArray()
        var samples = 0
        var earliest = 0
        var lastTick = 0
        var last = ""
        var first = -1L
        var maxAudio = 0
        var work = 0L
        val paced = spec.optBoolean("paced")
        val audio = pcm(spec).iterator()
        engine?.initialize()?.getOrThrow()
        engine?.startSession()?.getOrThrow()
        val t0 = clock()
        fun capture(text: String, confirmed: String, final: Boolean = false) {
            val ids = tap.raw
            tap.raw = null
            // A WAV may end mid-block. Feeding a block past a tick does not move the decode.
            val tick = samples / RATE
            val skipped = ids == null && !final && tick != lastTick && engine != null
            lastTick = tick
            if (skipped) earliest = tick * RATE - 6400
            if (ids == null && !skipped && !final) return
            val row = JSONObject().put("at", samples).put("final", final)
                .put("joined", text).put("confirmed", confirmed.length)
            if (ids != null) {
                val end = segments?.lastEnd ?: if (final) samples else {
                    (checkNotNull(engine).performance.value.audioProcessedMs * 16).toInt()
                }
                val start = segments?.lastStart ?: maxOf(earliest, end - config.windowSamples)
                val decoded = env.decoder.decode(ids)
                row.put("start", start).put("end", end)
                    .put("raw", decoded.text)
                    .put("preview", !final && engine != null && end % RATE != 0)
                    .put("ids", JSONArray(decoded.tokens.map { it.id }))
                    .put("frames", JSONArray(decoded.tokens.map { Math.round(it.startSec * 1000 / 60) }))
            }
            events.put(row)
            maxPss = maxOf(maxPss, Debug.getPss())
        }
        try {
            while (audio.hasNext()) {
                val chunk = audio.next()
                samples += chunk.size
                if (paced) delay((t0 + samples / 16 - clock()).coerceAtLeast(0))
                val start = clock()
                val result = engine?.acceptAudio(chunk)
                if (segments != null) segments.feed(chunk)
                val elapsed = clock() - start
                work += elapsed
                check(engine == null || engine.state.value is AsrEngineState.Listening)
                val text = result?.text ?: segments!!.text
                if (first < 0 && text.any(Char::isLetterOrDigit)) first = clock() - t0
                maxAudio = maxOf(maxAudio, engine?.retainedAudioSamples ?: segments!!.peak)
                check(maxAudio <= config.windowSamples + RATE)
                capture(text, result?.confirmedText ?: text)
                last = text
            }
            val stop = clock()
            val final = engine?.finishSession()?.text ?: segments!!.finish()
            val finished = clock()
            check(engine == null || engine.state.value is AsrEngineState.Ready)
            check(final.isNotBlank())
            if (first < 0) first = finished - t0
            saver.finish(final, samples / 16L).getOrThrow()
            val saved = clock()
            capture(final, final, true)
            return JSONObject().put("case", spec.getString("id")).put("window", mode)
                .put("device", Build.MODEL).put("abi", Build.SUPPORTED_ABIS[0]).put("sdk", Build.VERSION.SDK_INT)
                .put("leadMs", leadMs).put("samples", samples).put("retained", maxAudio)
                .put("workMs", work + finished - stop).put("finishMs", finished - stop)
                .put("saveMs", saved - stop).put("pssKb", maxPss)
                .put("peakRssKb", File("/proc/self/status").useLines { lines ->
                    lines.first { it.startsWith("VmHWM:") }.filter(Char::isDigit).toLong()
                }).put("beforeStop", last).put("text", final).put("events", events).apply {
                    if (paced) put("firstMs", first).put("endToSaveMs", saved - t0 - samples / 16)
                }
        } finally {
            engine?.close()
            segments?.close()
        }
    }

    /** Read the known PCM16 mono fixtures one block at a time. Never write the joined audio. */
    private fun pcm(spec: JSONObject) = sequence {
        // Shift the same speech across fixed stride boundaries without trimming or resampling.
        repeat(leadMs / 20) { yield(FloatArray(320)) }
        val ids = spec.getJSONArray("clips")
        for (i in 0 until ids.length()) {
            if (i > 0) repeat(spec.getInt("gapMs") / 20) { yield(FloatArray(320)) }
            val id = ids.getString(i)
            val path = if (id.startsWith("zh")) "phase8/$id.wav" else "phase9/$id.wav"
            assets.open(path).buffered().use { stream ->
                val data = java.io.DataInputStream(stream)
                val bytes = ByteArray(640)
                val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                data.readFully(bytes, 0, 44)
                check(b.getInt(24) == RATE && b.getShort(22).toInt() == 1 && b.getShort(34).toInt() == 16)
                check(String(bytes, 36, 4, Charsets.US_ASCII) == "data")
                var left = b.getInt(40)
                while (left > 0) {
                    val n = minOf(left, bytes.size)
                    data.readFully(bytes, 0, n)
                    yield(FloatArray(n / 2) { b.getShort(2 * it) / 32768f })
                    left -= n
                }
            }
        }
    }

    /** Keep Silero's state continuous. Split on quiet frames, or exactly at 15 seconds. */
    private class Segments(val env: SenseVoiceEngineEnvironment, val tap: Tap) : AutoCloseable {
        private val gate = SpeechGate(checkNotNull(env.detectorFactory?.invoke()))
        private val audio = FloatArray(15 * RATE)
        private var count = 0
        private var offset = 0
        private var voice = 0
        var peak = 0
        var lastStart = 0
        var lastEnd = 0
        var text = ""

        fun feed(chunk: FloatArray) {
            var pos = 0
            while (pos < chunk.size) {
                val absolute = offset + count
                val n = minOf(512 - absolute % 512, audio.size - count, chunk.size - pos)
                chunk.copyInto(audio, count, pos, pos + n)
                gate.needsDecode(chunk, pos, n, absolute.toLong(), false)
                count += n
                pos += n
                peak = maxOf(peak, count)
                if (gate.speechDetected) voice = count
                if (count == audio.size || (voice > 0 && count - voice >= 7680)) flush()
            }
        }

        fun finish(): String {
            gate.needsDecode(audio, count, 0, (offset + count).toLong(), true)
            if (gate.speechDetected) voice = count
            flush()
            return text
        }

        private fun flush() {
            if (voice > 0) {
                val f = env.frontend.extract(audio, count)
                val ids = tap.infer(f.values, f.frameCount, AsrEngineConfig.LANGUAGE_AUTO, AsrEngineConfig.TEXTNORM_WITH_ITN)
                text += env.decoder.decode(ids).text
                lastStart = offset
                lastEnd = offset + count
            }
            offset += count
            count = 0
            voice = 0
        }

        override fun close() = gate.close()
    }

    private companion object {
        const val RATE = 16000
        fun clock() = SystemClock.elapsedRealtime()
    }
}
