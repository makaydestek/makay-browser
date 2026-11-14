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
    version = 4,
    // D16: Şema dışa aktarımı açık — migration'lar şema dosyasıyla
    // doğrulanabilir (schemas/ altına JSON yazılır).
    exportSchema = true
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

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bookmarks_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        url TEXT NOT NULL,
                        folder TEXT NOT NULL,
                        secretOnly INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO bookmarks_new (id, title, url, folder, secretOnly, createdAt)
                    SELECT id, title, url, folder, secretOnly, createdAt FROM bookmarks
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE bookmarks")
                db.execSQL("ALTER TABLE bookmarks_new RENAME TO bookmarks")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_bookmarks_url_secretOnly ON bookmarks(url, secretOnly)"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE bookmarks ADD COLUMN position INTEGER NOT NULL DEFAULT 0"
                )
                // Mevcut kayıtları createdAt sırasıyla konumlandır (eski → üstte sabit kalsın)
                db.execSQL(
                    """
                    UPDATE bookmarks SET position = (
                        SELECT COUNT(*) FROM bookmarks AS b2
                        WHERE b2.secretOnly = bookmarks.secretOnly
                          AND b2.folder = bookmarks.folder
                          AND (b2.createdAt > bookmarks.createdAt
                               OR (b2.createdAt = bookmarks.createdAt AND b2.id > bookmarks.id))
                    )
                    """.trimIndent()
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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
