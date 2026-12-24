package com.memento.performance

import androidx.test.platform.app.InstrumentationRegistry
import com.memento.speech.decoder.DecodedToken
import com.memento.speech.decoder.SenseVoiceDecoder
import com.memento.speech.decoder.SenseVoiceTokens
import com.memento.speech.engine.AsrEngineConfig
import com.memento.speech.engine.RecognitionResult
import com.memento.speech.engine.SenseVoiceTranscriptAssembler
import com.memento.speech.engine.TranscriptWindow
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class BoundaryReplayTest {
    private val config = AsrEngineConfig(earlyFirstWindowMs = AsrEngineConfig.SPEECH_PREVIEW_MS)

    @Test
    fun compare() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(app.packageName.endsWith(".papercheck") && args.containsKey("boundary"))
        val table = app.assets.open("asr/tokens.txt").bufferedReader().use { SenseVoiceTokens.parse(it.readText()) }
        val decoder = SenseVoiceDecoder(table)
        val source = File(app.filesDir, "punctuation-3700.jsonl")
        val results = File(app.filesDir, "boundary.jsonl")
        results.bufferedWriter().use { out ->
            source.forEachLine { line ->
                val session = JSONObject(line)
                val control = SenseVoiceTranscriptAssembler(decoder, config)
                val trial = BoundaryExperiment(decoder, config)
                val preview = if (args.getString("boundary") == "preview") {
                    SenseVoiceTranscriptAssembler(decoder, config.copy(alignPreview = true))
                } else null
                val changes = JSONArray()
                val baselineTimes = JSONArray()
                val times = JSONArray()
                val events = session.getJSONArray("events")
                var prefix = ""
                var last = BoundaryExperiment.Display("", "", false)
                for (i in 0 until events.length()) {
                    val event = events.getJSONObject(i)
                    if (event.optBoolean("preview")) continue
                    val final = event.getBoolean("final")
                    val window = if (event.has("raw")) window(event, table, decoder) else null
                    val controlStart = System.nanoTime()
                    val expected = control.step(window, final)
                    val display = expected.text
                    baselineTimes.put(System.nanoTime() - controlStart)
                    assertEquals(event.getString("joined"), display)
                    assertEquals(event.getInt("confirmed"), expected.confirmedText.length)
                    val start = System.nanoTime()
                    val aligned = preview?.step(window, final)
                    last = if (aligned == null) trial.step(window, final) else BoundaryExperiment.Display(
                        aligned.confirmedText, aligned.confirmedText + aligned.previewSuffix, aligned.isFinal,
                    )
                    times.put(System.nanoTime() - start)
                    if (aligned != null) {
                        assertEquals(expected.confirmedText, aligned.confirmedText)
                        assertEquals(expected.partialText, aligned.partialText)
                        assertEquals(expected.text, aligned.text)
                        if (final || window == null) assertEquals(display, last.text)
                    }
                    check(last.confirmedText.startsWith(prefix) && last.text.startsWith(last.confirmedText))
                    prefix = last.confirmedText
                    if (last.text != display || prefix != expected.confirmedText) {
                        changes.put(JSONObject().put("index", i).put("joined", last.text)
                            .put("confirmed", prefix.length))
                    }
                }
                check(last.isFinal)
                out.appendLine(JSONObject().put("case", session.getString("case"))
                    .put("leadMs", session.getInt("leadMs")).put("text", last.text)
                    .put("changes", changes).put("baselineNanos", baselineTimes).put("nanos", times).toString())
            }
        }
    }

    private fun SenseVoiceTranscriptAssembler.step(window: TranscriptWindow?, final: Boolean) = when {
        final -> finish(window)
        window != null -> accept(window)
        else -> settlePause() ?: RecognitionResult(currentConfirmedText())
    }

    private fun window(event: JSONObject, table: SenseVoiceTokens, decoder: SenseVoiceDecoder): TranscriptWindow {
        val start = event.getInt("start") / 16000.0
        val frames = event.getJSONArray("frames")
        val ids = event.getJSONArray("ids")
        require(ids.length() == frames.length())
        val emitted = List(ids.length()) { i ->
            val id = ids.getInt(i)
            val t = frames.getInt(i) * SenseVoiceDecoder.FRAME_DURATION_SEC
            DecodedToken(id, checkNotNull(table.token(id)), t + start, t + 0.06 + start)
        }
        assertEquals(event.getString("raw"), decoder.render(emitted))
        return TranscriptWindow(start, event.getInt("end") / 16000.0, emitted)
    }

    @Test
    fun boundaryFixtures() {
        val decoder = SenseVoiceDecoder(SenseVoiceTokens(emptyMap()))
        fun run(first: String, next: String, times: List<Int>, expected: String, pause: Boolean = false) {
            fun window(text: String, end: Double, ms: List<Int>): TranscriptWindow {
                require(ms.size == text.length)
                return TranscriptWindow(end - 3.7, end, text.mapIndexed { i, c ->
                    DecodedToken(c.code, c.toString(), ms[i] / 1000.0, ms[i] / 1000.0 + 0.06)
                })
            }
            val trial = BoundaryExperiment(decoder, config)
            trial.step(window(first, 4.0, listOf(3000, 3120, 3240, 3360, 3480)), false)
            val second = window(next, 5.0, times)
            assertEquals(expected, trial.step(second, false).text)
            if (pause) assertEquals(expected, trial.step(null, false).text)
            assertEquals(expected, trial.step(null, true).text)
            val stopped = BoundaryExperiment(decoder, config)
            stopped.step(window(first, 4.0, listOf(3000, 3120, 3240, 3360, 3480)), false)
            stopped.step(second, false)
            assertEquals(expected, stopped.step(second.copy(windowEndSec = 5.1), true).text)
        }
        val late = listOf(3000, 3120, 3340, 3460, 3580)
        val early = listOf(3000, 3120, 3180, 3300, 3480)
        run("已经成年的", "已经成年的", late, "已经成年的")
        run("顶级掠势者", "顶级掠食者", early, "顶级掠食者", pause = true)
        run("可以去介绍", "可以去先介绍", listOf(3000, 3120, 3240, 3300, 3360, 3480), "可以去介绍")
        run("我说你你好", "我说你你好", late, "我说你你好")
        run("我说你你好", "我说你你好", early, "我说你你好")
        run("请识别识别", "请识别识别", early, "请识别识别")
        run("看ASR吗", "看ASR吗", listOf(3000, 3120, 3240, 3360, 3480), "看ASR吗")
        run("共123秒", "共123秒", listOf(3000, 3120, 3240, 3360, 3480), "共123秒")
        run("看AI▁I", "看AI▁I", listOf(3000, 3120, 3240, 3360, 3480), "看AI I")
    }
}
