package com.memento.speech.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class PcmWavWriterTest {
    @get:Rule val temporary = TemporaryFolder()

    private fun tempFile() = File(temporary.newFolder(), "recording.wav")

    @Test
    fun writesValidMonoPcm16WavHeaderAndSamples() {
        val file = tempFile()
        val writer = PcmWavWriter(file)
        writer.open()
        val samples = floatArrayOf(0f, 0.5f, -0.5f, 1f, -1f)
        writer.write(samples)
        assertTrue(writer.finish())

        assertTrue(file.isFile)
        val bytes = file.readBytes()
        assertEquals(44 + samples.size * 2, bytes.size)
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(bytes, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(bytes, 36, 4, Charsets.US_ASCII))
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(bytes.size - 8, buffer.getInt(4))
        assertEquals(16, buffer.getInt(16))
        assertEquals(1, buffer.getShort(20).toInt())
        assertEquals(1, buffer.getShort(22).toInt())
        assertEquals(16_000, buffer.getInt(24))
        assertEquals(32_000, buffer.getInt(28))
        assertEquals(2, buffer.getShort(32).toInt())
        assertEquals(16, buffer.getShort(34).toInt())
        assertEquals(samples.size * 2, buffer.getInt(40))
        val pcm = ShortArray(samples.size) { index -> buffer.getShort(44 + index * 2) }
        assertTrue(pcm.contentEquals(shortArrayOf(0, 16_384, -16_384, 32_767, -32_768)))
    }

    @Test
    fun flushHeader_maintainsPlayableSizesBeforeFinish() {
        val file = tempFile()
        val writer = PcmWavWriter(file)
        writer.open()
        writer.write(FloatArray(320) { 0.25f })
        writer.flushHeader()
        // Simulate reading an interrupted draft before finish() is called.
        val partial = file.readBytes()
        val buffer = ByteBuffer.wrap(partial).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(640, buffer.getInt(40))
        assertEquals(44 + 640, partial.size)
        writer.write(FloatArray(320) { -0.25f })
        writer.flushHeader()
        val afterSecond = file.readBytes()
        val secondBuffer = ByteBuffer.wrap(afterSecond).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(1_280, secondBuffer.getInt(40))
        assertTrue(writer.finish())
        assertEquals(44 + 1_280, file.length().toInt())
    }

    @Test
    fun shorterTailAfterCheckpointDoesNotAppendStaleSamples() {
        val file = tempFile()
        val writer = PcmWavWriter(file)
        writer.open()
        writer.write(floatArrayOf(0.5f, -0.5f, 1f))
        writer.flushHeader()
        writer.write(floatArrayOf(-1f, 0.5f), count = 1)
        writer.write(floatArrayOf(0f))
        assertTrue(writer.finish())
        val bytes = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(54, bytes.capacity())
        assertEquals(10, bytes.getInt(40))
        assertEquals(listOf(16384, -16384, 32767, -32768, 0), (44..52 step 2).map { bytes.getShort(it).toInt() })
    }

    @Test
    fun emptyAndAbortedRecordingsDeleteTheirFiles() {
        val emptyFile = tempFile()
        val emptyWriter = PcmWavWriter(emptyFile)
        emptyWriter.open()
        assertFalse(emptyWriter.finish())
        assertFalse(emptyFile.exists())

        val abortedFile = tempFile()
        val abortedWriter = PcmWavWriter(abortedFile)
        abortedWriter.open()
        abortedWriter.write(FloatArray(160) { 0.5f })
        assertTrue(abortedFile.exists())
        abortedWriter.abort()
        assertFalse(abortedFile.exists())

        val emptyAbort = tempFile()
        val emptyAbortWriter = PcmWavWriter(emptyAbort)
        emptyAbortWriter.open()
        emptyAbortWriter.abort()
        assertFalse(emptyAbort.exists())
    }
}
