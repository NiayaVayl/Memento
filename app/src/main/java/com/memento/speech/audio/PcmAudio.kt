package com.memento.speech.audio

import kotlin.math.log10
import kotlin.math.sqrt

/** Pure PCM16 → normalized Float32 conversion and level calculations (no Android dependencies). */
object PcmAudio {
    /** 16-bit PCM is symmetric around 0 but the negative side has one extra step. */
    const val PCM16_FULL_SCALE: Float = 32_768f
    const val MIN_AMPLITUDE: Float = 1e-6f
    const val MIN_DBFS: Float = -120f

    /**
     * Converts signed 16-bit PCM into [-1, 1] floats. -32768 maps to -1.0; 32767 maps to
     * 0.9999695. [offset] and [count] describe a window in [samples].
     */
    fun int16ToFloat(
        samples: ShortArray,
        offset: Int = 0,
        count: Int = samples.size - offset,
    ): FloatArray {
        require(offset >= 0 && count >= 0 && offset <= samples.size - count) {
            "invalid PCM window: offset=$offset count=$count size=${samples.size}"
        }
        return FloatArray(count) { index ->
            samples[offset + index].toFloat() / PCM16_FULL_SCALE
        }
    }

    /** Root-mean-square amplitude in the same [-1, 1] domain (0 for an empty window). */
    fun rms(
        samples: FloatArray,
        offset: Int = 0,
        count: Int = samples.size - offset,
    ): Float {
        requireWindow(samples, offset, count)
        if (count == 0) return 0f
        var sumSquares = 0.0
        for (index in offset until offset + count) {
            val value = samples[index].toDouble()
            sumSquares += value * value
        }
        return sqrt(sumSquares / count).toFloat()
    }

    /** Largest absolute sample in the window (0 for an empty window). */
    fun peak(
        samples: FloatArray,
        offset: Int = 0,
        count: Int = samples.size - offset,
    ): Float {
        requireWindow(samples, offset, count)
        var peak = 0f
        for (index in offset until offset + count) {
            val magnitude = kotlin.math.abs(samples[index])
            if (magnitude > peak) peak = magnitude
        }
        return peak
    }

    /**
     * Converts an amplitude (RMS or peak) to dBFS. Silence is floored at -120 dBFS and values
     * above full scale are clamped to 0 dBFS. UI code can use this for waveform/level meters.
     */
    fun dbFromAmplitude(amplitude: Float): Float {
        if (amplitude <= MIN_AMPLITUDE) return MIN_DBFS
        return (20.0 * log10(amplitude.toDouble())).toFloat().coerceIn(MIN_DBFS, 0f)
    }

    private fun requireWindow(samples: FloatArray, offset: Int, count: Int) {
        require(offset >= 0 && count >= 0 && offset <= samples.size - count) {
            "invalid float window: offset=$offset count=$count size=${samples.size}"
        }
    }
}
