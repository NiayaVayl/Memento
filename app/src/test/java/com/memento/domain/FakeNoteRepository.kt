package com.memento.domain

import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory repository used only by JVM unit tests; behavior mirrors NoteRepositoryImpl ordering. */
class FakeNoteRepository : NoteRepository {
    private val state = MutableStateFlow<List<Note>>(emptyList())
    private var nextId = 1L

    var failNextInsert: Throwable? = null
    var failNextUpdate: Throwable? = null
    var failNextGet: Throwable? = null
    var failNextDelete: Throwable? = null

    val allNotes: List<Note> get() = state.value

    override fun observeNotes(): Flow<List<Note>> =
        state.map { notes -> notes.sortedWith(compareByDescending<Note> { it.createdAt }.thenByDescending { it.id }) }

    override fun observeRecentNotes(limit: Int): Flow<List<Note>> {
        require(limit > 0)
        return state.map {
            it.sortedWith(compareByDescending<Note> { note -> note.updatedAt }.thenByDescending { note -> note.id }).take(limit)
        }
    }

    override fun observeNote(id: Long): Flow<Note?> = state.map { notes -> notes.firstOrNull { it.id == id } }

    override fun observeNotesMatching(query: String): Flow<List<Note>> =
        state.map { notes ->
            notes.asSequence()
                .filter { it.title.contains(query, ignoreCase = true) || it.content.contains(query, ignoreCase = true) || it.keywords.any { term -> term.contains(query, true) } }
                .sortedWith(compareByDescending<Note> { it.updatedAt }.thenByDescending { it.id })
                .toList()
        }

    override fun observeKeyword(term: String) = state.map { notes -> notes.filter { term in it.keywords } }

    override fun observeRelated(id: Long) = state.map { notes ->
        val terms = notes.firstOrNull { it.id == id }?.keywords.orEmpty()
        notes.filter { it.id != id && it.keywords.any(terms::contains) }.take(3)
    }

    override suspend fun getNote(id: Long): Note? {
        failNextGet?.let { failure ->
            failNextGet = null
            throw failure
        }
        return state.value.firstOrNull { it.id == id }
    }

    override suspend fun insertNote(note: Note): Long {
        failNextInsert?.let { failure ->
            failNextInsert = null
            throw failure
        }
        val id = nextId++
        state.value = state.value + note.copy(id = id)
        return id
    }

    override suspend fun updateNote(note: Note): Boolean {
        failNextUpdate?.let { failure ->
            failNextUpdate = null
            throw failure
        }
        val notes = state.value
        if (notes.none { it.id == note.id }) return false
        state.value = notes.map { if (it.id == note.id) note else it }
        return true
    }

    override suspend fun saveNote(note: Note): Long {
        if (note.id == 0L) return insertNote(note)
        if (!updateNote(note)) throw NoSuchElementException("Note ${note.id} not found")
        return note.id
    }

    override suspend fun deleteNote(id: Long): Boolean {
        failNextDelete?.let { failure ->
            failNextDelete = null
            throw failure
        }
        val notes = state.value
        val removed = notes.any { it.id == id }
        if (removed) state.value = notes.filterNot { it.id == id }
        return removed
    }
}
