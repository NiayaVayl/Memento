package com.memento.domain.usecase

import com.memento.domain.repository.NoteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * Deletes all locally stored notes (and their managed audio files) one by one through the
 * repository, so the optional audio cleanup path is honored. Settings calls this only after an
 * explicit confirmation.
 */
class DeleteAllNotesUseCase(
    private val repository: NoteRepository,
) {
    suspend operator fun invoke(): Result<Int> {
        return try {
            val notes = repository.observeNotes().first()
            var deleted = 0
            for (note in notes) {
                if (repository.deleteNote(note.id)) deleted++
            }
            Result.success(deleted)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
}
