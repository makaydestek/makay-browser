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
        val app = context.applicationContext
        withContext(Dispatchers.Main) {
            if (includeCookies) {
                CookieManager.getInstance().apply {
                    removeAllCookies(null)
                    flush()
                }
                WebStorage.getInstance().deleteAllData()
                // O17: Havuz dışı boş bir WebView'daki clearHistory() hiçbir şeyi
                // temizlemiyordu — canlı WebView'ler ayrıca havuz üzerinden temizlenir.
                runCatching {
                    WebView(app).apply {
                        clearFormData()
                        destroy()
                    }
                }
            }
        }
        // O8: disk I/O ana thread'de ANR üretiyordu
        if (includeCache) clearCache(app)
        withContext(Dispatchers.IO) {
            val db = BrowserDatabase.get(app)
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

    /** O8: WebView işlemleri ana thread'de, disk silimi arka thread'de. */
    suspend fun clearCache(context: Context) {
        val app = context.applicationContext
        withContext(Dispatchers.Main) {
            runCatching {
                WebView(app).apply {
                    clearCache(true)
                    destroy()
                }
            }
        }
        withContext(Dispatchers.IO) {
            runCatching {
                app.cacheDir.deleteRecursively()
                app.cacheDir.mkdirs()
            }
        }
    }
}
