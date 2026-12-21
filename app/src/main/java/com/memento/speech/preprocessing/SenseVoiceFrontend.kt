package com.memento.speech.preprocessing

/**
 * The 560-dimensional CMVN shift/scale from SenseVoice's `cmvn.json`. Kept as a plain value
 * class so the frontend is usable from JVM tests without Android JSON classes.
 */
data class CmvnData(
    val shift: FloatArray,
    val scale: FloatArray,
) {
    init {
        require(shift.size == DIM) { "cmvn shift must have $DIM values, got ${shift.size}" }
        require(scale.size == DIM) { "cmvn scale must have $DIM values, got ${scale.size}" }
    }

    override fun equals(other: Any?): Boolean =
        other is CmvnData && shift.contentEquals(other.shift) && scale.contentEquals(other.scale)

    override fun hashCode(): Int = 31 * shift.contentHashCode() + scale.contentHashCode()

    companion object {
        const val DIM = KaldiFbank.NUM_MEL_BINS * KaldiFbank.LFR_M // 560
    }
}

/** Minimal parser for SenseVoice's `cmvn.json` (two arrays of 560 numbers). */
object CmvnJsonParser {
    private val arrayPattern = Regex("\"(shift|scale)\"\\s*:\\s*\\[([^\\]]*)]")

    fun parse(text: String): CmvnData {
        val arrays = mutableMapOf<String, FloatArray>()
        for (match in arrayPattern.findAll(text)) {
            val key = match.groupValues[1]
            val body = match.groupValues[2].trim()
            require(body.isNotEmpty()) { "empty cmvn array for $key" }
            arrays[key] = body.split(',').map { it.trim().toFloat() }.toFloatArray()
        }
        val shift = arrays["shift"] ?: error("cmvn.json is missing shift")
        val scale = arrays["scale"] ?: error("cmvn.json is missing scale")
        return CmvnData(shift, scale)
    }
}

/** Flattened LFR+CMVN features: row-major [frameCount, 560]. */
data class SenseVoiceFeatures(
    val values: FloatArray,
    val frameCount: Int,
    val fbankFrameCount: Int,
) {
    init {
        require(values.size == frameCount * CmvnData.DIM) {
            "feature size ${values.size} does not match $frameCount x ${CmvnData.DIM}"
        }
    }

    override fun equals(other: Any?): Boolean =
        other is SenseVoiceFeatures &&
            frameCount == other.frameCount &&
            fbankFrameCount == other.fbankFrameCount &&
            values.contentEquals(other.values)

    override fun hashCode(): Int =
        31 * (31 * frameCount + fbankFrameCount) + values.contentHashCode()
}

/**
 * SenseVoice front end: fbank -> LFR(7,6) -> CMVN. Mirrors the reference implementation in
 * `benchmarks/sensevoice_tflite.py` and the official `utils/frontend.py`.
 */
class SenseVoiceFrontend(
    private val cmvn: CmvnData,
    private val fbank: KaldiFbank = KaldiFbank(),
) {
    fun extractFbank(samples: FloatArray, count: Int = samples.size): FbankFeatures =
        fbank.compute(samples, count)

    /**
     * Extracts LFR+CMVN features for the [count] samples starting at [offset]. Audio too short for one 25 ms
     * fbank frame returns zero frames instead of throwing; the engine treats that as silence/
     * too-short input.
     */
    fun extract(samples: FloatArray, count: Int = samples.size, offset: Int = 0): SenseVoiceFeatures {
        val fbankFeatures = fbank.compute(samples, count, offset)
        if (fbankFeatures.frames == 0) {
            return SenseVoiceFeatures(FloatArray(0), 0, 0)
        }
        val lfr = applyLfr(fbankFeatures.values, fbankFeatures.frames)
        val lfrFrames = lfr.size / CmvnData.DIM
        val shift = cmvn.shift
        val scale = cmvn.scale
        var index = 0
        for (frame in 0 until lfrFrames) {
            for (dim in 0 until CmvnData.DIM) {
                lfr[index] = (lfr[index] + shift[dim]) * scale[dim]
                index++
            }
        }
        return SenseVoiceFeatures(lfr, lfrFrames, fbankFeatures.frames)
    }

    /**
     * LFR splicing with m=7, n=6:
     *  - three copies of the first fbank frame are prepended,
     *  - windows start every 6 frames and contain 7 frames (560 dims),
     *  - the final window is padded by repeating the last real fbank frame.
     */
    private fun applyLfr(fbankValues: FloatArray, frames: Int): FloatArray {
        val leftPadding = (KaldiFbank.LFR_M - 1) / 2 // 3
        val paddedFrames = frames + leftPadding
        val outputFrames = (frames + KaldiFbank.LFR_N - 1) / KaldiFbank.LFR_N
        val out = FloatArray(outputFrames * CmvnData.DIM)
        var outIndex = 0
        for (i in 0 until outputFrames) {
            for (frameInWindow in 0 until KaldiFbank.LFR_M) {
                val paddedIndex = i * KaldiFbank.LFR_N + frameInWindow
                val sourceFrame = when {
                    paddedIndex < leftPadding -> 0
                    paddedIndex < paddedFrames -> paddedIndex - leftPadding
                    else -> frames - 1
                }
                val sourceBase = sourceFrame * KaldiFbank.NUM_MEL_BINS
                for (dim in 0 until KaldiFbank.NUM_MEL_BINS) {
                    out[outIndex++] = fbankValues[sourceBase + dim]
                }
            }
        }
        return out
    }
}
