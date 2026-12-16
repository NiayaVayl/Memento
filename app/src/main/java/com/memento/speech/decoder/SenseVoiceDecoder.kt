package com.memento.speech.decoder

/**
 * SentencePiece-style token table from SenseVoice's `tokens.txt` (id -> piece). Pieces contain
 * U+2581 (▁) for word boundaries.
 */
class SenseVoiceTokens(private val idToToken: Map<Int, String>) {
    val size: Int get() = idToToken.size

    fun token(id: Int): String? = idToToken[id]

    companion object {
        fun parse(text: String): SenseVoiceTokens {
            val map = HashMap<Int, String>(25_055)
            for (line in text.lineSequence()) {
                val trimmed = line.trim()
                if (trimmed.isEmpty()) continue
                val separator = trimmed.lastIndexOf(' ')
                require(separator > 0 && separator < trimmed.length - 1) { "malformed token line: $line" }
                val token = trimmed.substring(0, separator)
                val id = trimmed.substring(separator + 1).toIntOrNull()
                    ?: error("malformed token id in line: $line")
                map[id] = token
            }
            return SenseVoiceTokens(map)
        }
    }
}

/** One non-blank, non-special CTC token emitted by the model. Times are seconds from window start. */
data class DecodedToken(
    val id: Int,
    val text: String,
    val startSec: Double,
    val endSec: Double,
)

data class DecodedWindow(
    val text: String,
    val tokens: List<DecodedToken>,
    val detectedLanguage: String?,
)

/**
 * CTC greedy decoder for SenseVoice's `[1, LFR + 4, 25055]` output. The first four rows are
 * prompt tokens (language/emotion/event/text-normalisation); speech rows start at index 4 and
 * each row represents a 60 ms LFR frame. Consecutive duplicates are collapsed and blank id 0 is
 * dropped before mapping ids via `tokens.txt`.
 */
class SenseVoiceDecoder(
    private val tokens: SenseVoiceTokens,
    private val frameDurationSec: Double = FRAME_DURATION_SEC,
    private val promptRows: Int = PROMPT_ROWS,
) {
    /**
     * @param rawRowTokens argmax token ids for every valid output row (prompt rows + speech rows).
     */
    fun decode(rawRowTokens: IntArray): DecodedWindow {
        require(rawRowTokens.size >= promptRows) {
            "row token count ${rawRowTokens.size} is smaller than $promptRows prompt rows"
        }
        var detectedLanguage: String? = null
        for (row in 0 until promptRows) {
            val token = tokens.token(rawRowTokens[row])
            if (token != null) {
                detectedLanguage = languageFromTag(token) ?: detectedLanguage
            }
        }

        val speechRows = rawRowTokens.size - promptRows
        val decoded = ArrayList<DecodedToken>()
        var previousId = -1
        for (speechIndex in 0 until speechRows) {
            val id = rawRowTokens[promptRows + speechIndex]
            if (id == previousId) continue
            previousId = id
            if (id == 0) continue
            val piece = tokens.token(id) ?: continue
            if (isSpecial(piece)) continue
            val start = speechIndex * frameDurationSec
            decoded.add(DecodedToken(id = id, text = piece, startSec = start, endSec = start + frameDurationSec))
        }
        return DecodedWindow(text = render(decoded), tokens = decoded, detectedLanguage = detectedLanguage)
    }

    /**
     * Renders a subset of tokens into display text. U+2581 becomes a space, special tags are
     * removed, whitespace is normalised, and spaces between CJK characters / around CJK
     * punctuation are removed (same behaviour as Phase 1 Python `clean_text` + `merge_cjk_spaces`).
     */
    fun render(tokens: List<DecodedToken>): String {
        if (tokens.isEmpty()) return ""
        var text = buildString {
            for (token in tokens) append(token.text)
        }
        text = text.replace('\u2581', ' ')
        text = SPECIAL_TAG.replace(text, "")
        text = text.replace("<unk>", "").replace("<s>", "").replace("</s>", "")
        text = WHITESPACE.replace(text, " ").trim()
        text = CJK_BETWEEN_SPACE.replace(text, "")
        text = CJK_BEFORE_PUNCT_SPACE.replace(text, "")
        text = CJK_AFTER_PUNCT_SPACE.replace(text, "")
        return text.trim()
    }

    private fun languageFromTag(token: String): String? = when (token) {
        "<|zh|>" -> "zh"
        "<|en|>" -> "en"
        "<|yue|>" -> "yue"
        "<|ja|>" -> "ja"
        "<|ko|>" -> "ko"
        "<|zh/en|>" -> "zh/en"
        "<|en/zh|>" -> "en/zh"
        else -> null
    }

    private fun isSpecial(token: String): Boolean =
        (token.startsWith("<|") && token.endsWith("|>")) ||
            token == "<unk>" || token == "<s>" || token == "</s>"

    companion object {
        const val PROMPT_ROWS = 4
        const val FRAME_DURATION_SEC = 0.06

        private val SPECIAL_TAG = Regex("<\\|[^|]*\\|>")
        private val WHITESPACE = Regex("\\s+")
        private const val CJK_RANGE = "\\u3400-\\u4dbf\\u4e00-\\u9fff\\uf900-\\ufaff"
        private val CJK_BETWEEN_SPACE = Regex("(?<=[$CJK_RANGE])\\s+(?=[$CJK_RANGE])")
        private val CJK_BEFORE_PUNCT_SPACE = Regex("\\s+(?=[$CJK_RANGE，。！？、；：])")
        private val CJK_AFTER_PUNCT_SPACE = Regex("(?<=[$CJK_RANGE，。！？、；：])\\s+")
    }
}
