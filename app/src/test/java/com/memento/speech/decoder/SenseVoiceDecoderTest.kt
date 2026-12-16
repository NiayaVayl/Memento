package com.memento.speech.decoder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class SenseVoiceDecoderTest {
    private val tokens = SenseVoiceTokens(
        mapOf(
            0 to "<unk>",
            1 to "<s>",
            2 to "</s>",
            3 to "▁你",
            4 to "好",
            5 to "▁hello",
            6 to "▁world",
            7 to "，",
            24884 to "<|zh|>",
            24885 to "<|en|>",
            25001 to "<|NEUTRAL|>",
            24993 to "<|Speech|>",
            25016 to "<|woitn|>",
            9 to "<|SPECIAL_TOKEN_1|>",
        ),
    )
    private val decoder = SenseVoiceDecoder(tokens)

    @Test
    fun decode_collapsesRepeatsDropsBlanksAndSpecialTokens() {
        val raw = intArrayOf(
            24884, 25001, 24993, 25016, // prompt rows
            3, 3, 4, 0, 0, 5, 5, 6, 0, 9, // speech rows
        )
        val window = decoder.decode(raw)
        assertEquals("zh", window.detectedLanguage)
        assertEquals(listOf(3, 4, 5, 6), window.tokens.map { it.id })
        assertEquals(0.0, window.tokens[0].startSec, 1e-9)
        assertEquals(0.12, window.tokens[1].startSec, 1e-9)
        assertEquals(0.30, window.tokens[2].startSec, 1e-9)
        assertEquals(0.42, window.tokens[3].startSec, 1e-9)
        assertEquals(0.06, window.tokens[0].endSec, 1e-9)
        assertEquals("你好hello world", window.text)
    }

    @Test
    fun render_removesCjkSpacingAndTagsButKeepsWordBoundaries() {
        val raw = intArrayOf(
            24884, 25001, 24993, 25016,
            3, 4, 7, 5, 0, 6,
        )
        val window = decoder.decode(raw)
        assertEquals("你好，hello world", window.text)
        assertEquals("zh", window.detectedLanguage)
    }

    @Test
    fun decode_promptOnlyRowsYieldsEmptyText() {
        val window = decoder.decode(intArrayOf(24885, 25001, 24993, 25016))
        assertEquals("", window.text)
        assertEquals("en", window.detectedLanguage)
        assertEquals(0, window.tokens.size)
    }

    @Test
    fun decode_withoutLanguageTagHasNullLanguage() {
        val window = decoder.decode(intArrayOf(0, 25001, 24993, 25016, 3))
        assertNull(window.detectedLanguage)
        assertEquals("你", window.text)
    }

    @Test
    fun malformedInputAndTokensFailFast() {
        assertThrows(IllegalArgumentException::class.java) { decoder.decode(intArrayOf(0, 0, 0)) }
        assertThrows(IllegalArgumentException::class.java) {
            SenseVoiceTokens.parse("missing-id\n")
        }
        val parsed = SenseVoiceTokens.parse("<s> 0\n▁你 3\n")
        assertEquals("<s>", parsed.token(0))
        assertEquals("▁你", parsed.token(3))
        assertEquals(2, parsed.size)
    }

    @Test
    fun render_handlesEmptyTokenList() {
        assertEquals("", decoder.render(emptyList()))
    }
}
