package com.memento.data.repository

import com.memento.data.entity.NoteEntity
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
)
