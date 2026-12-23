package com.memento.speech.engine

import com.memento.speech.audio.PcmAudio

/** One 32 ms mono frame at 16 kHz. Instances carry context across frames, never across sessions. */
interface VoiceDetector : AutoCloseable {
    fun probability(frame: FloatArray): Float
    fun reset()
    override fun close() {}
}

/** Consume only new PCM, never the overlap of adjacent ASR windows. */
internal class SpeechGate(private var detector: VoiceDetector?) : AutoCloseable {
    private val frame = FloatArray(FRAME_SIZE)
    private var filled = 0
    private var previousHigh = false
    private var speaking = false
    private var lastVoiceEnd = 0L
    private var analyzedUntil = 0L
    private var voicedFrames = 0
    // Don't preview the first few frames of a soft attack or a brief isolated sound.
    val canPreview: Boolean get() = voicedFrames >= 6
    var speechDetected = false
        private set

    fun reset() {
        detector?.reset()
        filled = 0
        previousHigh = false
        speaking = false
        lastVoiceEnd = 0L
        analyzedUntil = 0L
        voicedFrames = 0
        speechDetected = false
    }

    fun needsDecode(samples: FloatArray, offset: Int, count: Int, start: Long, final: Boolean): Boolean {
        // A preview may have consumed the beginning of this stride. Never feed those
        // samples to the recurrent detector again, even when stopping at the preview.
        var read = (analyzedUntil - start).toInt()
        check(read in 0..count)
        while (read < count || (final && filled > 0)) {
            val take = minOf(FRAME_SIZE - filled, count - read)
            samples.copyInto(frame, filled, offset + read, offset + read + take)
            filled += take
            read += take
            if (filled == FRAME_SIZE || (final && read == count)) {
                if (filled < FRAME_SIZE) frame.fill(0f, filled)
                val probability = score()
                // Require two consecutive high frames to open, then keep softer syllables.
                val high = probability >= 0.70f
                speaking = if (speaking) probability >= 0.35f else high && previousHigh
                if (speaking) {
                    lastVoiceEnd = start + read
                    voicedFrames++
                }
                previousHigh = high
                filled = 0
            }
        }
        analyzedUntil = start + count
        speechDetected = lastVoiceEnd > start
        // Allow one last decode if the previous tick ended too close to the last syllable.
        return lastVoiceEnd > 0L && lastVoiceEnd + END_CONTEXT > start
    }

    private fun score(): Float {
        detector?.let {
            try {
                return it.probability(frame)
            } catch (_: Exception) {
                // An optional native detector failure must not interrupt recording or WAV writes.
                disableDetector()
            } catch (_: LinkageError) {
                disableDetector()
            }
        }
        // Fallback for builds without the VAD asset. Remove DC before estimating signal power.
        val mean = frame.average().toFloat()
        for (i in frame.indices) frame[i] -= mean
        return if (PcmAudio.rms(frame) >= 0.002f) 1f else 0f
    }

    private fun disableDetector() {
        // Native cleanup may also fail when the runtime is incompatible.
        runCatching { close() }
    }

    override fun close() {
        val old = detector
        detector = null
        old?.close()
    }

    companion object {
        const val FRAME_SIZE = 512
        private const val END_CONTEXT = 16_000L * 320 / 1_000
    }
}
