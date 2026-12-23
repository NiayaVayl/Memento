package com.memento.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.memento.data.entity.IndexedNote
import com.memento.data.entity.KeywordEntity
import com.memento.data.entity.NoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun updateRow(note: NoteEntity): Int

    @Query("DELETE FROM note_keywords WHERE noteId = :id")
    suspend fun clearKeywords(id: Long)

    @Transaction
    suspend fun update(note: NoteEntity): Int {
        val old = getById(note.id) ?: return 0
        val changed = old.content != note.content
        if (changed) clearKeywords(note.id)
        return updateRow(note.copy(keywordVersion = if (changed) null else old.keywordVersion))
    }

    @Insert
    suspend fun insertKeywords(tags: List<KeywordEntity>)

    @Query("""UPDATE notes SET keywordVersion = :version
        WHERE id = :id AND content = :content AND updatedAt = :updatedAt AND title = :title
        AND keywordVersion IS :expected""")
    suspend fun markIndexed(id: Long, content: String, updatedAt: Long, title: String, expected: Int?, version: Int): Int

    @Transaction
    suspend fun attachKeywords(snapshot: NoteEntity, terms: List<String>, version: Int): Boolean {
        if (markIndexed(snapshot.id, snapshot.content, snapshot.updatedAt, snapshot.title,
                snapshot.keywordVersion, version) == 0) return false
        clearKeywords(snapshot.id)
        insertKeywords(terms.mapIndexed { index, term -> KeywordEntity(snapshot.id, term, index) })
        return true
    }

    @Query("""SELECT * FROM notes WHERE (keywordVersion IS NULL OR (keywordVersion > 0 AND keywordVersion < :currentVersion))
        AND length(content) > 32
        ORDER BY (id = :priority) DESC, updatedAt DESC, id DESC LIMIT 1""")
    fun nextPending(priority: Long, currentVersion: Int): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE keywordVersion = 0 AND id > :after ORDER BY id LIMIT 1")
    suspend fun nextFallback(after: Long): NoteEntity?

    @Transaction
    @Query("""SELECT notes.* FROM notes JOIN note_keywords k ON notes.id = k.noteId
        WHERE k.term = :term COLLATE NOCASE ORDER BY updatedAt DESC, id DESC""")
    fun byKeyword(term: String): Flow<List<IndexedNote>>

    @Query("""SELECT other.noteId FROM note_keywords source
        JOIN note_keywords other ON source.term = other.term
        JOIN notes ON notes.id = other.noteId
        WHERE source.noteId = :id AND other.noteId != :id
        GROUP BY other.noteId ORDER BY COUNT(*) DESC, notes.updatedAt DESC, other.noteId DESC LIMIT 3""")
    fun relatedIds(id: Long): Flow<List<Long>>

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM notes")
    suspend fun deleteAll(): Int

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): NoteEntity?

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<IndexedNote?>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun indexed(id: Long): IndexedNote?

    @Query("SELECT * FROM notes WHERE audioPath = :path LIMIT 1")
    suspend fun findRecording(path: String): NoteEntity?

    /** All notes newest-created first (History order). */
    @Transaction
    @Query("SELECT * FROM notes ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<IndexedNote>>

    @Query("SELECT * FROM notes ORDER BY createdAt DESC, id DESC")
    suspend fun getAll(): List<NoteEntity>

    /** Most recently modified notes first (Home "recent" order). */
    @Transaction
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<IndexedNote>>

    /**
     * Title/body/keyword substring search. `instr` is literal (no LIKE wildcards), so % and _ in user
     * input match themselves; lower() gives ASCII case-insensitive matching. An empty query
     * returns all notes newest-modified first.
     */
    @Transaction
    @Query(
        """
        SELECT * FROM notes
        WHERE :query = ''
           OR instr(lower(title), lower(:query)) > 0
           OR id IN (SELECT noteId FROM note_keywords WHERE instr(lower(term), lower(:query)) > 0)
           OR instr(lower(content), lower(:query)) > 0
        ORDER BY updatedAt DESC, id DESC
        """,
    )
    fun observeSearch(query: String): Flow<List<IndexedNote>>

    @Query("SELECT COUNT(*) FROM notes")
    suspend fun count(): Int
}
