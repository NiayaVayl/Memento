package com.memento.domain.usecase

/**
 * Automatic note title (plan §7 P1: "从首句提取标题").
 *
 * The title comes from the first sentence of the content, with whitespace collapsed, trailing
 * commas/semicolons removed and a maximum of 24 Unicode code points. Empty content (or content
 * with no usable characters) falls back to [DEFAULT_TITLE].
 */
object NoteTitleGenerator {
    const val DEFAULT_TITLE = "语音便签"
    const val MAX_TITLE_LENGTH = 24

    private val whitespace = Regex("\\s+")
    private val sentenceBoundary = Regex("[。！？!?\\n]|\\.(?=\\s|$)")
    private val edgePunctuation = charArrayOf('。', '！', '？', '!', '?', '.', '，', ',', '、', '；', ';', '：', ':')

    fun fromContent(content: String): String {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return DEFAULT_TITLE
        // Split before collapsing whitespace so a newline still acts as a sentence boundary.
        val firstSentence = trimmed.split(sentenceBoundary, limit = 2)
            .firstOrNull()
            .orEmpty()
            .replace(whitespace, " ")
            .trim()
        val normalized = trimmed.replace(whitespace, " ").trim()
        val candidateSource = firstSentence.ifEmpty { normalized }
        val candidate = takeCodePoints(candidateSource, MAX_TITLE_LENGTH)
            .trim()
            .trim(*edgePunctuation)
            .trim()
        return candidate.ifEmpty { DEFAULT_TITLE }
    }

    private fun takeCodePoints(value: String, max: Int): String {
        val count = value.codePointCount(0, value.length)
        if (count <= max) return value
        val endIndex = value.offsetByCodePoints(0, max)
        return value.substring(0, endIndex)
    }
}
