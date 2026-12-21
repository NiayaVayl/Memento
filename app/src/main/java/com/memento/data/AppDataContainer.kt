package com.memento.data

import android.content.Context
import com.memento.data.database.AppDatabase
import com.memento.data.preferences.RecognitionPreferences
import com.memento.data.repository.NoteRepositoryImpl
import com.memento.data.title.TitleSummarizer
import com.memento.domain.repository.NoteRepository
import java.io.File

/**
 * Manual dependency container for local data (no DI framework is part of this project).
 * Phase 5 ViewModels can receive [noteRepository]; the database is opened lazily on first use.
 * Audio files, when enabled, live under `filesDir/audio`.
 */
class AppDataContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.create(appContext) }

    /** App-private directory that owns optional saved recordings (deleted with their notes). */
    val audioDirectory: File by lazy { File(appContext.filesDir, AUDIO_DIRECTORY) }

    val noteRepository: NoteRepository by lazy {
        NoteRepositoryImpl(
            dao = database.noteDao(),
            audioDirectory = audioDirectory,
        )
    }

    internal val titleSummarizer by lazy { TitleSummarizer(appContext.assets, database.noteDao()) }

    val recognitionPreferences: RecognitionPreferences by lazy {
        RecognitionPreferences(appContext)
    }

    companion object {
        const val AUDIO_DIRECTORY = "audio"
    }
}
