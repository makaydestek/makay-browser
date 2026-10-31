package com.makay.browser.browser

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import com.makay.browser.data.db.BrowserDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BrowsingDataCleaner {

    suspend fun clearAll(context: Context, includeHistory: Boolean, includeDownloadsMeta: Boolean) {
        withContext(Dispatchers.Main) {
            CookieManager.getInstance().apply {
                removeAllCookies(null)
                flush()
            }
            WebStorage.getInstance().deleteAllData()
            // Geçici WebView ile önbellek temizliği
            runCatching {
                WebView(context.applicationContext).apply {
                    clearCache(true)
                    clearFormData()
                    clearHistory()
                    destroy()
                }
            }
        }
        withContext(Dispatchers.IO) {
            val db = BrowserDatabase.get(context)
            if (includeHistory) {
                db.history().clearNormal()
                db.history().clearSecret()
            }
            if (includeDownloadsMeta) {
                db.clearAllDownloads()
            }
        }
    }

    fun clearCookiesOnly() {
        CookieManager.getInstance().apply {
            removeAllCookies(null)
            flush()
        }
    }

    fun clearCache(context: Context) {
        runCatching {
            WebView(context.applicationContext).apply {
                clearCache(true)
                destroy()
            }
        }
        context.cacheDir.deleteRecursively()
        context.cacheDir.mkdirs()
    }
}
