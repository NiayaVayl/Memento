package com.memento.performance

import com.memento.speech.decoder.DecodedToken
import com.memento.speech.decoder.SenseVoiceDecoder
import com.memento.speech.engine.AsrEngineConfig
import com.memento.speech.engine.RecognitionResult
import com.memento.speech.engine.TranscriptWindow
import kotlin.math.abs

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
        val aligned = if (old == null) null else seam(old.tokens, left, tokens, base)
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
                (base == 0 || !match(stable.last(), tokens[base - 1])) ->
                RecognitionResult(confirmed, decoder.render(tail)).text
            else -> decoder.render(stable + tail)
        }
        return Display(confirmed, joined, final)
    }

    // Match the last confirmed emission in both windows. Limit corrections to a
    // single Han character within two CTC frames of the nominal splice.
    private fun seam(old: List<DecodedToken>, left: Int, now: List<DecodedToken>, base: Int): Int? {
        val anchor = stable.lastOrNull() ?: return null
        if (left < 0 || !match(old[left], anchor) || !han(anchor)) return null
        var selected: Int? = null
        for (i in maxOf(0, base - 2)..minOf(now.lastIndex, base)) {
            if (!match(anchor, now[i])) continue
            val before = left > 0 && i > 0 && match(old[left - 1], now[i - 1])
            val after = left < old.lastIndex && i < now.lastIndex && match(old[left + 1], now[i + 1])
            if (!before && !after) continue
            val split = i + 1
            if (split != base) {
                val moved = now[minOf(base, split)]
                if (!han(moved) || abs(moved.startSec - cutoff) > 0.121) continue
            }
            // Recover only an emission supported on both timelines. A token seen
            // in just one decode may be an insertion. If the ID differs, require
            // the same time slot AND a matching next token beyond it.
            if (split < base && !after) {
                val other = old.getOrNull(left + 1) ?: continue
                if (!han(other) || abs(other.startSec - now[split].startSec) > 0.061) continue
                val a = old.getOrNull(left + 2) ?: continue
                val b = now.getOrNull(split + 1) ?: continue
                if (!match(a, b) || match(other, b)) continue
            }
            // A genuine second copy needs separate, matching emissions on both sides.
            if (now.getOrNull(split)?.id == anchor.id && !after) continue
            if (split > base && old.getOrNull(left + 1)?.id == anchor.id && !after) continue
            if (selected != null) return null
            selected = split
        }
        return selected
    }

    private fun Char.isAsciiWord() = code < 128 && isLetterOrDigit()

    private fun match(a: DecodedToken, b: DecodedToken) =
        a.id == b.id && abs(a.startSec - b.startSec) <= 0.121

    private fun han(token: DecodedToken): Boolean {
        val ch = token.text.removePrefix("▁").singleOrNull() ?: return false
        return ch in '一'..'鿿' && ch !in "零一二三四五六七八九十百千万亿两点"
    }
}
