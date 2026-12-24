package com.memento.speech.engine

import com.memento.speech.decoder.DecodedToken
import com.memento.speech.decoder.SenseVoiceDecoder

/**
 * A window decoded by SenseVoice with token times converted to absolute session time (seconds).
 * The first token starts at/after [windowStartSec]; [windowEndSec] is the end of the window.
 */
data class TranscriptWindow(
    val windowStartSec: Double,
    val windowEndSec: Double,
    val tokens: List<DecodedToken>,
    val detectedLanguage: String? = null,
)

/**
 * Builds a stable transcript from overlapping, non-incremental SenseVoice windows.
 *
 * SenseVoice CTC is not a native streaming decoder: every window returns a fresh transcript for
 * its trailing audio. Commit rule:
 *  - tokens of a previous window are committed only once the window is sliding and they are at
 *    least `rightContextGuardSec` before that window's end;
 *  - committed tokens are never rewritten; the per-window partial is the suffix of the latest
 *    window after the last committed cutoff.
 *
 * Because windows overlap, the same audio is transcribed several times. The commit cutoff moves
 * monotonically by one stride, so each time region is appended exactly once (except for rare
 * boundary rounding at the cutoff, which the tests cover with timestamped fixtures).
 */
class SenseVoiceTranscriptAssembler(
    private val decoder: SenseVoiceDecoder,
    private val config: AsrEngineConfig,
) {
    private val committed = ArrayList<DecodedToken>()
    private var committedUntilSec = INITIAL_CUTOFF
    private var previousWindow: TranscriptWindow? = null
    private var settledLanguage: String? = null

    fun reset() {
        committed.clear()
        settledLanguage = null
        committedUntilSec = INITIAL_CUTOFF
        previousWindow = null
    }

    /** A full quiet stride followed the last decode. Preserve its tail exactly once. */
    fun settlePause(): RecognitionResult? {
        val previous = previousWindow ?: return null
        commitRange(previous, previous.windowEndSec)
        settledLanguage = previous.detectedLanguage
        previousWindow = null
        return RecognitionResult(
            confirmedText = decoder.render(committed),
            detectedLanguage = previous.detectedLanguage,
        )
    }

    fun currentConfirmedText(): String = decoder.render(committed)

    /**
     * Consumes the next window (windows must arrive in increasing end-time order) and returns the
     * current confirmed/partial result.
     */
    fun accept(window: TranscriptWindow): RecognitionResult {
        val previous = previousWindow
        if (previous != null && window.windowEndSec > config.windowDurationSec) {
            // Sliding phase: commit the stable part of the previous window.
            commitRange(previous, previous.windowEndSec - config.rightContextGuardSec)
        }
        previousWindow = window
        val partial = window.tokens.filter { it.startSec > committedUntilSec }
        val raw = decoder.render(partial)
        // Keep the original window, cutoff and partial for all transcript consumers.
        val anchor = committed.lastOrNull()
        val preview = if (config.alignPreview && previous != null && anchor != null && raw.isNotEmpty()) {
            val base = window.tokens.size - partial.size
            PreviewBoundary.suffix(decoder, anchor, previous, window.tokens, base, committedUntilSec, raw)
        } else null
        return RecognitionResult(
            confirmedText = decoder.render(committed),
            partialText = raw,
            alignedPreview = preview,
            isFinal = false,
            detectedLanguage = window.detectedLanguage,
        )
    }

    /**
     * Finishes the session. [finalWindow] is a newly decoded window ending at the session end,
     * or null when the last regular window already ended at the session end. When it is new, any
     * gap between the committed cutoff and the final window start is filled from the previous
     * window before the final window's remaining tokens are appended. Afterwards the assembler is
     * reset for the next session.
     */
    fun finish(finalWindow: TranscriptWindow?): RecognitionResult {
        val previous = previousWindow
        val language = finalWindow?.detectedLanguage ?: previous?.detectedLanguage ?: settledLanguage
        if (finalWindow != null && finalWindow !== previous) {
            if (previous != null && finalWindow.windowStartSec > committedUntilSec) {
                commitRange(previous, minOf(finalWindow.windowStartSec, previous.windowEndSec))
            }
            commitRange(finalWindow, finalWindow.windowEndSec)
        } else if (previous != null) {
            commitRange(previous, previous.windowEndSec)
        }
        val result = RecognitionResult(
            confirmedText = decoder.render(committed),
            partialText = "",
            isFinal = true,
            detectedLanguage = language,
        )
        reset()
        return result
    }

    private fun commitRange(window: TranscriptWindow, cutoffSec: Double) {
        val cutoff = minOf(cutoffSec, window.windowEndSec)
        if (cutoff <= committedUntilSec) return
        val candidates = window.tokens.filter {
            it.startSec > committedUntilSec && it.startSec <= cutoff
        }
        if (candidates.isEmpty()) {
            committedUntilSec = cutoff
            return
        }
        // SenseVoice re-decodes overlapping audio; the same boundary token can be timed slightly
        // differently in the next window and land just after the commit cutoff. Without this
        // check it would be appended twice (observed as "金金属", "利利用"). Drop leading
        // candidates that repeat the committed tail within a small timing tolerance.
        var firstNew = 0
        while (firstNew < candidates.size) {
            val candidate = candidates[firstNew]
            val lastCommitted = committed.lastOrNull() ?: break
            if (candidate.text == lastCommitted.text &&
                candidate.startSec - lastCommitted.endSec <= BOUNDARY_DUPLICATE_TOLERANCE_SEC
            ) {
                firstNew++
            } else {
                break
            }
        }
        for (index in firstNew until candidates.size) {
            committed.add(candidates[index])
        }
        committedUntilSec = cutoff
    }

    private companion object {
        /** Initial cutoff is below zero so a token at absolute time 0 is not lost. */
        const val INITIAL_CUTOFF = -1.0

        /** Max timing drift for a boundary token re-emitted by the next window. */
        const val BOUNDARY_DUPLICATE_TOLERANCE_SEC = 0.2
    }
}
