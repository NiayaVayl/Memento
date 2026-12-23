package com.memento.domain.model

/**
 * A local voice note. [durationMs] is the recording duration; [language] is the recognition
 * language preference used for the note ("auto" by default). [audioPath] is reserved for the
 * optional original-audio feature and points into app-private storage when present.
 */
data class Note(
    val id: Long = 0L,
    val title: String,
    val content: String,
    val audioPath: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val durationMs: Long,
    val language: String = DEFAULT_LANGUAGE,
    val aiTitle: String? = null,
    val manual: Boolean? = null,
    val keywords: List<String> = emptyList(),
) {
    init {
        require(id >= 0L) { "id must be non-negative" }
        require(durationMs >= 0L) { "durationMs must be non-negative" }
        require(createdAt >= 0L && updatedAt >= 0L) { "timestamps must be non-negative" }
    }

    companion object {
        const val DEFAULT_LANGUAGE = "auto"
    }
}
