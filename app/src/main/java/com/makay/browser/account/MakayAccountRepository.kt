package com.makay.browser.account

import android.content.Context
import com.google.gson.Gson
import com.makay.browser.data.BrowserPreferences
import com.makay.browser.data.db.BookmarkEntity
import com.makay.browser.data.db.BrowserDatabase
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
    private val prefs = BrowserPreferences.get(app)
    private val db = BrowserDatabase.get(app)
    private val gson = Gson()

    data class SyncBundle(
        val email: String,
        val bookmarks: List<BookmarkEntity>,
        val quickAccess: List<QuickAccessEntity>,
        val exportedAt: Long = System.currentTimeMillis()
    )

    fun signIn(email: String) {
        prefs.setAccountEmail(email.trim())
        prefs.setSyncEnabled(true)
    }

    fun signOut() {
        prefs.setAccountEmail("")
        prefs.setSyncEnabled(false)
    }

    suspend fun exportLocalBackup(): File = withContext(Dispatchers.IO) {
        val bookmarks = db.bookmarks().observe(false).first()
        val qa = db.quickAccess().observe().first()
        val bundle = SyncBundle(
            email = prefs.accountEmail.value,
            bookmarks = bookmarks,
            quickAccess = qa
        )
        val out = File(app.filesDir, "makay_sync_backup.json")
        out.writeText(gson.toJson(bundle))
        out
    }

    suspend fun importLocalBackup(file: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bundle = gson.fromJson(file.readText(), SyncBundle::class.java)
            bundle.bookmarks.forEach { db.bookmarks().upsert(it.copy(id = 0)) }
            bundle.quickAccess.forEach { db.quickAccess().upsert(it.copy(id = 0)) }
            if (bundle.email.isNotBlank()) prefs.setAccountEmail(bundle.email)
            true
        }.getOrDefault(false)
    }
}
