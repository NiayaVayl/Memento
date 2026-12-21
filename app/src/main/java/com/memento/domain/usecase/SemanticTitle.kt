package com.memento.domain.usecase

import java.text.BreakIterator
import java.util.Locale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Extractive summary. Compare complete phrases to the entire recording, including its conclusion. */
internal class SemanticTitle(private val encode: (String) -> FloatArray) {
    private val punctuation = Regex("[，,。！？!?；;\\n]+|\\.(?=\\s|$)")
    private val filler = Regex("^(?:嗯|呃|然后|那个|所以|好的|其实|我想|记录一下|提醒自己|我们来|讨论一下|\\s)+")
    private val topic = Regex("^(?:关于|主题是|主要讨论了|重点是|核心是|最重要的是|主要是|今天讨论了)")
    private val decision = Regex("(?:最终决定|最后决定|一致决定|决定了|决定|结论是|最终确定|最后确定|关键是|重点是)")
    private val uncertainty = Regex("(?:不|没|尚未|没有|还没|未能|无法|是否|并非|难以).{0,4}$")
    private val unfinished = Regex("[的和与及在为把对到从向是要了将或者但就让于并]$")
    private val han = Regex("\\p{IsHan}")
    private val words = BreakIterator.getWordInstance(Locale.CHINESE)

    private data class Phrase(val text: String, val bonus: Double)

    private fun candidates(content: String): List<Phrase> {
        val phrases = mutableMapOf<String, Double>()
        for (raw in content.splitToSequence(punctuation)) {
            val clause = raw.trim().replaceFirst(filler, "").trim()
            val cue = decision.find(clause)?.takeUnless { uncertainty.containsMatchIn(clause.take(it.range.first)) }
            val subject = if (cue != null) clause.substring(cue.range.last + 1).trim()
                else clause.replaceFirst(topic, "").trim()
            val text = subject.trimStart('：', ':', ' ').substringBefore('：').trim()
            val bonus = when {
                cue != null -> 0.19
                subject != clause || text != subject -> 0.14
                else -> 0.0
            }
            val limit = if (han.containsMatchIn(text)) 12 else 24
            fun add(value: String, score: Double) {
                val phrase = value.trim()
                if (phrase.length !in 3..limit || unfinished.containsMatchIn(phrase)) return
                if (phrase.none { it.isLetter() }) return
                phrases[phrase] = maxOf(phrases[phrase] ?: Double.NEGATIVE_INFINITY, score)
            }
            if (text.length <= limit) {
                add(text, bonus)
            } else {
                // Android uses dictionary-based Chinese word boundaries. Avoid cutting a word.
                words.setText(text)
                var start = 0
                while (start < text.length) {
                    val end = if (start + limit >= text.length) text.length else words.preceding(start + limit + 1)
                    if (end <= start) {
                        start = words.following(start)
                        if (start == BreakIterator.DONE) break
                        continue
                    }
                    add(text.substring(start, end), (if (start == 0) bonus else 0.0) - 0.05)
                    if (end == text.length) break
                    start = words.following(start + (end - start) / 2)
                }
            }
        }
        return phrases.map { Phrase(it.key, it.value) }
    }

    suspend fun summarize(content: String): String? {
        val options = candidates(content)
        if (options.isEmpty()) return null
        val context = currentCoroutineContext()
        // All parts contribute. Use small chunks to bound attention memory, weighted by length.
        var start = 0
        var document = DoubleArray(0)
        while (start < content.length) {
            context.ensureActive()
            var end = minOf(content.length, start + 192)
            if (end < content.length && content[end].isLowSurrogate()) end--
            val span = content.substring(start, end).trim()
            if (span.isNotEmpty()) {
                val vector = encode(span)
                if (document.isEmpty()) document = DoubleArray(vector.size)
                for (i in vector.indices) document[i] += vector[i].toDouble() * span.length
            }
            start = end
        }
        val norm = kotlin.math.sqrt(document.sumOf { it * it })
        if (norm == 0.0) return null
        // Bound phrase inference for very long recordings. Keep decisions and sample end-to-end.
        val shortlist = if (options.size <= 32) options else {
            options.filter { it.bonus > 0 }.takeLast(8) +
                List(24) { options[it * (options.size - 1) / 23] }
        }
        return shortlist.distinct().maxByOrNull { phrase ->
            context.ensureActive()
            val vector = encode(phrase.text)
            val similarity = document.indices.sumOf { vector[it] * document[it] } / norm
            similarity + phrase.bonus
        }?.text
    }
}
