package com.memento.domain.usecase

import com.memento.domain.FakeNoteRepository
import com.memento.domain.model.Note
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchNotesUseCaseTest {
    private val repository = FakeNoteRepository()
    private val search = SearchNotesUseCase(repository)

    private fun note(title: String, content: String, updatedAt: Long) = Note(
        title = title,
        content = content,
        createdAt = updatedAt,
        updatedAt = updatedAt,
        durationMs = 1_000L,
    )

    @Test
    fun searchMatchesTitleAndContent_ignoringAsciiCase_andTrimsQuery() = runBlocking {
        repository.insertNote(note("项目计划", "完成 Room 数据库", 1_000L))
        repository.insertNote(note("Meeting Notes", "Discuss the API design", 2_000L))
        repository.insertNote(note("购物清单", "牛奶与面包", 3_000L))

        assertEquals(listOf("项目计划"), search("  项目  ").first().map { it.title })
        assertEquals(listOf("Meeting Notes"), search(" api ").first().map { it.title })
        assertEquals(listOf("Meeting Notes"), search("meeting").first().map { it.title })
        assertTrue(search("不存在").first().isEmpty())
    }

    @Test
    fun blankQueryReturnsAllNotesNewestUpdatedFirst() = runBlocking {
        repository.insertNote(note("A", "a", 1_000L))
        repository.insertNote(note("B", "b", 3_000L))
        repository.insertNote(note("C", "c", 2_000L))
        assertEquals(listOf("B", "C", "A"), search("   ").first().map { it.title })
    }

    @Test
    fun wildcardCharactersAreSearchedLiterally() = runBlocking {
        repository.insertNote(note("折扣", "节省 50% 费用", 1_000L))
        repository.insertNote(note("sample", "under_score", 2_000L))
        repository.insertNote(note("plain", "ordinary text", 3_000L))

        assertEquals(listOf("折扣"), search("%").first().map { it.title })
        assertEquals(listOf("sample"), search("_").first().map { it.title })
        assertTrue(search("does_not_exist").first().isEmpty())
    }
}
