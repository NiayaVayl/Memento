package com.memento.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.memento.data.dao.NoteDao
import com.memento.data.entity.NoteEntity

/**
 * Local-only Room database. Version 1 exports its schema to `app/schemas/` (see KSP
 * `room.schemaLocation`); future schema changes must add explicit migrations rather than relying
 * on destructive recreation.
 */
@Database(
    entities = [NoteEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao

    companion object {
        const val DATABASE_NAME = "memento.db"

        fun create(context: Context, name: String = DATABASE_NAME): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                name,
            ).build()
    }
}
