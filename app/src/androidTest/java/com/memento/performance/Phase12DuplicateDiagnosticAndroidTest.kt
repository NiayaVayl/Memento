package com.memento.performance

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

/**
 * Phase 12 diagnostic: logs confirmed/partial text after every sliding tick for six real FLEURS
 * clips so window-boundary duplication (e.g. "金金属", "才才") can be traced to the exact tick.
 * Not an accuracy gate; logs are under the Phase12Dup tag.
 */
@RunWith(AndroidJUnit4::class)
class Phase12DuplicateDiagnosticAndroidTest {
    private val tag = "Phase12Dup"
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext
    private val testContext = instrumentation.context

    @Test
    fun logPerTickTranscripts(): Unit = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        val clips = selectClips()
        val engine = withTimeout(240_000) {
            SenseVoiceAndroidRuntime.createEngine(targetContext).getOrThrow()
        }
        val initialized = withTimeout(240_000) { engine.initialize() }
        assertTrue("init failed: ${initialized.exceptionOrNull()}", initialized.isSuccess)
        try {
            for (clip in clips) {
                val audio = readWav("phase8/${clip.id}.wav")
                assertTrue(engine.startSession().isSuccess)
                var offset = 0
                var fedSamples = 0
                var lastWindow = 0
                withTimeout(180_000) {
                    while (offset < audio.size) {
                        val end = minOf(offset + CHUNK_SAMPLES, audio.size)
                        val result = engine.acceptAudio(audio.copyOfRange(offset, end))
                        fedSamples += end - offset
                        val windows = engine.performance.value.windowCount
                        if (windows > lastWindow) {
                            lastWindow = windows
                            Log.i(
                                tag,
                                "clip=${clip.id} audioMs=${fedSamples * 1_000L / SAMPLE_RATE} " +
                                    "win=$windows confirmed=[${result.confirmedText}] partial=[${result.partialText}]",
                            )
                        }
                        offset = end
                    }
                    val final = engine.finishSession()
                    Log.i(
                        tag,
                        "clip=${clip.id} FINAL=[${final.confirmedText}] REF=[${clip.reference}]",
                    )
                }
            }
            assertTrue(engine.state.value == AsrEngineState.Ready)
        } finally {
            engine.close()
        }
    }

    private data class Clip(val id: String, val reference: String)

    private fun selectClips(): List<Clip> {
        val array = JSONArray(testContext.assets.open("phase8/manifest.json").bufferedReader().use { it.readText() })
        val all = (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            item.getString("id") to Clip(item.getString("id"), item.getString("reference"))
        }
        // zh_01..zh_03 plus three more zh clips from the phase8 manifest.
        return all.filter { it.first.startsWith("zh_") }.take(6).map { it.second }
    }

    private fun readWav(assetPath: String): FloatArray {
        val bytes = testContext.assets.open(assetPath).use { it.readBytes() }
        require(String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF") { "$assetPath is not RIFF" }
        require(String(bytes, 8, 4, Charsets.US_ASCII) == "WAVE") { "$assetPath is not WAVE" }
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
        require(audioFormat == 1 && channels == 1 && sampleRate == SAMPLE_RATE && bitsPerSample == 16)
        return FloatArray(pcmLength / 2) { index ->
            buffer.getShort(pcmOffset + index * 2).toFloat() / 32768f
        }
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val CHUNK_SAMPLES = 320
    }
}
