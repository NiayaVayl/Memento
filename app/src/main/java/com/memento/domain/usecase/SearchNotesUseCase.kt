package com.memento.domain.usecase

import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow

/** Reactive title + content keyword search (case-insensitive for ASCII; literal %, _ safe). */
class SearchNotesUseCase(
    private val repository: NoteRepository,
) {
    operator fun invoke(query: String): Flow<List<Note>> =
        repository.observeNotesMatching(query.trim())
}
