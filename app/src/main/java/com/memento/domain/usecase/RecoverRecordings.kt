package com.memento.domain.usecase

import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import com.memento.speech.audio.PcmWavWriter
import com.memento.speech.audio.RecordingDraft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Resume interrupted opt-in saves. Re-running after a crash between INSERT and unlink is safe. */
class RecoverRecordings(private val repository: NoteRepository, private val directory: File) {
    data class Result(val latestId: Long? = null, val failed: Boolean = false)

    suspend operator fun invoke(): Result = withContext(Dispatchers.IO) {
        lock.withLock {
            var latest: Long? = null
            var failed = false
            for (draft in RecordingDraft.pending(directory)) {
                try {
                    val file = draft.file
                    if (!file.exists() || (file.isFile && file.length() <= PcmWavWriter.HEADER_BYTES)) {
                        if (!file.exists() || file.delete()) draft.complete()
                        continue
                    }
                    val duration = PcmWavWriter(file).repairDurationMs()
                    val existing = repository.findRecording(file.absolutePath)
                    latest = if (existing == null) {
                        repository.insertNote(
                            Note(
                                title = RECOVERED_TITLE, content = "", audioPath = file.absolutePath,
                                createdAt = draft.createdAt, updatedAt = System.currentTimeMillis(),
                                durationMs = duration, language = draft.language,
                            ),
                        )
                    } else {
                        if (existing.durationMs != duration) {
                            check(repository.updateNote(existing.copy(durationMs = duration)))
                        }
                        existing.id
                    }
                    draft.complete()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Never discard the original or clear its marker on a failed repair/DB write.
                    failed = true
                }
            }
            Result(latest, failed)
        }
    }

    companion object {
        const val RECOVERED_TITLE = "中断的录音"
        private val lock = Mutex()
    }
}
