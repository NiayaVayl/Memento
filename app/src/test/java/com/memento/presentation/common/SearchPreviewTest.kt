package com.memento.presentation.common

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchPreviewTest {
    @Test
    fun longTranscriptStartsNearMatchWithoutSplittingEmoji() {
        val text = "开头".repeat(60) + "🌿一二三四五六七API 方案"
        assertEquals("…🌿一二三四五六七API 方案", searchPreview(text, " api "))
    }

    @Test
    fun titleOnlyOrBlankSearchKeepsTheOpening() {
        assertEquals("Discuss the API design", searchPreview("Discuss the API design", "api"))
        val text = "今天\n有个想法。"
        for (query in listOf(null, "  ", "计划", "想法")) {
            assertEquals("今天 有个想法。", searchPreview(text, query))
        }
    }
}
