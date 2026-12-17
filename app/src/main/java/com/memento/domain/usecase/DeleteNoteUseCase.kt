package com.memento.domain.usecase

import com.memento.domain.repository.NoteRepository
import kotlinx.coroutines.CancellationException

class DeleteNoteUseCase(
    private val repository: NoteRepository,
) {
    /** Returns success(true) when a row was removed, success(false) when the id did not exist. */
    suspend operator fun invoke(noteId: Long): Result<Boolean> {
        return try {
            Result.success(repository.deleteNote(noteId))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
}
