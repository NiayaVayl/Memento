package com.memento.domain.usecase

/** Preserves short search titles and detects historical automatic headings on read. */
object NoteTitleGenerator {
    const val DEFAULT_TITLE = "语音便签"
    const val MAX_TITLE_LENGTH = 24

    private val whitespace = Regex("\\s+")
    private val sentenceBoundary = Regex("[。！？!?\\n]|\\.(?=\\s|$)")
    private val edgePunctuation = charArrayOf('。', '！', '？', '!', '?', '.', '，', ',', '、', '；', ';', '：', ':')

    private const val SHORT_LIMIT = 32
    private const val CJK_LIMIT = 12
    private val clauseBoundary = Regex("[，,；;。！？!?\\n]|\\.(?=\\s|$)")
    private val intro = Regex(
        "^(?:嗯|呃|那个|好的|然后|对了|我今天想|今天我想|我想|记录一下|记一下|提醒自己|今天我们|我们来|聊一下|讨论一下|\\s)+",
    )
    private val topicLead = Regex("^(?:关于|主题是|主要是说|主要讨论了|今天讨论了)")
    private val topicSeparator = Regex("：|:(?![\\d/])")
    private val cjk = Regex("[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}\\p{IsHangul}]")

    fun fromContent(content: String): String = if (isLong(content)) "" else firstSentenceTitle(content)

    fun visibleTitle(note: com.memento.domain.model.Note): String? = when (note.manual) {
        true -> note.title.takeIf { it.isNotBlank() }
        false -> null
        null -> manualTitle(note.title, note.content)
    }

    // Older rows have no title origin flag. Recognize both automatic formats without rewriting them.
    fun manualTitle(title: String, content: String): String? = title.trim().takeUnless {
        it.isEmpty() || it == firstSentenceTitle(content) || it == content.trim() || it == automaticHeading(content)
    }

    fun isLong(content: String): Boolean {
        var count = 0
        var index = 0
        while (index < content.length && count <= SHORT_LIMIT) {
            val codePoint = content.codePointAt(index)
            if (!Character.isWhitespace(codePoint) && !Character.isSpaceChar(codePoint)) count++
            index += Character.charCount(codePoint)
        }
        return count > SHORT_LIMIT
    }

    fun automaticHeading(content: String): String? {
        if (!isLong(content)) return null

        // Prefer an explicit topic or a complete spoken clause. Bound work during live transcription.
        val clauses = content.trimStart().take(512).splitToSequence(clauseBoundary)
            .map { it.trim().replaceFirst(intro, "").replace(whitespace, " ").trim(*edgePunctuation).trim() }
            .filter { it.isNotBlank() }
            .take(5).toList()
        val topic = clauses.firstNotNullOfOrNull { clause ->
            val subject = clause.replaceFirst(topicLead, "").trim()
            val end = topicSeparator.find(subject)?.range?.first
            when {
                end != null && end >= 2 -> subject.substring(0, end).trim()
                subject != clause && subject.length >= 2 -> subject
                else -> null
            }
        }
        val phrase = topic ?: clauses.firstOrNull { it.codePointCount(0, it.length) >= 3 }
            ?: clauses.firstOrNull() ?: firstSentenceTitle(content)
        val limit = if (cjk.containsMatchIn(phrase)) CJK_LIMIT else MAX_TITLE_LENGTH
        val head = takeCodePoints(phrase, limit)
        if (head.length == phrase.length) return head
        val cut = if (head.last().isLetterOrDigit() && phrase[head.length].isLetterOrDigit()) {
            head.substringBeforeLast(' ', head).takeIf { it.length >= limit / 2 } ?: head
        } else head
        return cut.trim().trimEnd(*edgePunctuation).ifEmpty { DEFAULT_TITLE }
    }

    private fun firstSentenceTitle(content: String): String {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return DEFAULT_TITLE
        // Split before collapsing whitespace so a newline still acts as a sentence boundary.
        val firstSentence = trimmed.split(sentenceBoundary, limit = 2)
            .firstOrNull()
            .orEmpty()
            .replace(whitespace, " ")
            .trim()
        val candidateSource = firstSentence.ifEmpty { trimmed.replace(whitespace, " ").trim() }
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
