package com.makay.browser.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["url", "secretOnly"], unique = true)]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val folder: String = "Genel",
    val secretOnly: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** Klasör içi sıralama (küçük = üstte). */
    val position: Int = 0
)

@Entity(tableName = "history", indices = [Index("visitedAt"), Index("url")])
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis(),
    val secret: Boolean = false
)

@Entity(tableName = "quick_access", indices = [Index(value = ["url"], unique = true)])
data class QuickAccessEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val pinned: Boolean = false,
    val position: Int = 0,
    val visitCount: Int = 1,
    val lastVisit: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_pages")
data class SavedPageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val htmlPath: String,
    val secretOnly: Boolean = false,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tab_groups")
data class TabGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorArgb: Int = 0xFF3F8CFF.toInt(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val url: String,
    val localPath: String,
    val status: String,
    val bytesTotal: Long = 0,
    val createdAt: Long = System.currentTimeMillis()
)
