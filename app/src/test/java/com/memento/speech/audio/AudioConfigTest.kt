package com.memento.speech.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AudioConfigTest {
    @Test
    fun defaults_matchValidatedModelInput() {
        val config = AudioConfig.Default
        assertEquals(16_000, config.sampleRateHz)
        assertEquals(1, config.channels)
        assertEquals(AudioSource.MIC, config.source)
        assertEquals(320, config.chunkSizeSamples)
        assertEquals(80_000, config.ringBufferCapacitySamples)
    }

    @Test
    fun customGeometry_isDerivedFromDurations() {
        val config = AudioConfig(chunkDurationMs = 100, bufferDurationMs = 3_700)
        assertEquals(1_600, config.chunkSizeSamples)
        assertEquals(59_200, config.ringBufferCapacitySamples)
    }

    @Test
    fun stereo_isRejected() {
        assertThrows(IllegalArgumentException::class.java) { AudioConfig(channels = 2) }
    }

    @Test
    fun fractionalSampleDurations_areRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            AudioConfig(sampleRateHz = 16_001, chunkDurationMs = 20)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AudioConfig(sampleRateHz = 16_000, chunkDurationMs = 0)
        }
    }

    @Test
    fun bufferShorterThanChunk_isRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            AudioConfig(chunkDurationMs = 100, bufferDurationMs = 50)
        }
    }
}
