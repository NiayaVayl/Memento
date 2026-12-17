package com.memento.domain.usecase

import com.memento.domain.model.HistoryGroup
import com.memento.domain.model.HistorySection
import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/**
 * History grouping by creation date in the supplied clock's zone: TODAY / YESTERDAY / EARLIER.
 * Empty sections are omitted and notes within each section are ordered newest-created first.
 */
class ObserveHistoryUseCase(
    private val repository: NoteRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    operator fun invoke(): Flow<List<HistoryGroup>> =
        repository.observeNotes().map { group(it) }

    fun group(notes: List<Note>): List<HistoryGroup> {
        val today = LocalDate.now(clock)
        val yesterday = today.minusDays(1)
        val sorted = notes.sortedWith(
            compareByDescending<Note> { it.createdAt }.thenByDescending { it.id },
        )
        val buckets = LinkedHashMap<HistorySection, MutableList<Note>>()
        for (note in sorted) {
            val date = Instant.ofEpochMilli(note.createdAt).atZone(clock.zone).toLocalDate()
            val section = when {
                date == today -> HistorySection.TODAY
                date == yesterday -> HistorySection.YESTERDAY
                else -> HistorySection.EARLIER
            }
            buckets.getOrPut(section) { mutableListOf() }.add(note)
        }
        return HistorySection.values().mapNotNull { section ->
            buckets[section]?.takeIf { it.isNotEmpty() }?.let { HistoryGroup(section, it.toList()) }
        }
    }
}
