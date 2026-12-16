package com.memento.speech.inference

/**
 * Contract for the model-specific part of SenseVoice inference. Keeping feature extraction,
 * CTC decoding and transcript assembly outside this interface allows the streaming engine to be
 * unit-tested with scripted model output while production uses [TfliteSenseVoiceModelRunner].
 */
interface SenseVoiceModelRunner : AutoCloseable {
    /**
     * Runs one window through the TFLite model.
     *
     * @param features LFR+CMVN features, row-major [frameCount, 560].
     * @param frameCount true number of LFR frames; the implementation zero-pads to the bucket.
     * @param languageId SenseVoice language query (0 auto, 3 zh, 4 en, ...).
     * @param textnormId 14 with ITN, 15 without ITN.
     * @return raw argmax token ids for all valid output rows: 4 prompt rows + [frameCount].
     */
    fun infer(
        features: FloatArray,
        frameCount: Int,
        languageId: Int,
        textnormId: Int,
    ): IntArray

    override fun close() {}
}

fun interface SenseVoiceModelRunnerFactory {
    fun create(): SenseVoiceModelRunner
}

/** Thrown when the bundled/installed model is missing or cannot be opened at all. */
class ModelUnavailableException(message: String, cause: Throwable? = null) : Exception(message, cause)
