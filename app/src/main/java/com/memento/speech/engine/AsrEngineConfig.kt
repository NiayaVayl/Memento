package com.memento.speech.engine

/**
 * Streaming geometry and model prompts for SenseVoice.
 *
 * Phase 1 measured a 3.7 s tail window with a 1 s stride. The 0.7 s right-context guard lets the
 * transcript assembler commit tokens from a window only after they have at least 0.7 s of right
 * context; this delays committed text slightly but avoids committing the unstable right edge.
 * [windowDurationMs] must be greater than [strideDurationMs] + [rightContextGuardMs] so every
 * committed time region is covered by a window (no gaps).
 *
 * [earlyFirstWindowMs] checks for speech this far into each stride until the first decode.
 * Zero disables previews. Preview text never enters the regular or final transcript.
 */
data class AsrEngineConfig(
    val sampleRateHz: Int = 16_000,
    val windowDurationMs: Int = 3_700,
    val strideDurationMs: Int = 1_000,
    val rightContextGuardMs: Int = 700,
    val languageId: Int = LANGUAGE_AUTO,
    val textnormId: Int = TEXTNORM_WITH_ITN,
    val earlyFirstWindowMs: Int = 0,
    /** Only the recording screen opts in. Disabling this keeps the time-only preview. */
    val alignPreview: Boolean = false,
) {
    init {
        require(sampleRateHz == 16_000) { "SenseVoice features require 16 kHz audio" }
        require(windowDurationMs > 0) { "windowDurationMs must be positive" }
        require(strideDurationMs > 0) { "strideDurationMs must be positive" }
        require(rightContextGuardMs >= 0) { "rightContextGuardMs must be non-negative" }
        require(windowDurationMs > strideDurationMs + rightContextGuardMs) {
            "window must exceed stride + right-context guard to avoid transcript gaps"
        }
        require((sampleRateHz.toLong() * windowDurationMs) % 1_000L == 0L)
        require((sampleRateHz.toLong() * strideDurationMs) % 1_000L == 0L)
        require(sampleRateHz.toLong() * windowDurationMs / 1_000L <= Int.MAX_VALUE)
        require(earlyFirstWindowMs >= 0) { "earlyFirstWindowMs must be non-negative" }
        require(earlyFirstWindowMs == 0 || earlyFirstWindowMs < strideDurationMs) {
            "earlyFirstWindowMs must be smaller than strideDurationMs"
        }
        require((sampleRateHz.toLong() * earlyFirstWindowMs) % 1_000L == 0L) {
            "earlyFirstWindowMs must map to a whole number of samples"
        }
    }

    val windowSamples: Int get() = sampleRateHz * windowDurationMs / 1_000
    val strideSamples: Int get() = sampleRateHz * strideDurationMs / 1_000
    val earlyFirstWindowSamples: Int get() = sampleRateHz * earlyFirstWindowMs / 1_000
    val windowDurationSec: Double get() = windowDurationMs / 1_000.0
    val rightContextGuardSec: Double get() = rightContextGuardMs / 1_000.0

    companion object {
        const val SPEECH_PREVIEW_MS = 640
        const val LANGUAGE_AUTO = 0
        const val TEXTNORM_WITH_ITN = 14
        const val TEXTNORM_WITHOUT_ITN = 15
    }
}
