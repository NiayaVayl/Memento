package com.memento.speech.engine

import com.memento.speech.decoder.DecodedToken
import com.memento.speech.decoder.SenseVoiceDecoder
import com.memento.speech.decoder.SenseVoiceTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SenseVoiceTranscriptAssemblerTest {
    private val tokens = SenseVoiceTokens(
        mapOf(
            1 to "▁你", 2 to "▁好", 3 to "▁世", 4 to "▁界", 5 to "▁hello", 6 to "▁world",
            7 to "识", 8 to "别", 9 to "率",
        ),
    )
    private val decoder = SenseVoiceDecoder(tokens)
    private val config = AsrEngineConfig()
    private val assembler = SenseVoiceTranscriptAssembler(decoder, config)

    private fun token(id: Int, startSec: Double): DecodedToken =
        DecodedToken(id, tokens.token(id)!!, startSec, startSec + 0.06)

    private fun window(
        startSec: Double,
        endSec: Double,
        vararg tokens: DecodedToken,
    ): TranscriptWindow = TranscriptWindow(startSec, endSec, tokens.toList())

    @Test
    fun growingWindows_doNotCommitEarly_andFinalUsesFullWindow() {
        val first = assembler.accept(window(0.0, 1.0, token(1, 0.2)))
        assertFalse(first.isFinal)
        assertEquals("", first.confirmedText)
        assertEquals("你", first.partialText)

        val second = assembler.accept(window(0.0, 2.0, token(1, 0.2), token(2, 1.2)))
        assertEquals("", second.confirmedText)
        assertEquals("你好", second.partialText)

        val third = assembler.accept(window(0.0, 3.0, token(1, 0.2), token(2, 1.2), token(3, 2.2)))
        assertEquals("", third.confirmedText)
        assertEquals("你好世", third.partialText)

        val final = assembler.finish(window(0.0, 3.4, token(1, 0.2), token(2, 1.2), token(3, 2.2)))
        assertTrue(final.isFinal)
        assertEquals("你好世", final.confirmedText)
        assertEquals("", final.partialText)
        assertEquals("你好世", final.text)
    }

    @Test
    fun slidingWindows_commitStablePrefixAndKeepPartialTail() {
        assembler.accept(window(0.0, 3.0, token(1, 0.5), token(2, 1.5), token(3, 2.5)))

        // Tick at 4 s: window slides to [0.3, 4.0]. Previous tokens up to 3.0 - 0.7 = 2.3
        // ("你"@0.5, "好"@1.5) are stable; "世"@2.5 stays partial.
        val tick4 = assembler.accept(
            window(0.3, 4.0, token(1, 0.5), token(2, 1.5), token(3, 2.5), token(4, 3.5)),
        )
        assertEquals("你好", tick4.confirmedText)
        assertEquals("世界", tick4.partialText)
        assertEquals("你好世界", tick4.text)

        // Tick at 5 s: previous window [0.3, 4.0] contributes tokens up to 3.3 ("世"@2.5).
        val tick5 = assembler.accept(
            window(1.3, 5.0, token(2, 1.5), token(3, 2.5), token(4, 3.5), token(5, 4.5)),
        )
        assertEquals("你好世", tick5.confirmedText)
        assertEquals("界hello", tick5.partialText)
        assertEquals("你好世界hello", tick5.text)

        // Final window [1.8, 5.4] overlaps the committed region: only tokens after 3.3 are new.
        val final = assembler.finish(
            window(
                1.8, 5.4,
                token(3, 2.5), token(4, 3.5), token(5, 4.5), token(6, 5.2),
            ),
        )
        assertTrue(final.isFinal)
        assertEquals("你好世界hello world", final.confirmedText)
        assertEquals("", final.partialText)
    }

    @Test
    fun finishWithoutNewWindow_commitsRemainingTokensOfLastWindow() {
        assembler.accept(window(0.0, 3.0, token(1, 0.5), token(2, 1.5), token(3, 2.5)))
        assembler.accept(window(0.3, 4.0, token(1, 0.5), token(2, 1.5), token(3, 2.5), token(4, 3.5)))
        assembler.accept(window(1.3, 5.0, token(2, 1.5), token(3, 2.5), token(4, 3.5), token(5, 4.5)))

        val final = assembler.finish(null)
        assertTrue(final.isFinal)
        assertEquals("你好世界hello", final.confirmedText)
        assertEquals("", final.partialText)
    }

    @Test
    fun finish_fillsGapBeforeFinalWindowStart_fromPreviousWindow() {
        // Audio ends at 4 s but no 4 s sliding tick happened before finish: windows are [0,1],
        // [0,2], [0,3], and the final window is [0.3,4.0]. Tokens before 0.3 must come from the
        // previous [0,3] window, not be lost.
        assembler.accept(window(0.0, 3.0, token(1, 0.1), token(2, 1.5), token(3, 2.5)))
        val final = assembler.finish(
            window(0.3, 4.0, token(2, 1.5), token(3, 2.5), token(4, 3.5)),
        )
        assertEquals("你好世界", final.confirmedText)
        assertEquals("", final.partialText)
    }

    @Test
    fun finish_withNoWindowsReturnsEmptyFinalAndResets() {
        val final = assembler.finish(null)
        assertTrue(final.isFinal)
        assertEquals("", final.confirmedText)
        assertEquals("", final.text)

        // Assembler is reusable after finish; a new session starts with no old tokens.
        val first = assembler.accept(window(0.0, 1.0, token(1, 0.2)))
        assertEquals("", first.confirmedText)
        assertEquals("你", first.partialText)
        val second = assembler.finish(window(0.0, 1.2, token(1, 0.2), token(2, 0.9)))
        assertEquals("你好", second.confirmedText)
    }

    @Test
    fun boundaryDuplicateToken_isDroppedWhenNextWindowReemitsIt() {
        // W2's 世@3.25 is committed at cutoff 3.3 (end 3.31). W3 re-emits 世@3.35 (drift 0.04 s)
        // and W3 is committed at cutoff 4.3 — without dedup the final text would contain "世世".
        assembler.accept(window(0.0, 3.0, token(1, 0.5), token(2, 1.5)))
        assembler.accept(window(0.3, 4.0, token(1, 0.5), token(2, 1.5), token(3, 3.25), token(4, 3.5)))
        assembler.accept(
            window(1.3, 5.0, token(2, 1.5), token(3, 3.35), token(4, 3.5), token(5, 4.5)),
        )
        val tick6 = assembler.accept(
            window(2.3, 6.0, token(3, 3.35), token(4, 3.5), token(5, 4.5), token(6, 5.2)),
        )
        assertEquals("你好世界", tick6.confirmedText)
        assertEquals("hello world", tick6.partialText)
        val final = assembler.finish(null)
        assertEquals("你好世界hello world", final.confirmedText)
        assertEquals("", final.partialText)
    }

    @Test
    fun repeatedWordAcrossCutoff_isPreservedWhenBothWindowsHearItTwice() {
        val words = arrayOf(token(7, 3.04), token(8, 3.22), token(7, 3.40), token(8, 3.58), token(9, 3.76))
        assembler.accept(window(0.3, 4.0, *words))
        val tick = assembler.accept(window(1.3, 5.0, *words))
        assertEquals("识别", tick.confirmedText)
        assertEquals("识别率", tick.partialText)
        assertEquals("识别识别率", assembler.finish(null).text)
    }

    @Test
    fun immediateRepetitionInOneWindow_isPreserved() {
        assembler.accept(window(0.0, 1.0, token(1, 0.24), token(1, 0.36), token(2, 0.54)))
        assertEquals("你你好", assembler.finish(null).text)
    }

    @Test
    fun sameTokenWellPastBoundary_isKept() {
        assembler.accept(window(0.0, 3.0, token(1, 0.5), token(2, 1.5)))
        assembler.accept(window(0.3, 4.0, token(1, 0.5), token(2, 1.5), token(3, 3.25), token(4, 3.5)))
        assembler.accept(
            window(1.3, 5.0, token(2, 1.5), token(3, 4.0), token(4, 4.2), token(5, 4.5)),
        )
        val tick6 = assembler.accept(
            window(2.3, 6.0, token(3, 4.0), token(4, 4.2), token(5, 4.5), token(6, 5.2)),
        )
        // 世@4.0 is 0.69 s after the committed 世 (end 3.31) — beyond the 0.2 s tolerance, so it
        // is treated as new speech rather than a boundary duplicate.
        assertEquals("你好世世界", tick6.confirmedText)
        assertEquals("hello world", tick6.partialText)
        val final = assembler.finish(null)
        assertEquals("你好世世界hello world", final.confirmedText)
    }

    @Test
    fun tokenAtTimeZeroIsNotLost() {
        assembler.accept(window(0.0, 3.0, token(1, 0.0)))
        assembler.accept(window(0.3, 4.0, token(1, 0.0)))
        val final = assembler.finish(null)
        assertEquals("你", final.confirmedText)
    }
}
