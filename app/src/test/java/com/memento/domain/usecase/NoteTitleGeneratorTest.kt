package com.memento.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun shortNotesHaveNoHeadingEvenWithLegacyTitlesOrExtraSpaces() {
        val body = "下班路上买一束向日葵。"
        assertNull(NoteTitleGenerator.manualTitle(body.dropLast(1), body))
        assertNull(NoteTitleGenerator.manualTitle(body, body))
        assertNull(NoteTitleGenerator.automaticHeading(body))
        assertNull(NoteTitleGenerator.automaticHeading("🌻 \n".repeat(32)))
        assertEquals("给妈妈的花", NoteTitleGenerator.manualTitle("给妈妈的花", body))
    }

    @Test
    fun extractsSpokenTopicAndRecognizesBothStoredTitleFormats() {
        val body = "嗯，关于周末露营计划，周六早上八点在公园门口集合。记得带上帐篷和野餐垫，回程顺路去看日落。"
        assertEquals("周末露营计划", NoteTitleGenerator.fromContent(body))
        assertNull(NoteTitleGenerator.manualTitle(body.substringBefore("。"), body))
        assertNull(NoteTitleGenerator.manualTitle("周末露营计划", body))
        assertEquals("看日落", NoteTitleGenerator.manualTitle("看日落", body))
    }

    @Test
    fun explicitTopicBeatsAnOpeningSentenceAndEnglishKeepsWholeWords() {
        val body = "今天有件事要提醒大家。春游安排：明天八点在学校门口集合，记得带上水和午饭。"
        assertEquals("春游安排", NoteTitleGenerator.automaticHeading(body))
        val meeting = "今天开完会了，主要讨论了下季度招聘安排，周三之前要把各个岗位的面试时间确定下来。"
        assertEquals("下季度招聘安排", NoteTitleGenerator.automaticHeading(meeting))
        assertEquals("Plan the weekend", NoteTitleGenerator.automaticHeading("Plan the weekend backpacking trip before Friday morning."))
    }

    @Test
    fun longContent_isTruncatedToMaxCodePoints() {
        val content = "一二三四五六七八九十".repeat(4) // 40 CJK characters
        val title = NoteTitleGenerator.fromContent(content)
        assertEquals(12, title.codePointCount(0, title.length))

        val emoji = "😀".repeat(33)
        val emojiTitle = NoteTitleGenerator.fromContent(emoji)
        assertEquals(NoteTitleGenerator.MAX_TITLE_LENGTH, emojiTitle.codePointCount(0, emojiTitle.length))
        assertEquals(48, emojiTitle.length) // 24 surrogate-pair code points → 48 UTF-16 chars
    }
}
