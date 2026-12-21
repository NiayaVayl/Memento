package com.memento.data.database

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.memento.data.dao.NoteDao
import com.memento.data.entity.NoteEntity

/** v2 adds a nullable, derived heading. v1 titles and note content are preserved. */
@Database(
    entities = [NoteEntity::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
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
