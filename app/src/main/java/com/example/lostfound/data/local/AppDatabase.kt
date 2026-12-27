package com.example.lostfound.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The app's local database and the screens' single source of truth. Version 1; its schema is exported to
 * app/schemas. A schema change needs a new version and a Migration.
 */
@Database(entities = [ItemEntity::class, SyncMarkEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun itemDao(): ItemDao

    companion object {
        const val NAME = "lost-found.db"

        fun create(context: Context, name: String = NAME): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name).build()
    }
}
