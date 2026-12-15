package com.memento.speech.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PcmRingBufferTest {
    @Test
    fun snapshot_isChronologicalAndWraps() {
        val buffer = PcmRingBuffer(capacity = 5)
        buffer.write(floatArrayOf(1f, 2f))
        assertArrayEquals(floatArrayOf(1f, 2f), buffer.snapshot(), 0f)
        assertEquals(2, buffer.size)

        buffer.write(floatArrayOf(3f, 4f, 5f, 6f))
        assertArrayEquals(floatArrayOf(2f, 3f, 4f, 5f, 6f), buffer.snapshot(), 0f)
        assertEquals(5, buffer.size)
        assertArrayEquals(floatArrayOf(4f, 5f, 6f), buffer.snapshot(3), 0f)
        assertArrayEquals(floatArrayOf(5f, 6f), buffer.snapshot(2), 0f)
        assertArrayEquals(floatArrayOf(6f), buffer.snapshot(1), 0f)
    }

    @Test
    fun writeLargerThanCapacity_keepsNewestSamples() {
        val buffer = PcmRingBuffer(capacity = 4)
        buffer.write(FloatArray(10) { it.toFloat() })
        assertArrayEquals(floatArrayOf(6f, 7f, 8f, 9f), buffer.snapshot(), 0f)
        assertEquals(4, buffer.size)
    }

    @Test
    fun writeRespectsCount() {
        val buffer = PcmRingBuffer(capacity = 3)
        buffer.write(floatArrayOf(9f, 8f, 7f, 6f), count = 2)
        assertArrayEquals(floatArrayOf(9f, 8f), buffer.snapshot(), 0f)
    }

    @Test
    fun clear_emptiesBuffer() {
        val buffer = PcmRingBuffer(capacity = 3)
        buffer.write(floatArrayOf(1f, 2f, 3f))
        buffer.clear()
        assertEquals(0, buffer.size)
        assertEquals(0, buffer.snapshot().size)
        buffer.write(floatArrayOf(4f))
        assertArrayEquals(floatArrayOf(4f), buffer.snapshot(), 0f)
    }

    @Test
    fun edgeRequests_areSafe() {
        val buffer = PcmRingBuffer(capacity = 3)
        assertArrayEquals(FloatArray(0), buffer.snapshot(0), 0f)
        buffer.write(floatArrayOf(1f), count = 0)
        assertEquals(0, buffer.size)
        assertThrows(IllegalArgumentException::class.java) {
            buffer.write(floatArrayOf(1f), count = 2)
        }
        assertThrows(IllegalArgumentException::class.java) { PcmRingBuffer(0) }
        assertThrows(IllegalArgumentException::class.java) { buffer.snapshot(-1) }
    }
}
