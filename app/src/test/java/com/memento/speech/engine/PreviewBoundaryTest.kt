package com.memento.speech.engine

import com.memento.speech.decoder.DecodedToken
import com.memento.speech.decoder.SenseVoiceDecoder
import com.memento.speech.decoder.SenseVoiceTokens
import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewBoundaryTest {
    private val decoder = SenseVoiceDecoder(SenseVoiceTokens(emptyMap()))
    private val original = SenseVoiceTranscriptAssembler(decoder, AsrEngineConfig())
    private val preview = SenseVoiceTranscriptAssembler(decoder, AsrEngineConfig(alignPreview = true))

    private fun window(end: Double, text: String, vararg ms: Int): TranscriptWindow {
        require(text.length == ms.size)
        return TranscriptWindow(end - 3.7, end, text.mapIndexed { index, c ->
            val t = ms[index] / 1000.0
            DecodedToken(c.code, c.toString(), t, t + 0.06)
        })
    }

    private fun accept(window: TranscriptWindow): RecognitionResult {
        val baseline = original.accept(window)
        val result = preview.accept(window)
        assertEquals(baseline.text, baseline.confirmedText + baseline.previewSuffix)
        assertEquals(baseline.confirmedText, result.confirmedText)
        assertEquals(baseline.partialText, result.partialText)
        assertEquals(baseline.text, result.text)
        return result
    }

    private fun display(result: RecognitionResult) = result.confirmedText + result.previewSuffix

    @Test
    fun reemittedTokenOnlyChangesPreview() {
        accept(window(4.0, "已经成年的", 3000, 3120, 3240, 3360, 3480))
        val result = accept(window(5.0, "已经成年的", 3000, 3120, 3340, 3460, 3580))
        assertEquals("已经成成年的", result.text)
        assertEquals("已经成年的", display(result))
        assertEquals("", result.copy(partialText = "").previewSuffix)
        assertEquals(original.settlePause(), preview.settlePause())
        assertEquals(original.finish(null), preview.finish(null))
    }

    @Test
    fun earlierTokenNeverRewritesTheDraftOrFinalResult() {
        accept(window(4.0, "顶级掠势者", 3000, 3120, 3240, 3360, 3480))
        val second = window(5.0, "顶级掠食者", 3000, 3120, 3180, 3300, 3480)
        val result = accept(second)
        assertEquals("顶级掠食者", display(result))
        assertEquals("顶级掠者", result.text)
        assertEquals("顶级掠", preview.currentConfirmedText())
        val stop = second.copy(windowEndSec = 5.1)
        assertEquals(original.finish(stop), preview.finish(stop))
        assertEquals("", preview.currentConfirmedText())
    }

    @Test
    fun preserveGenuineRepeatsAndRejectUncorroboratedInsertions() {
        accept(window(4.0, "我说你你好", 3000, 3120, 3240, 3360, 3480))
        assertEquals("我说你你好", display(accept(window(5.0, "我说你你好", 3000, 3120, 3340, 3460, 3580))))
        assertEquals(original.finish(null), preview.finish(null))
        accept(window(4.0, "可以去介绍", 3000, 3120, 3240, 3360, 3480))
        val result = accept(window(5.0, "可以去先介绍", 3000, 3120, 3240, 3300, 3360, 3480))
        assertEquals(result.text, display(result))
    }

    @Test
    fun joinOnlyContinuousPiecesWithMatchingPredecessor() {
        for (text in listOf("看ASR吗", "共123秒", "看AI▁书")) {
            accept(window(4.0, text, 3000, 3120, 3240, 3360, 3480))
            val result = accept(window(5.0, text, 3000, 3120, 3240, 3360, 3480))
            assertEquals(text.replace("▁", ""), display(result))
            assertEquals(original.finish(null), preview.finish(null))
        }
        accept(window(4.0, "看AI▁I", 3000, 3120, 3240, 3360, 3480))
        assertEquals("看AI I", display(accept(window(5.0, "看AI▁I", 3000, 3120, 3240, 3360, 3480))))
        assertEquals(original.finish(null), preview.finish(null))
        accept(window(4.0, "看ASR吗", 3000, 3120, 3240, 3360, 3480))
        val uncertain = accept(window(5.0, "看ATR吗", 3000, 3120, 3240, 3360, 3480))
        assertEquals(uncertain.text, display(uncertain))
    }
}
