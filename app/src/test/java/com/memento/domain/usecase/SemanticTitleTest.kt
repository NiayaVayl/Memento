package com.memento.domain.usecase

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticTitleTest {
    @Test
    fun laterSpansChangeTheSelectedPhrase() = runBlocking {
        val opening = "今天出门散步。".repeat(28)
        val ending = "整理相册照片。".repeat(55)
        val spans = mutableListOf<String>()
        val extractor = SemanticTitle { text ->
            spans += text
            if ("相册" in text) floatArrayOf(0f, 1f) else floatArrayOf(1f, 0f)
        }
        assertEquals("今天出门散步", extractor.summarize(opening))
        spans.clear()
        val content = opening + ending
        assertTrue(content.length > 512)
        assertEquals("整理相册照片", extractor.summarize(content))
        assertEquals(content, spans.take(4).joinToString(""))
    }

    @Test
    fun preservesNegatedDecisionsAndIgnoresPunctuation() = runBlocking {
        val extractor = SemanticTitle { floatArrayOf(1f) }
        assertEquals("还没决定是否搬家", extractor.summarize("还没决定是否搬家。"))
        assertEquals(null, extractor.summarize("，。！？".repeat(20)))
    }

    @Test
    fun boundedCandidateCountIncludesTheConclusion() = runBlocking {
        var calls = 0
        val extractor = SemanticTitle { calls++; floatArrayOf(1f) }
        val text = (1..100).joinToString("，") { "讨论第" + it + "项" } + "。最后决定延期发布。"
        assertEquals("延期发布", extractor.summarize(text))
        assertTrue(calls <= (text.length + 191) / 192 + 32)
    }
}
