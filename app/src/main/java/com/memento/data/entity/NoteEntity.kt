package com.memento.data.entity

import androidx.room.Embedded
import androidx.room.ForeignKey
import androidx.room.Relation
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room row for a note (plan §27 schema). `duration` is the recording duration in milliseconds;
 * `audioPath` is reserved for optional original-audio saving and points into app-private storage.
 * Indexes cover the history (createdAt) and recent/search (updatedAt) orderings.
 */
@Entity(
    tableName = "notes",
    indices = [Index("createdAt"), Index("updatedAt")],
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val content: String,
    val audioPath: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val duration: Long,
    val language: String = "auto",
    val aiTitle: String? = null,
    val manual: Boolean? = null,
    val keywordVersion: Int? = null,
)

@Entity(
    tableName = "note_keywords",
    primaryKeys = ["noteId", "term"],
    indices = [Index("term")],
    foreignKeys = [ForeignKey(
        entity = NoteEntity::class,
        parentColumns = ["id"], childColumns = ["noteId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class KeywordEntity(val noteId: Long, val term: String, val position: Int)

data class IndexedNote(
    @Embedded val note: NoteEntity,
    @Relation(parentColumn = "id", entityColumn = "noteId") val tags: List<KeywordEntity>,
)
