package com.memento.data.database

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.memento.data.dao.NoteDao
import com.memento.data.entity.NoteEntity
import com.memento.data.entity.KeywordEntity

/** v3 adds only nullable metadata and a child table. No destructive fallback. */
@Database(
    entities = [NoteEntity::class, KeywordEntity::class],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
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
