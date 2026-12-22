package com.memento.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.memento.data.entity.NoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity): Int

    // Only attach a summary to the exact version read by the model. Never reorder the list.
    @Query(
        """UPDATE notes SET aiTitle = :summary
           WHERE id = :id AND content = :content AND title = :title AND updatedAt = :updatedAt
             AND aiTitle IS NULL""",
    )
    suspend fun attachSummary(id: Long, content: String, title: String, updatedAt: Long, summary: String): Int

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM notes")
    suspend fun deleteAll(): Int

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): NoteEntity?

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE audioPath = :path LIMIT 1")
    suspend fun findRecording(path: String): NoteEntity?

    /** All notes newest-created first (History order). */
    @Query("SELECT * FROM notes ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY createdAt DESC, id DESC")
    suspend fun getAll(): List<NoteEntity>

    /** Most recently modified notes first (Home "recent" order). */
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<NoteEntity>>

    /**
     * Title/body substring search. `instr` is literal (no LIKE wildcards), so % and _ in user
     * input match themselves; lower() gives ASCII case-insensitive matching. An empty query
     * returns all notes newest-modified first.
     */
    @Query(
        """
        SELECT * FROM notes
        WHERE :query = ''
           OR instr(lower(title), lower(:query)) > 0
           OR instr(lower(aiTitle), lower(:query)) > 0
           OR instr(lower(content), lower(:query)) > 0
        ORDER BY updatedAt DESC, id DESC
        """,
    )
    fun observeSearch(query: String): Flow<List<NoteEntity>>

    @Query("SELECT COUNT(*) FROM notes")
    suspend fun count(): Int
}
