package com.makay.browser.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE secretOnly = :secret ORDER BY position ASC, createdAt DESC")
    fun observe(secret: Boolean): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE (title LIKE '%' || :q || '%' ESCAPE '\\' OR url LIKE '%' || :q || '%' ESCAPE '\\') AND secretOnly = :secret ORDER BY position ASC, createdAt DESC")
    fun search(q: String, secret: Boolean): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: BookmarkEntity): Long

    @Update
    suspend fun update(item: BookmarkEntity)

    @Delete
    suspend fun delete(item: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE url = :url AND secretOnly = :secret")
    suspend fun deleteByUrl(url: String, secret: Boolean)

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE url = :url AND secretOnly = :secret)")
    suspend fun exists(url: String, secret: Boolean): Boolean

    @Query("SELECT * FROM bookmarks WHERE url = :url AND secretOnly = :secret LIMIT 1")
    suspend fun find(url: String, secret: Boolean): BookmarkEntity?

    @Query("SELECT COALESCE(MAX(position), -1) FROM bookmarks WHERE secretOnly = :secret AND folder = :folder")
    suspend fun maxPosition(secret: Boolean, folder: String): Int

    @Query("UPDATE bookmarks SET folder = :folder WHERE id = :id")
    suspend fun setFolder(id: Long, folder: String)

    @Query("UPDATE bookmarks SET folder = :folder WHERE id IN (:ids)")
    suspend fun setFolderForIds(ids: List<Long>, folder: String)

    @Query("UPDATE bookmarks SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int)

    @Query("DELETE FROM bookmarks WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("UPDATE bookmarks SET folder = :newFolder WHERE folder = :oldFolder AND secretOnly = :secret")
    suspend fun renameFolder(oldFolder: String, newFolder: String, secret: Boolean)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history WHERE secret = 0 AND visitedAt >= :since ORDER BY visitedAt DESC LIMIT :limit")
    fun observeRecent(since: Long, limit: Int = 500): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history WHERE secret = 0 AND (title LIKE '%' || :q || '%' ESCAPE '\\' OR url LIKE '%' || :q || '%' ESCAPE '\\') ORDER BY visitedAt DESC LIMIT 200")
    fun search(q: String): Flow<List<HistoryEntity>>

    @Insert
    suspend fun insert(item: HistoryEntity): Long

    @Query("DELETE FROM history WHERE secret = 0")
    suspend fun clearNormal()

    @Query("DELETE FROM history WHERE secret = 1")
    suspend fun clearSecret()

    @Query("DELETE FROM history WHERE visitedAt < :before")
    suspend fun pruneOlderThan(before: Long)

    @Query("DELETE FROM history WHERE visitedAt BETWEEN :from AND :to AND secret = 0")
    suspend fun deleteRange(from: Long, to: Long)

    /** O23: Filtreli/aramalı temizleme — yalnız görünen kayıtlar silinir. */
    @Query("DELETE FROM history WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    /** Adres çubuğu önerisi: bu adrese ait tüm normal geçmiş kayıtları silinir. */
    @Query("DELETE FROM history WHERE url = :url AND secret = 0")
    suspend fun deleteByUrl(url: String)
}

@Dao
interface QuickAccessDao {
    @Query("SELECT * FROM quick_access ORDER BY position ASC, pinned DESC, title COLLATE NOCASE ASC LIMIT 24")
    fun observe(): Flow<List<QuickAccessEntity>>

    @Query("SELECT * FROM quick_access ORDER BY position ASC, id ASC")
    suspend fun listAll(): List<QuickAccessEntity>

    @Query("SELECT COALESCE(MAX(position), -1) FROM quick_access")
    suspend fun maxPosition(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: QuickAccessEntity): Long

    @Query("SELECT * FROM quick_access WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): QuickAccessEntity?

    @Update
    suspend fun update(item: QuickAccessEntity)

    @Delete
    suspend fun delete(item: QuickAccessEntity)
}

@Dao
interface SavedPageDao {
    @Query("SELECT * FROM saved_pages WHERE secretOnly = :secret ORDER BY savedAt DESC")
    fun observe(secret: Boolean): Flow<List<SavedPageEntity>>

    @Insert
    suspend fun insert(item: SavedPageEntity): Long

    @Delete
    suspend fun delete(item: SavedPageEntity)
}

@Dao
interface TabGroupDao {
    @Query("SELECT * FROM tab_groups ORDER BY createdAt DESC")
    fun observe(): Flow<List<TabGroupEntity>>

    @Insert
    suspend fun insert(item: TabGroupEntity): Long

    @Update
    suspend fun update(item: TabGroupEntity)

    @Delete
    suspend fun delete(item: TabGroupEntity)
}

@Dao
interface DownloadDao {
    @Query("SELECT EXISTS(SELECT 1 FROM downloads WHERE fileName = :name AND status NOT LIKE 'failed:%' AND status NOT LIKE 'unknown:%')")
    suspend fun inUse(name: String): Boolean

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observe(): Flow<List<DownloadEntity>>

    @Insert
    suspend fun insert(item: DownloadEntity): Long

    @Update
    suspend fun update(item: DownloadEntity)

    @Delete
    suspend fun delete(item: DownloadEntity)

    @Query("DELETE FROM downloads")
    suspend fun clearAll()
}
