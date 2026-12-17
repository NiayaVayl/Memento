package com.memento.domain.usecase

import com.memento.domain.FakeNoteRepository
import com.memento.domain.model.Note
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.NoSuchElementException

class EditNoteUseCaseTest {
    private val repository = FakeNoteRepository()
    private var now = 5_000L
    private val editNote = EditNoteUseCase(repository = repository, now = { now })

    private suspend fun seed(): Long = repository.insertNote(
        Note(
            title = "旧标题",
            content = "旧内容。",
            audioPath = "/app/audio/old.wav",
            createdAt = 1_000L,
            updatedAt = 1_000L,
            durationMs = 2_300L,
            language = "zh",
        ),
    )

    @Test
    fun update_contentRegeneratesTitleAndKeepsImmutableFields() = runBlocking {
        val id = seed()
        now = 7_000L
        val result = editNote.updateNote(id, "新的第一句。新的第二句", title = null)
        assertTrue(result.isSuccess)
        val updated = result.getOrThrow()
        assertEquals("新的第一句", updated.title)
        assertEquals("新的第一句。新的第二句", updated.content)
        assertEquals(7_000L, updated.updatedAt)
        assertEquals(1_000L, updated.createdAt)
        assertEquals("/app/audio/old.wav", updated.audioPath)
        assertEquals(2_300L, updated.durationMs)
        assertEquals("zh", updated.language)
        assertEquals(updated, repository.getNote(id))
    }

    @Test
    fun update_explicitTitleIsTrimmedAndBlankTitleRegenerates() = runBlocking {
        val id = seed()
        val custom = editNote.updateNote(id, "正文", title = "  我的标题 ").getOrThrow()
        assertEquals("我的标题", custom.title)

        val regenerated = editNote.updateNote(id, "第一句。第二句", title = "   ").getOrThrow()
        assertEquals("第一句", regenerated.title)
    }

    @Test
    fun update_missingNoteFailsWithoutWriting() = runBlocking {
        val result = editNote.updateNote(999L, "内容")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is NoSuchElementException)
        assertEquals(0, repository.allNotes.size)
    }

    @Test
    fun update_databaseFailureIsReturnedAndOriginalRemains() = runBlocking {
        val id = seed()
        repository.failNextUpdate = IllegalStateException("db failure")
        val result = editNote.updateNote(id, "修改后")
        assertTrue(result.isFailure)
        assertEquals("旧内容。", repository.getNote(id)!!.content)
        assertEquals("旧标题", repository.getNote(id)!!.title)
    }
}
