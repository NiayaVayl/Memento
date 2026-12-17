package com.memento.domain.usecase

import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow

class ObserveRecentNotesUseCase(
    private val repository: NoteRepository,
    private val limit: Int = NoteRepository.DEFAULT_RECENT_LIMIT,
) {
    init {
        require(limit > 0) { "limit must be positive" }
    }

    operator fun invoke(): Flow<List<Note>> = repository.observeRecentNotes(limit)
}
