package com.memento.data.title

import android.content.res.AssetManager
import android.util.Log
import com.memento.data.dao.NoteDao
import com.memento.domain.model.Note
import com.memento.domain.usecase.NoteTitleGenerator
import com.memento.domain.usecase.SemanticTitle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Debounce independently of saving. A summary may finish after the editor has closed. */
internal class TitleSummarizer(private val assets: AssetManager, private val dao: NoteDao) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val gate = Mutex()
    private val jobs = mutableMapOf<Long, Job>()

    @Synchronized
    fun request(note: Note) {
        jobs.remove(note.id)?.cancel()
        if (note.aiTitle != null || !NoteTitleGenerator.isLong(note.content) ||
            NoteTitleGenerator.manualTitle(note.title, note.content) != null
        ) return
        val job = scope.launch {
            delay(850)
            try {
                gate.withLock {
                    val row = dao.getById(note.id) ?: return@withLock
                    if (row.content != note.content || row.title != note.title || row.aiTitle != null) return@withLock
                    val summary = BgeEncoder(assets).use { SemanticTitle(it::encode).summarize(note.content) }
                    if (summary != null) {
                        dao.attachSummary(note.id, note.content, note.title, note.updatedAt, summary)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Keep the immediate rule-based heading. No note text in logs.
                Log.w("TitleSummarizer", "Offline summary unavailable: " + error.javaClass.simpleName)
            } catch (_: LinkageError) {
                Log.w("TitleSummarizer", "Native inference unavailable")
            }
        }
        jobs[note.id] = job
        job.invokeOnCompletion { synchronized(this) { jobs.remove(note.id, job) } }
    }
}
