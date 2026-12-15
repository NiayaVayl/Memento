package com.memento.speech.audio

/**
 * Audio capture geometry and buffer sizes. The Phase 1 model validation locks the primary input
 * to 16 kHz mono PCM16; SenseVoice-Small's sliding window needs a few seconds of recent audio,
 * so the default ring buffer keeps five seconds.
 *
 * Pure Kotlin on purpose: the same configuration is used by JVM unit tests and the Android
 * AudioRecord adapter.
 */
data class AudioConfig(
    val sampleRateHz: Int = 16_000,
    val channels: Int = 1,
    val source: AudioSource = AudioSource.MIC,
    val chunkDurationMs: Int = 20,
    val bufferDurationMs: Int = 5_000,
) {
    init {
        require(sampleRateHz > 0) { "sampleRateHz must be positive" }
        require(channels == 1) { "Memento currently supports mono audio only" }
        require(chunkDurationMs > 0) { "chunkDurationMs must be positive" }
        require(bufferDurationMs >= chunkDurationMs) { "bufferDurationMs must be >= chunkDurationMs" }
        require((sampleRateHz.toLong() * chunkDurationMs) % 1_000L == 0L) {
            "sampleRateHz * chunkDurationMs must be a whole number of samples"
        }
        require((sampleRateHz.toLong() * bufferDurationMs) % 1_000L == 0L) {
            "sampleRateHz * bufferDurationMs must be a whole number of samples"
        }
        require(sampleRateHz.toLong() * bufferDurationMs / 1_000L <= Int.MAX_VALUE) {
            "ring buffer is too large"
        }
    }

    val chunkSizeSamples: Int get() = sampleRateHz * chunkDurationMs / 1_000
    val ringBufferCapacitySamples: Int get() = sampleRateHz * bufferDurationMs / 1_000

    companion object {
        val Default: AudioConfig = AudioConfig()
    }
}

enum class AudioSource {
    MIC,
    VOICE_RECOGNITION,
}
