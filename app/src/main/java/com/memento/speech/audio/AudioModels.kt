package com.memento.speech.audio

/** Public state of [AudioRecorder]. */
sealed interface AudioRecorderState {
    /** Ready to start, or cleanly stopped. */
    data object Idle : AudioRecorderState

    /** AudioRecord is running and chunks are being delivered. */
    data object Recording : AudioRecorderState

    /** Capture failed or was refused; the recorder has already released its input. */
    data class Error(val error: AudioRecorderError, val message: String? = null) : AudioRecorderState

    /** Terminal state after [AudioRecorder.release]. */
    data object Released : AudioRecorderState
}

enum class AudioRecorderError {
    PERMISSION_DENIED,
    ALREADY_RUNNING,
    INITIALIZATION_FAILED,
    READ_FAILED,
    RECORDING_ERROR,
    RELEASED,
}

class AudioRecorderException(
    val error: AudioRecorderError,
    message: String? = null,
    cause: Throwable? = null,
) : Exception(message, cause) {
    override fun toString(): String = "AudioRecorderException(error=$error, message=${message ?: ""})"
}

/**
 * One captured chunk of normalized mono PCM. [rms] and [peak] are in [0, 1]; [rmsDb] is dBFS in
 * [-120, 0]. Arrays are compared by content so the model behaves like a value type.
 */
data class AudioChunk(
    val sequence: Long,
    val samples: FloatArray,
    val sampleRateHz: Int,
    val rms: Float,
    val peak: Float,
    val rmsDb: Float,
    val capturedAtNanos: Long = System.nanoTime(),
) {
    val sampleCount: Int get() = samples.size

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioChunk) return false
        return sequence == other.sequence &&
            samples.contentEquals(other.samples) &&
            sampleRateHz == other.sampleRateHz &&
            rms == other.rms &&
            peak == other.peak &&
            rmsDb == other.rmsDb &&
            capturedAtNanos == other.capturedAtNanos
    }

    override fun hashCode(): Int {
        var result = sequence.hashCode()
        result = 31 * result + samples.contentHashCode()
        result = 31 * result + sampleRateHz
        result = 31 * result + rms.hashCode()
        result = 31 * result + peak.hashCode()
        result = 31 * result + rmsDb.hashCode()
        result = 31 * result + capturedAtNanos.hashCode()
        return result
    }
}
