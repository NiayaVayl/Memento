package com.memento.domain.usecase

import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import kotlinx.coroutines.CancellationException

/**
 * Persists edits to an existing note (Phase 5 editors call this on a debounce for auto-save).
 * Keeps the original createdAt/audioPath/duration/language and advances updatedAt. A blank/null
 * title removes the visible heading.
 */
class EditNoteUseCase(
    private val repository: NoteRepository,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val titleForContent: (String) -> String = NoteTitleGenerator::fromContent,
) {
    suspend fun updateNote(noteId: Long, content: String, title: String? = null): Result<Note> {
        return try {
            val existing = repository.getNote(noteId)
                ?: return Result.failure(NoSuchElementException("Note $noteId not found"))
            val resolvedTitle = title?.trim()?.takeIf { it.isNotEmpty() } ?: titleForContent(content)
            val updated = existing.copy(
                title = resolvedTitle,
                manual = !title.isNullOrBlank(),
                keywords = if (content == existing.content) existing.keywords else emptyList(),
                content = content,
                updatedAt = now(),
            )
            if (!repository.updateNote(updated)) {
                Result.failure(IllegalStateException("Failed to update note $noteId"))
            } else {
                Result.success(updated)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
}
