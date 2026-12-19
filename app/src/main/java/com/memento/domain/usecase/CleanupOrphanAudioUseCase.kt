package com.memento.domain.usecase

import com.memento.domain.repository.NoteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.io.File

/**
 * Removes orphaned app-private recording files (for example a WAV whose recording was killed
 * before its note could be saved). Only files directly inside [audioDirectory] that are not
 * referenced by any stored note are deleted; referenced files and anything outside the directory
 * are left untouched.
 */
class CleanupOrphanAudioUseCase(
    private val repository: NoteRepository,
    private val audioDirectory: File,
) {
    suspend operator fun invoke(): Result<Int> {
        return try {
            if (!audioDirectory.isDirectory) return Result.success(0)
            val referenced = repository.observeNotes().first()
                .mapNotNull { it.audioPath }
                .mapNotNull { path -> runCatching { File(path).canonicalPath }.getOrNull() }
                .toSet()
            val root = runCatching { audioDirectory.canonicalFile }.getOrNull() ?: return Result.success(0)
            val files = root.listFiles().orEmpty()
            var deleted = 0
            for (file in files) {
                if (!file.isFile) continue
                val canonical = runCatching { file.canonicalFile }.getOrNull() ?: continue
                if (canonical.parentFile?.path != root.path) continue
                if (canonical.path in referenced) continue
                if (runCatching { canonical.delete() }.getOrDefault(false)) deleted++
            }
            Result.success(deleted)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
}
