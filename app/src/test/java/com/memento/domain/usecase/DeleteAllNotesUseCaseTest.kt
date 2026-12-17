package com.memento.domain.usecase

import com.memento.domain.FakeNoteRepository
import com.memento.domain.model.Note
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeleteAllNotesUseCaseTest {
    private val repository = FakeNoteRepository()

    private fun note(title: String, createdAt: Long) = Note(
        title = title,
        content = "content",
        createdAt = createdAt,
        updatedAt = createdAt,
        durationMs = 1_000L,
    )

    @Test
    fun invoke_deletesAllNotesAndReturnsCount() = runBlocking {
        repository.insertNote(note("A", 1_000L))
        repository.insertNote(note("B", 2_000L))
        repository.insertNote(note("C", 3_000L))

        val result = DeleteAllNotesUseCase(repository)()
        assertTrue(result.isSuccess)
        assertEquals(3, result.getOrNull())
        assertTrue(repository.allNotes.isEmpty())
        assertEquals(0, DeleteAllNotesUseCase(repository)().getOrNull())
    }

    @Test
    fun invoke_repositoryFailureIsReturned() = runBlocking {
        repository.insertNote(note("A", 1_000L))
        repository.failNextDelete = IllegalStateException("database locked")
        val result = DeleteAllNotesUseCase(repository)()
        assertTrue(result.isFailure)
        assertEquals(1, repository.allNotes.size)
    }
}
