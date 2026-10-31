package com.makay.browser.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookmarkEntity::class,
        HistoryEntity::class,
        QuickAccessEntity::class,
        SavedPageEntity::class,
        TabGroupEntity::class,
        DownloadEntity::class
    ],
    version = 1,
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
        @Volatile private var instance: BrowserDatabase? = null

        fun get(context: Context): BrowserDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BrowserDatabase::class.java,
                    "makay_browser.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}
