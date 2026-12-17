package com.memento.domain.model

/** Sections shown on the History screen (PRD: 今天 / 昨天 / 更早). */
enum class HistorySection {
    TODAY,
    YESTERDAY,
    EARLIER,
}

data class HistoryGroup(
    val section: HistorySection,
    val notes: List<Note>,
)
