package com.makay.browser.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BookmarkEntity::class,
        HistoryEntity::class,
        QuickAccessEntity::class,
        SavedPageEntity::class,
        TabGroupEntity::class,
        DownloadEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class BrowserDatabase : RoomDatabase() {
    abstract fun bookmarks(): BookmarkDao
    abstract fun history(): HistoryDao
    abstract fun quickAccess(): QuickAccessDao
    abstract fun savedPages(): SavedPageDao
    abstract fun tabGroups(): TabGroupDao
    abstract fun downloads(): DownloadDao

    suspend fun clearAllDownloads() = downloads().clearAll()

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE quick_access ADD COLUMN position INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        @Volatile private var instance: BrowserDatabase? = null

        fun get(context: Context): BrowserDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BrowserDatabase::class.java,
                    "makay_browser.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
