package com.memento.speech.engine

import com.memento.speech.decoder.DecodedToken
import com.memento.speech.decoder.SenseVoiceDecoder
import kotlin.math.abs

/** Read-only alignment of two adjacent windows. A null result requests the original preview. */
internal object PreviewBoundary {
    // Allow 1 ms for fractional timestamps around the 60 ms frame grid.
    private const val FRAME_TOLERANCE = SenseVoiceDecoder.FRAME_DURATION_SEC + 0.001
    private const val MAX_DRIFT = 2 * SenseVoiceDecoder.FRAME_DURATION_SEC + 0.001

    fun suffix(
        decoder: SenseVoiceDecoder,
        anchor: DecodedToken,
        previous: TranscriptWindow,
        now: List<DecodedToken>,
        base: Int,
        cutoff: Double,
        partial: String,
    ): String? {
        val first = now.getOrNull(base) ?: return null
        // A token without a SentencePiece word break can continue an abbreviation
        // or number. Require agreement on the preceding piece before joining it.
        if (base > 0 && match(anchor, now[base - 1]) &&
            anchor.text.lastOrNull()?.isAsciiWord() == true && first.text.firstOrNull()?.isAsciiWord() == true
        ) return partial

        val old = previous.tokens
        val left = old.indexOfLast { it.startSec <= cutoff }
        val split = seam(anchor, old, left, now, base, cutoff) ?: return null
        if (split == base) return null
        return decoder.render(now.subList(split, now.size))
    }

    // Match the last confirmed emission in both windows. Limit corrections to a
    // single Han character within two CTC frames of the nominal splice.
    fun seam(
        anchor: DecodedToken,
        old: List<DecodedToken>,
        left: Int,
        now: List<DecodedToken>,
        base: Int,
        cutoff: Double,
    ): Int? {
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
                if (!han(moved) || abs(moved.startSec - cutoff) > MAX_DRIFT) continue
            }
            // Recover only an emission supported on both timelines. A token seen
            // in just one decode may be an insertion. If the ID differs, require
            // the same time slot AND a matching next token beyond it.
            if (split < base && !after) {
                val other = old.getOrNull(left + 1) ?: continue
                if (!han(other) || abs(other.startSec - now[split].startSec) > FRAME_TOLERANCE) continue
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

    fun match(a: DecodedToken, b: DecodedToken) =
        a.id == b.id && abs(a.startSec - b.startSec) <= MAX_DRIFT

    private fun han(token: DecodedToken): Boolean {
        val ch = token.text.removePrefix("▁").singleOrNull() ?: return false
        return ch in '一'..'鿿' && ch !in "零一二三四五六七八九十百千万亿两点"
    }
}
