package com.memento.domain.usecase

import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Auto-save for a single recording session (plan §28).
 *
 *  - [saveProgress] periodically persists confirmed text. The first non-blank progress creates
 *    one note; subsequent saves update that same row, so no duplicate notes are created.
 *  - [finish] persists the final text/duration into the same note (creating one if needed).
 *  - Blank progress is a no-op and never overwrites already saved text.
 *  - Failures are returned as [Result.failure] and keep the current note id so the caller can
 *    retry; drafts are never silently dropped.
 *  - Call [startNewSession] before a new recording to allocate a fresh note.
 *
 * Scheduling the periodic call belongs to the recording ViewModel (Phase 5); this class owns the
 * "same note" identity and atomic create-or-update behavior.
 */
class NoteAutoSaver(
    private val repository: NoteRepository,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val titleForContent: (String) -> String = NoteTitleGenerator::fromContent,
) {
    private val mutex = Mutex()
    private var currentNoteId: Long? = null

    suspend fun startNewSession() {
        mutex.withLock {
            currentNoteId = null
        }
    }

    /**
     * Saves confirmed text during recording. A blank [content] with no existing draft does not
     * create a row (returns success with `null`); if a draft exists it returns its id unchanged.
     */
    suspend fun saveProgress(
        content: String,
        durationMs: Long,
        language: String = Note.DEFAULT_LANGUAGE,
        audioPath: String? = null,
    ): Result<Long?> = mutex.withLock {
        if (content.isBlank()) {
            return@withLock Result.success(currentNoteId)
        }
        persist(content, titleForContent(content), durationMs, language, audioPath)
    }

    /**
     * Persists the final result. Creates a note even for empty content (title falls back to
     * [NoteTitleGenerator.DEFAULT_TITLE]); if a draft already exists, preserves its saved text
     * when [content] is blank and updates the same row.
     */
    suspend fun finish(
        content: String,
        durationMs: Long,
        language: String = Note.DEFAULT_LANGUAGE,
        audioPath: String? = null,
        titleOverride: String? = null,
    ): Result<Long> = mutex.withLock {
        val existing = currentNoteId?.let { id ->
            try {
                repository.getNote(id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                return@withLock Result.failure(error)
            }
        }
        val contentToSave = if (content.isBlank() && existing != null) existing.content else content
        val resolvedTitle = titleOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (content.isBlank() && existing != null) existing.title else titleForContent(contentToSave)
        persist(contentToSave, resolvedTitle, durationMs, language, audioPath)
            .mapCatching { id -> id ?: error("Auto-save did not produce a note id") }
    }

    private suspend fun persist(
        content: String,
        title: String,
        durationMs: Long,
        language: String,
        audioPath: String?,
    ): Result<Long?> {
        require(durationMs >= 0L) { "durationMs must be non-negative" }
        val timestamp = now()
        val id = currentNoteId
        return try {
            if (id == null) {
                val newId = repository.insertNote(
                    Note(
                        title = title,
                        manual = title == RecoverRecordings.RECOVERED_TITLE,
                        content = content,
                        audioPath = audioPath,
                        createdAt = timestamp,
                        updatedAt = timestamp,
                        durationMs = durationMs,
                        language = language,
                    ),
                )
                currentNoteId = newId
                Result.success(newId)
            } else {
                val existing = repository.getNote(id)
                if (existing == null) {
                    currentNoteId = null
                    return Result.failure(IllegalStateException("Draft note $id no longer exists"))
                }
                val updated = existing.copy(
                    title = title,
                    manual = title == RecoverRecordings.RECOVERED_TITLE,
                    content = content,
                    audioPath = audioPath ?: existing.audioPath,
                    updatedAt = timestamp,
                    durationMs = durationMs,
                    language = language,
                )
                if (!repository.updateNote(updated)) {
                    return Result.failure(IllegalStateException("Failed to update draft note $id"))
                }
                Result.success(id)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
}
