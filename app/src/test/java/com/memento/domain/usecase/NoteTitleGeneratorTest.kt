package com.memento.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test

class NoteTitleGeneratorTest {
    @Test
    fun emptyOrWhitespaceContent_usesDefaultTitle() {
        assertEquals(NoteTitleGenerator.DEFAULT_TITLE, NoteTitleGenerator.fromContent(""))
        assertEquals(NoteTitleGenerator.DEFAULT_TITLE, NoteTitleGenerator.fromContent("   \n\t "))
    }

    @Test
    fun punctuationOnlyContent_usesDefaultTitle() {
        assertEquals(NoteTitleGenerator.DEFAULT_TITLE, NoteTitleGenerator.fromContent("。"))
        assertEquals(NoteTitleGenerator.DEFAULT_TITLE, NoteTitleGenerator.fromContent("！？..."))
        assertEquals("你好", NoteTitleGenerator.fromContent("「你好」".removeSurrounding("「", "」") + "。"))
    }

    @Test
    fun extractsFirstSentence() {
        assertEquals("这是第一句话", NoteTitleGenerator.fromContent("这是第一句话。这是第二句话！"))
        assertEquals("你好世界", NoteTitleGenerator.fromContent("你好世界？还有更多"))
        assertEquals("First sentence", NoteTitleGenerator.fromContent("First sentence. Second one."))
        assertEquals("第一行", NoteTitleGenerator.fromContent("第一行\n第二行"))
    }

    @Test
    fun decimalPointInsideSentence_isNotTreatedAsSentenceEnd() {
        assertEquals("3.14 is pi", NoteTitleGenerator.fromContent("3.14 is pi. More text"))
    }

    @Test
    fun collapsesWhitespaceAndTrimsTrailingPunctuation() {
        assertEquals("你好，世界", NoteTitleGenerator.fromContent("  你好，世界。  \n 后面"))
        assertEquals("hello world", NoteTitleGenerator.fromContent("hello   world;"))
    }

    @Test
    fun longContent_isTruncatedToMaxCodePoints() {
        val content = "一二三四五六七八九十".repeat(4) // 40 CJK characters
        val title = NoteTitleGenerator.fromContent(content)
        assertEquals(NoteTitleGenerator.MAX_TITLE_LENGTH, title.codePointCount(0, title.length))

        val emoji = "😀".repeat(30)
        val emojiTitle = NoteTitleGenerator.fromContent(emoji)
        assertEquals(NoteTitleGenerator.MAX_TITLE_LENGTH, emojiTitle.codePointCount(0, emojiTitle.length))
        assertEquals(48, emojiTitle.length) // 24 surrogate-pair code points → 48 UTF-16 chars
    }
}
