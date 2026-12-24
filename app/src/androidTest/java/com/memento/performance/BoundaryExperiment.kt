package com.memento.performance

import com.memento.speech.decoder.DecodedToken
import com.memento.speech.decoder.SenseVoiceDecoder
import com.memento.speech.engine.AsrEngineConfig
import com.memento.speech.engine.RecognitionResult
import com.memento.speech.engine.TranscriptWindow
import com.memento.speech.engine.PreviewBoundary

/** Test-only. Keep one tentative window and an immutable prefix, never PCM. */
internal class BoundaryExperiment(
    private val decoder: SenseVoiceDecoder,
    private val config: AsrEngineConfig,
) {
    private val stable = mutableListOf<DecodedToken>()
    private var previous: TranscriptWindow? = null
    private var cutoff = -1.0
    private var pending = emptyList<DecodedToken>()

    data class Display(val confirmedText: String, val text: String, val isFinal: Boolean)

    fun step(window: TranscriptWindow?, final: Boolean): Display {
        val old = previous
        // A stop between ticks can re-decode the same seam. The first tentative
        // token can be on the early side of the cutoff after a correction.
        var left = (old?.tokens?.size ?: 0) - pending.size - 1
        if (old != null) {
            val until = when {
                window == null -> old.windowEndSec // quiet tick or stop with no new decode
                final -> minOf(window.windowStartSec, old.windowEndSec)
                window.windowEndSec > config.windowDurationSec -> old.windowEndSec - config.rightContextGuardSec
                else -> cutoff
            }
            if (until > cutoff) {
                val accepted = pending.takeWhile { it.startSec <= until }
                stable.addAll(accepted)
                left += accepted.size
                cutoff = until
            }
        }
        val tokens = window?.tokens.orEmpty()
        val base = tokens.indexOfFirst { it.startSec > cutoff }.let { if (it < 0) tokens.size else it }
        val anchor = stable.lastOrNull()
        val aligned = if (old == null || anchor == null) null else {
            PreviewBoundary.seam(anchor, old.tokens, left, tokens, base, cutoff)
        }
        // Uncertain matches keep the original preview and 200 ms commit guard.
        val tail = tokens.drop(aligned ?: base)
        pending = if (aligned != null) tail else tail.dropWhile { token ->
            val last = stable.lastOrNull()
            last != null && token.text == last.text && token.startSec - last.endSec <= 0.2
        }
        previous = window
        if (final && window != null) stable.addAll(pending.takeWhile { it.startSec <= window.windowEndSec })
        // Joining rendered strings inserts a space even inside ASR or 123. Use the
        // original SentencePiece spacing at a split, including real word breaks.
        val confirmed = decoder.render(stable)
        val joined = when {
            final || tail.isEmpty() -> confirmed
            // Only infer ASCII continuity if both decodes agree on the preceding piece.
            confirmed.lastOrNull()?.isAsciiWord() == true && tail.first().text.firstOrNull()?.isAsciiWord() == true &&
                (base == 0 || !PreviewBoundary.match(stable.last(), tokens[base - 1])) ->
                RecognitionResult(confirmed, decoder.render(tail)).text
            else -> decoder.render(stable + tail)
        }
        return Display(confirmed, joined, final)
    }

    private fun Char.isAsciiWord() = code < 128 && isLetterOrDigit()
}
