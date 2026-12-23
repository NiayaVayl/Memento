package com.memento.data.repository

import com.memento.data.dao.NoteDao
import com.memento.data.entity.IndexedNote
import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

/**
 * Room-backed [NoteRepository]. All reads/writes go through [NoteDao]; flows are backed by
 * Room's invalidation tracker and emit after real database changes.
 *
 * [audioDirectory] is the app-private directory that owns optional audio files. When provided,
 * deleting a note also removes its audio file if (and only if) its canonical path is inside that
 * directory; deletion of the audio file is best-effort so a database deletion is never rolled
 * back by a missing/undeletable optional file.
 */
class NoteRepositoryImpl(
    private val dao: NoteDao,
    private val audioDirectory: File? = null,
) : NoteRepository {
    override fun observeNotes(): Flow<List<Note>> =
        dao.observeAll().map { entities -> entities.map(IndexedNote::toDomain) }

    override fun observeRecentNotes(limit: Int): Flow<List<Note>> {
        require(limit > 0) { "limit must be positive" }
        return dao.observeRecent(limit).map { entities -> entities.map(IndexedNote::toDomain) }
    }

    override fun observeNote(id: Long): Flow<Note?> =
        dao.observeById(id).map { it?.toDomain() }

    override fun observeNotesMatching(query: String): Flow<List<Note>> =
        dao.observeSearch(query.trim()).map { entities -> entities.map(IndexedNote::toDomain) }

    override fun observeKeyword(term: String): Flow<List<Note>> =
        dao.byKeyword(term).map { rows -> rows.map(IndexedNote::toDomain) }

    override fun observeRelated(id: Long): Flow<List<Note>> =
        dao.relatedIds(id).map { ids -> ids.mapNotNull { getNote(it) } }

    override suspend fun getNote(id: Long): Note? = dao.indexed(id)?.toDomain()

    override suspend fun findRecording(path: String): Note? = dao.findRecording(path)?.toDomain()

    override suspend fun insertNote(note: Note): Long = dao.insert(note.toEntity())

    override suspend fun updateNote(note: Note): Boolean = dao.update(note.toEntity()) > 0

    override suspend fun saveNote(note: Note): Long {
        if (note.id == 0L) return dao.insert(note.toEntity())
        if (!updateNote(note)) throw NoSuchElementException("Note ${note.id} not found")
        return note.id
    }

    override suspend fun deleteNote(id: Long): Boolean {
        val existing = dao.getById(id) ?: return false
        val deleted = dao.deleteById(id) > 0
        if (deleted) deleteAudioFileIfOwned(existing.audioPath)
        return deleted
    }

    private fun deleteAudioFileIfOwned(path: String?) {
        val directory = audioDirectory ?: return
        if (path.isNullOrBlank()) return
        runCatching {
            val root = directory.canonicalFile
            val file = File(path).canonicalFile
            val owned = file.path == root.path || file.path.startsWith(root.path + File.separator)
            if (owned && file.isFile) file.delete()
        }
    }
}
