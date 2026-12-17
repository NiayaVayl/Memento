package com.memento.domain.usecase

import com.memento.domain.FakeNoteRepository
import com.memento.domain.model.Note
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteUseCasesTest {
    private val repository = FakeNoteRepository()

    private fun note(title: String, createdAt: Long, updatedAt: Long = createdAt) = Note(
        title = title,
        content = "content",
        createdAt = createdAt,
        updatedAt = updatedAt,
        durationMs = 1_000L,
    )

    @Test
    fun observeRecentNotes_honorsLimitAndUpdatedOrder() = runBlocking {
        repository.insertNote(note("A", createdAt = 1_000L, updatedAt = 1_000L))
        repository.insertNote(note("B", createdAt = 2_000L, updatedAt = 5_000L))
        repository.insertNote(note("C", createdAt = 3_000L, updatedAt = 3_000L))

        val useCase = ObserveRecentNotesUseCase(repository, limit = 2)
        assertEquals(listOf("B", "C"), useCase().first().map { it.title })
        assertEquals(listOf("B", "C", "A"), ObserveRecentNotesUseCase(repository, limit = 5)().first().map { it.title })
    }

    @Test
    fun observeRecentNotes_rejectsNonPositiveLimit() {
        assertThrows(IllegalArgumentException::class.java) { ObserveRecentNotesUseCase(repository, limit = 0) }
    }

    @Test
    fun deleteNoteCase_reportsFoundAndNotFound() = runBlocking {
        val id = repository.insertNote(note("A", 1_000L))
        val useCase = DeleteNoteUseCase(repository)
        assertTrue(useCase(id).getOrThrow())
        assertFalse(useCase(id).getOrThrow())
        assertTrue(repository.allNotes.isEmpty())
    }

    @Test
    fun deleteNoteCase_returnsFailureWhenRepositoryFails() = runBlocking {
        val id = repository.insertNote(note("A", 1_000L))
        repository.failNextDelete = IllegalStateException("delete failed")
        val result = DeleteNoteUseCase(repository)(id)
        assertTrue(result.isFailure)
        assertEquals(1, repository.allNotes.size)
    }

    @Test
    fun observeNotes_missingIdEmitsNull() = runBlocking {
        assertTrue(repository.observeNote(42L).first() == null)
        val id = repository.insertNote(note("A", 1_000L))
        assertEquals("A", repository.observeNote(id).first()?.title)
    }
}
