package com.makay.browser.browser

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import com.makay.browser.data.db.BrowserDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BrowsingDataCleaner {

    suspend fun clearAll(
        context: Context,
        includeCookies: Boolean,
        includeHistory: Boolean,
        includeDownloadsMeta: Boolean,
        includeCache: Boolean = false
    ) {
        withContext(Dispatchers.Main) {
            if (includeCookies) {
                CookieManager.getInstance().apply {
                    removeAllCookies(null)
                    flush()
                }
                WebStorage.getInstance().deleteAllData()
            }
            if (includeCache || includeCookies) {
                runCatching {
                    WebView(context.applicationContext).apply {
                        if (includeCache) clearCache(true)
                        clearFormData()
                        if (includeHistory) clearHistory()
                        destroy()
                    }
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
