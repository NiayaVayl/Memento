package com.memento.speech.preprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class KaldiFbankTest {
    private val fbank = KaldiFbank()

    @Test
    fun fbank_matchesPythonReferenceOnRealSpeech() {
        val audio = readWav("phase3/cosyvoice_zh.wav")
        val expected = readFloats("phase3/fbank_cosyvoice_zh.bin")
        val result = fbank.compute(audio)
        assertEquals(346, result.frames)
        assertEquals(expected.size, result.values.size)
        val diff = maxAbsDiff(expected, result.values)
        assertTrue("fbank max abs diff $diff exceeds tolerance", diff < 5e-4f)
    }

    @Test
    fun lfrAndCmvn_matchPythonReference() {
        val audio = readWav("phase3/cosyvoice_zh.wav")
        val expected = readFloats("phase3/sensevoice_features_cosyvoice_zh.bin")
        val cmvnText = readText("phase3/cmvn.json")
        val frontend = SenseVoiceFrontend(CmvnJsonParser.parse(cmvnText))
        val result = frontend.extract(audio)
        assertEquals(346, result.fbankFrameCount)
        assertEquals(58, result.frameCount)
        assertEquals(expected.size, result.values.size)
        val diff = maxAbsDiff(expected, result.values)
        assertTrue("lfr+cmvn max abs diff $diff exceeds tolerance", diff < 1e-3f)
    }

    @Test
    fun offsetWindowMatchesCopiedPcmExactly() {
        val audio = readWav("phase3/cosyvoice_zh.wav")
        val offset = 6_401
        val count = 16_000
        val copied = fbank.compute(audio.copyOfRange(offset, offset + count))
        val direct = fbank.compute(audio, count, offset)
        assertTrue(copied.values.contentEquals(direct.values))
        assertTrue(runCatching { fbank.compute(audio, count, audio.size - count + 1) }.isFailure)
    }

    @Test
    fun zeroAndTooShortAudio_produceNoFrames() {
        assertEquals(0, fbank.compute(FloatArray(0)).frames)
        assertEquals(0, fbank.compute(FloatArray(399)).frames)
        assertEquals(1, fbank.compute(FloatArray(400)).frames)
    }

    @Test
    fun frameCount_usesSnipEdges() {
        // 16,000 samples = 1 s: 1 + (16000 - 400) / 160 = 98 frames.
        assertEquals(98, fbank.compute(FloatArray(16_000)).frames)
    }

    @Test
    fun cmvnJsonParser_readsRealCmvnFile() {
        val cmvn = CmvnJsonParser.parse(readText("phase3/cmvn.json"))
        assertEquals(560, cmvn.shift.size)
        assertEquals(560, cmvn.scale.size)
        assertEquals(-8.311879f, cmvn.shift[0], 1e-5f)
        assertEquals(0.155774995f, cmvn.scale[0], 1e-7f)
    }

    private fun maxAbsDiff(expected: FloatArray, actual: FloatArray): Float {
        var maxDiff = 0f
        for (i in expected.indices) {
            val d = abs(expected[i] - actual[i])
            if (d > maxDiff) maxDiff = d
        }
        return maxDiff
    }

    private fun readText(path: String): String =
        String(resource(path), Charsets.UTF_8)

    private fun readFloats(path: String): FloatArray {
        val bytes = resource(path)
        require(bytes.size % 4 == 0)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        return FloatArray(buffer.remaining()).also { buffer.get(it) }
    }

    /** Minimal RIFF/WAVE PCM16 mono 16 kHz reader used only by tests. */
    private fun readWav(path: String): FloatArray {
        val bytes = resource(path)
        require(String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF")
        require(String(bytes, 8, 4, Charsets.US_ASCII) == "WAVE")
        var offset = 12
        var pcmOffset = -1
        var pcmLength = 0
        var sampleRate = 0
        var channels = 0
        var bitsPerSample = 0
        var audioFormat = 0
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
        require(audioFormat == 1 && channels == 1 && sampleRate == 16_000 && bitsPerSample == 16) {
            "unexpected WAV format: fmt=$audioFormat ch=$channels sr=$sampleRate bits=$bitsPerSample"
        }
        require(pcmOffset >= 0)
        val count = pcmLength / 2
        return FloatArray(count) { index ->
            buffer.getShort(pcmOffset + index * 2).toFloat() / 32768f
        }
    }

    private fun resource(path: String): ByteArray {
        val stream = javaClass.classLoader?.getResourceAsStream(path)
        assertNotNull("missing test resource $path", stream)
        return stream!!.use { it.readBytes() }
    }
}
