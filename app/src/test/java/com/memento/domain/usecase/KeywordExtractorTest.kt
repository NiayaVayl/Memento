package com.memento.domain.usecase

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeywordExtractorTest {
    @Test
    fun shortAndFillerSkipInference() = runBlocking {
        val extractor = KeywordExtractor { error("unnecessary inference") }
        assertTrue(extractor.extract("自己找去了神感觉现在还挺好。").isEmpty())
        assertTrue(extractor.extract("嗯，然后就是那个，呃，啊。".repeat(6)).isEmpty())
    }

    @Test
    fun noClauseFragmentsAndNoNestedTerms() = runBlocking {
        val tags = KeywordExtractor().extract(
            "嗯，今天讨论语音识别的解码策略。就立刻输出速度快，但需要考虑速度和准确率。语音识别需要比较速度和准确率。",
        )
        assertTrue(tags.toString(), tags.containsAll(listOf("语音识别", "解码策略", "速度与准确率")))
        assertTrue(tags.none { "立刻" in it || it == "准确率" })
    }

    @Test
    fun rejectSpokenClausesBeforeEncodingEvenIfRepeated() = runBlocking {
        val inputs = mutableListOf<String>()
        val text = "比如他说的这段话难以处理，核心在于航运预算。整句话说完了，举例来说还是无法确定。".repeat(2)
        KeywordExtractor {
            inputs.add(it)
            floatArrayOf(1f)
        }.extract(text)
        assertTrue(inputs.toString(), "航运预算" in inputs)
        assertTrue(inputs.none { it in setOf("于航运预算", "比如他说", "整句话", "难以处理", "无法确定") })
    }

    @Test
    fun offlineRulesNormalizeKnownAcronymsWithoutChangingProductNames() = runBlocking {
        val text = "asR、ASR、asr。Memento 的语言模型需要结合上下文判断。比如他说的这段话难以处理。"
        val tags = KeywordExtractor().extract(text)
        assertEquals(1, tags.count { it.equals("ASR", ignoreCase = true) })
        assertTrue(tags.toString(), tags.containsAll(listOf("ASR", "Memento", "语言模型", "上下文")))
    }

    @Test
    fun coversTailBeyondModelWindowAndDeduplicatesEquivalentEmbeddings() = runBlocking {
        val seen = mutableListOf<String>()
        val tags = KeywordExtractor { text ->
            seen.add(text)
            if ("航运" in text) floatArrayOf(0f, 1f) else floatArrayOf(1f, 0f)
        }.extract("语音识别和离线识别。".repeat(65) + "最后讨论航运预算。")
        assertTrue(seen.any { "最后" in it })
        assertEquals(2, tags.size)
        assertTrue("航运预算" in tags)
    }
}
