package com.makay.browser.account

import android.content.Context
import com.google.gson.Gson
import com.makay.browser.data.db.BookmarkEntity
import com.makay.browser.data.db.BrowserDatabase
import com.makay.browser.data.db.HistoryEntity
import com.makay.browser.data.db.QuickAccessEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Makay hesap / senkron iskeleti.
 * Yerel yedek dosyası üretir; bulut uç noktası eklendiğinde aynı şema kullanılır.
 */
class MakayAccountRepository(context: Context) {

    private val app = context.applicationContext
    private val db = BrowserDatabase.get(app)
    private val gson = Gson()

    data class SyncBundle(
        val email: String? = null,
        val bookmarks: List<BookmarkEntity>? = null,
        val history: List<HistoryEntity>? = null,
        val quickAccess: List<QuickAccessEntity>? = null,
        val exportedAt: Long = System.currentTimeMillis()
    )

    suspend fun exportLocalBackup(): File = withContext(Dispatchers.IO) {
        val out = File(app.filesDir, "makay_sync_backup.json")
        out.writeText(exportLocalBackupJson())
        out
    }

    suspend fun exportLocalBackupJson(): String = withContext(Dispatchers.IO) {
        val bookmarks = db.bookmarks().observe(false).first()
        val history = db.history().observeRecent(0, 5000).first()
        val qa = db.quickAccess().observe().first()
        gson.toJson(SyncBundle(bookmarks = bookmarks, history = history, quickAccess = qa))
    }

    suspend fun importLocalBackup(file: File): Boolean = withContext(Dispatchers.IO) {
        importLocalBackupJson(file.readText())
    }

    suspend fun importLocalBackupJson(json: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bundle = gson.fromJson(json, SyncBundle::class.java)
            require(bundle != null && (bundle.bookmarks != null || bundle.quickAccess != null))
            bundle.bookmarks.orEmpty().forEach { db.bookmarks().upsert(it.copy(id = 0)) }
            bundle.history.orEmpty().forEach { db.history().insert(it.copy(id = 0)) }
            bundle.quickAccess.orEmpty().forEach { db.quickAccess().upsert(it.copy(id = 0)) }
            true
        }.getOrDefault(false)
    }
}
