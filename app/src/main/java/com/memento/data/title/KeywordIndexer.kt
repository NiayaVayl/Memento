package com.memento.data.title

import android.content.res.AssetManager
import android.util.Log
import com.memento.data.dao.NoteDao
import com.memento.data.entity.NoteEntity
import com.memento.domain.usecase.KeywordExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Room is the durable queue. Run one note at a time while the app is active and not recording. */
internal class KeywordIndexer(private val dao: NoteDao, private val assets: AssetManager) {
    suspend fun run(priority: Long) = withContext(Dispatchers.Default) {
        var encoder: BgeEncoder? = null
        val extractor = KeywordExtractor { text ->
            (encoder ?: BgeEncoder(assets).also { encoder = it }).encode(text)
        }
        // Only retry fallback rows from earlier runs, at most once per foreground session.
        var cursor = 0L
        val failed = mutableSetOf<Long>()
        try {
            while (true) {
                try {
                    val pending = dao.nextPending(priority)
                    val row = pending.first() ?: dao.nextFallback(cursor)?.also { cursor = it.id }
                    if (row == null) {
                        encoder?.close()
                        encoder = null
                        pending.filterNotNull().first()
                        continue
                    }
                    if (row.id in failed && row.keywordVersion == 0) continue
                    delay(650)
                    if (dao.getById(row.id) != row) continue
                    if (!index(row, extractor)) failed.add(row.id)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    Log.w("KeywordIndexer", "Index deferred: " + e.javaClass.simpleName)
                    delay(10_000)
                }
            }
        } finally {
            encoder?.close()
        }
    }

    suspend fun index(row: NoteEntity, extractor: KeywordExtractor): Boolean {
        val semantic = try {
            extractor.extract(row.content)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: LinkageError) {
            null
        } catch (_: Exception) {
            null
        }
        if (semantic == null && row.keywordVersion == 0) return false
        val terms = semantic ?: KeywordExtractor().extract(row.content)
        currentCoroutineContext().ensureActive()
        dao.attachKeywords(row, terms, if (semantic == null) 0 else 1)
        return semantic != null
    }
}
