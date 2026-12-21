package com.memento.speech.preprocessing

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin

/**
 * Pure Kotlin port of the Phase 1 reference front end (`kaldi_native_fbank` 1.24.0), configured
 * exactly like `benchmarks/sensevoice_tflite.py`: 16 kHz, 25/10 ms, Hamming window, 80 mel bins,
 * 20 Hz–8 kHz, dither 0, snip_edges, pre-emphasis 0.97, DC removal, power spectrum, natural-log
 * fbank with a `max(value, FLT_EPSILON)` floor.
 *
 * The installed kaldi-native-fbank 1.24.0 keeps `is_librosa = false`, so its Slaney-related
 * option fields are not used: the Phase 1 reference actually uses Kaldi's classic mel scale
 * `1127 * ln(1 + f / 700)`, triangular filters without area normalisation, and FFT bins
 * 0..255. This class reproduces that effective configuration.
 *
 * Input samples are normalised floats in [-1, 1] (the AudioRecorder representation); samples are
 * multiplied by 32768 before framing, mirroring the official SenseVoice front end.
 */
class KaldiFbank {
    private val hammingWindow = FloatArray(FRAME_LENGTH) { index ->
        (0.54 - 0.46 * cos(TWO_PI * index / (FRAME_LENGTH - 1))).toFloat()
    }
    private val melFilters: Array<MelFilter> = buildMelFilters()
    private val fft = Radix2Fft(FFT_SIZE)
    private val frame = FloatArray(FRAME_LENGTH)
    private val fftOutput = DoubleArray(FFT_SIZE * 2)
    private val power = DoubleArray(FFT_SIZE / 2 + 1)

    /**
     * Extracts log-mel features from the [count] samples starting at [offset] in [samples].
     *
     * Returns a flattened row-major float array (frames × 80) plus the frame count. Fewer than
     * 25 ms of audio yields zero frames.
     */
    fun compute(samples: FloatArray, count: Int = samples.size, offset: Int = 0): FbankFeatures {
        require(offset >= 0 && count >= 0 && offset <= samples.size - count) {
            "offset=$offset count=$count outside ${samples.size}"
        }
        val frames = if (count < FRAME_LENGTH) 0 else 1 + (count - FRAME_LENGTH) / FRAME_SHIFT
        if (frames == 0) return FbankFeatures(FloatArray(0), 0)

        val allFrames = FloatArray(frames * NUM_MEL_BINS)
        for (frameIndex in 0 until frames) {
            extractFrame(samples, offset + frameIndex * FRAME_SHIFT)
            fft.forwardReal(fftOutput, frame)
            computePower(fftOutput, power)
            applyMelFilters(power, allFrames, frameIndex * NUM_MEL_BINS)
        }
        return FbankFeatures(allFrames, frames)
    }

    private fun extractFrame(source: FloatArray, start: Int) {
        var sum = 0f
        for (i in 0 until FRAME_LENGTH) {
            val value = source[start + i] * PCM16_SCALE
            frame[i] = value
            sum += value
        }
        // RemoveDcOffset (float accumulation, matching the reference C++ implementation).
        val mean = sum / FRAME_LENGTH
        for (i in 0 until FRAME_LENGTH) {
            frame[i] -= mean
        }
        // Preemphasize (in-place from the end, then the first sample).
        for (i in FRAME_LENGTH - 1 downTo 1) {
            frame[i] -= PREEMPHASIS * frame[i - 1]
        }
        frame[0] -= PREEMPHASIS * frame[0]
        // Hamming window.
        for (i in 0 until FRAME_LENGTH) {
            frame[i] *= hammingWindow[i]
        }
    }

    private fun computePower(complexFft: DoubleArray, out: DoubleArray) {
        for (bin in 0 until FFT_SIZE / 2 + 1) {
            val real = complexFft[bin * 2]
            val imaginary = complexFft[bin * 2 + 1]
            out[bin] = real * real + imaginary * imaginary
        }
    }

    private fun applyMelFilters(spectrum: DoubleArray, target: FloatArray, offset: Int) {
        for (melBin in 0 until NUM_MEL_BINS) {
            val filter = melFilters[melBin]
            var energy = 0.0
            for (k in filter.weights.indices) {
                energy += filter.weights[k] * spectrum[filter.start + k]
            }
            target[offset + melBin] = ln(max(energy, LOG_FLOOR)).toFloat()
        }
    }

    private data class MelFilter(val start: Int, val weights: DoubleArray)

    private fun buildMelFilters(): Array<MelFilter> {
        val nyquist = SAMPLE_RATE / 2.0
        val lowFreq = LOW_FREQ.toDouble()
        val highFreq = if (HIGH_FREQ > 0f) HIGH_FREQ.toDouble() else nyquist
        val lowMel = melScale(lowFreq)
        val highMel = melScale(highFreq)
        val melDelta = (highMel - lowMel) / (NUM_MEL_BINS + 1)
        val fftBinWidth = SAMPLE_RATE.toDouble() / FFT_SIZE
        val numFftBins = FFT_SIZE / 2 // FFT bins 0 .. 255 (Kaldi excludes Nyquist here)

        return Array(NUM_MEL_BINS) { bin ->
            val leftMel = lowMel + bin * melDelta
            val centerMel = lowMel + (bin + 1) * melDelta
            val rightMel = lowMel + (bin + 2) * melDelta
            var first = -1
            var last = -1
            val row = DoubleArray(numFftBins)
            for (fftBin in 0 until numFftBins) {
                val freq = fftBinWidth * fftBin.toDouble()
                val mel = melScale(freq)
                if (mel > leftMel && mel < rightMel) {
                    row[fftBin] = if (mel <= centerMel) {
                        (mel - leftMel) / (centerMel - leftMel)
                    } else {
                        (rightMel - mel) / (rightMel - centerMel)
                    }
                    if (first == -1) first = fftBin
                    last = fftBin
                }
            }
            if (first == -1 || last < first) {
                MelFilter(0, DoubleArray(0))
            } else {
                MelFilter(first, row.copyOfRange(first, last + 1))
            }
        }
    }

    private class Radix2Fft(private val size: Int) {
        private val bitReversed = IntArray(size)
        private val cosTable = DoubleArray(size / 2)
        private val sinTable = DoubleArray(size / 2)

        init {
            require(size > 0 && size and (size - 1) == 0) { "FFT size must be a power of two" }
            var bits = 0
            while ((1 shl bits) < size) bits++
            for (i in 0 until size) {
                var reversed = 0
                for (b in 0 until bits) {
                    if (i and (1 shl b) != 0) reversed = reversed or (1 shl (bits - 1 - b))
                }
                bitReversed[i] = reversed
            }
            for (i in 0 until size / 2) {
                val angle = -2.0 * PI * i / size
                cosTable[i] = cos(angle)
                sinTable[i] = sin(angle)
            }
        }

        /**
         * Real FFT. [timeSamples] is zero-padded into a complex vector; [output] receives the
         * interleaved complex spectrum [real0, imag0, real1, imag1, ...].
         */
        fun forwardReal(output: DoubleArray, timeSamples: FloatArray) {
            val real = DoubleArray(size)
            val imag = DoubleArray(size)
            for (i in timeSamples.indices) real[i] = timeSamples[i].toDouble()
            for (i in 0 until size) {
                val j = bitReversed[i]
                if (j > i) {
                    val tr = real[i]; real[i] = real[j]; real[j] = tr
                    val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
                }
            }
            var length = 2
            while (length <= size) {
                val half = length / 2
                val step = size / length
                var start = 0
                while (start < size) {
                    for (k in 0 until half) {
                        val tableIndex = k * step
                        val wr = cosTable[tableIndex]
                        val wi = sinTable[tableIndex]
                        val even = start + k
                        val odd = even + half
                        val oddReal = real[odd] * wr - imag[odd] * wi
                        val oddImag = real[odd] * wi + imag[odd] * wr
                        real[odd] = real[even] - oddReal
                        imag[odd] = imag[even] - oddImag
                        real[even] += oddReal
                        imag[even] += oddImag
                    }
                    start += length
                }
                length = length shl 1
            }
            for (i in 0 until size) {
                output[i * 2] = real[i]
                output[i * 2 + 1] = imag[i]
            }
        }
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        const val FRAME_LENGTH_MS = 25
        const val FRAME_SHIFT_MS = 10
        const val FRAME_LENGTH = SAMPLE_RATE * FRAME_LENGTH_MS / 1_000 // 400
        const val FRAME_SHIFT = SAMPLE_RATE * FRAME_SHIFT_MS / 1_000 // 160
        const val FFT_SIZE = 512 // next power of two >= FRAME_LENGTH
        const val NUM_MEL_BINS = 80
        const val LFR_M = 7
        const val LFR_N = 6

        private const val LOW_FREQ = 20f
        private const val HIGH_FREQ = 0f
        private const val PREEMPHASIS = 0.97f
        private const val PCM16_SCALE = 32768f
        private const val LOG_FLOOR = 1.1920929e-7 // std::numeric_limits<float>::epsilon()
        private const val TWO_PI = 2.0 * PI

        /** Kaldi's classic HTK mel scale (used because is_librosa defaults to false). */
        internal fun melScale(freq: Double): Double = 1127.0 * ln(1.0 + freq / 700.0)

        internal fun inverseMelScale(mel: Double): Double = 700.0 * (exp(mel / 1127.0) - 1.0)
    }
}

/** Flattened row-major log-mel features. */
data class FbankFeatures(
    val values: FloatArray,
    val frames: Int,
) {
    override fun equals(other: Any?): Boolean =
        other is FbankFeatures && frames == other.frames && values.contentEquals(other.values)

    override fun hashCode(): Int = 31 * frames + values.contentHashCode()
}
