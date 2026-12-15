package com.memento.speech.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PcmAudioTest {
    @Test
    fun pcm16_isNormalizedToFloatRange() {
        val floats = PcmAudio.int16ToFloat(shortArrayOf(0, 16_384, -32_768, 32_767))
        assertEquals(0f, floats[0], 0f)
        assertEquals(0.5f, floats[1], 0f)
        assertEquals(-1f, floats[2], 0f)
        assertEquals(32_767f / 32_768f, floats[3], 0f)
    }

    @Test
    fun pcm16_windowRespectsOffsetAndCount() {
        val floats = PcmAudio.int16ToFloat(shortArrayOf(0, 16_384, -16_384, 32_767), offset = 1, count = 2)
        assertEquals(floatArrayOf(0.5f, -0.5f).toList(), floats.toList())
    }

    @Test
    fun rmsAndPeak_areComputedOnWindow() {
        val samples = floatArrayOf(0.5f, -0.5f, 0.25f, -0.25f)
        assertEquals(0.3952847f, PcmAudio.rms(samples), 1e-5f)
        assertEquals(0.5f, PcmAudio.peak(samples), 0f)
        assertEquals(0.25f, PcmAudio.peak(samples, offset = 2, count = 2), 0f)
        assertEquals(0.5f, PcmAudio.rms(samples, offset = 0, count = 2), 1e-5f)
    }

    @Test
    fun emptyWindow_isSilent() {
        assertEquals(0f, PcmAudio.rms(FloatArray(0)), 0f)
        assertEquals(0f, PcmAudio.peak(FloatArray(0)), 0f)
        assertEquals(PcmAudio.MIN_DBFS, PcmAudio.dbFromAmplitude(0f), 0f)
    }

    @Test
    fun amplitudeToDb_clampsToValidRange() {
        assertEquals(0f, PcmAudio.dbFromAmplitude(1f), 1e-4f)
        assertEquals(-6.0206f, PcmAudio.dbFromAmplitude(0.5f), 1e-3f)
        assertEquals(-120f, PcmAudio.dbFromAmplitude(1e-9f), 0f)
        assertEquals(0f, PcmAudio.dbFromAmplitude(4f), 0f)
    }

    @Test
    fun invalidWindows_throw() {
        assertThrows(IllegalArgumentException::class.java) {
            PcmAudio.int16ToFloat(shortArrayOf(1, 2), offset = 2, count = 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            PcmAudio.rms(floatArrayOf(1f), offset = 0, count = 2)
        }
    }
}
