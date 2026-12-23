package com.memento.data.repository

import com.memento.data.entity.NoteEntity
import com.memento.data.entity.IndexedNote
import com.memento.domain.model.Note

internal fun NoteEntity.toDomain(): Note = Note(
    id = id,
    title = title,
    content = content,
    audioPath = audioPath,
    createdAt = createdAt,
    updatedAt = updatedAt,
    durationMs = duration,
    language = language,
    aiTitle = aiTitle,
    manual = manual,
)

internal fun Note.toEntity(): NoteEntity = NoteEntity(
    id = id,
    title = title,
    content = content,
    audioPath = audioPath,
    createdAt = createdAt,
    updatedAt = updatedAt,
    duration = durationMs,
    language = language,
    aiTitle = aiTitle,
    manual = manual,
)

internal fun IndexedNote.toDomain(): Note = note.toDomain().copy(
    keywords = tags.sortedBy { it.position }.map { it.term },
)
