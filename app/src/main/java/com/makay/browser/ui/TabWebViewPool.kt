package com.makay.browser.ui

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import java.util.LinkedHashMap

/**
 * Sekme başına canlı WebView havuzu (LRU).
 * Aktif sekme görünür kalır; diğerleri GONE ile bellekte tutulur.
 * [maxLive] aşılınca en az kullanılan destroy edilir (önce Bundle kaydı).
 */
class TabWebViewPool(
    private val maxLive: Int = MAX_LIVE,
    private val onSaveState: (tabId: String, bundle: Bundle) -> Unit,
    private val onDestroyed: (tabId: String) -> Unit = {}
) {
    private val views = object : LinkedHashMap<String, WebView>(maxLive + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, WebView>?): Boolean {
            if (size <= maxLive || eldest == null) return false
            // Aktif sekme eldest olmasın diye çağıran trimExcept kullanır
            return false
        }
    }

    fun contains(tabId: String): Boolean = views.containsKey(tabId)

    /** O17: Geçmiş temizliği — havuzdaki tüm canlı WebView'lerin gezinme listesi. */
    fun all(): List<WebView> = views.values.toList()

    fun get(tabId: String): WebView? = views[tabId]

    fun put(tabId: String, webView: WebView) {
        views[tabId] = webView
        trimExcept(tabId)
    }

    fun touch(tabId: String) {
        views[tabId] // accessOrder günceller
    }

    fun showOnly(container: FrameLayout, tabId: String) {
        views.forEach { (id, wv) ->
            wv.visibility = if (id == tabId) View.VISIBLE else View.GONE
            if (wv.parent !== container) {
                (wv.parent as? ViewGroup)?.removeView(wv)
                if (wv.parent == null) {
                    container.addView(
                        wv,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            }
        }
        views[tabId]?.bringToFront()
        touch(tabId)
    }

    fun destroy(tabId: String) {
        val wv = views.remove(tabId) ?: return
        saveAndDestroy(tabId, wv)
    }

    /** Drops a WebView whose renderer exited; its state can no longer be trusted. */
    fun discard(tabId: String) {
        val wv = views.remove(tabId) ?: return
        runCatching {
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
        onDestroyed(tabId)
    }

    fun destroyMissing(openIds: Set<String>) {
        val stale = views.keys.filter { it !in openIds }.toList()
        stale.forEach { destroy(it) }
    }

    fun destroyAll() {
        val ids = views.keys.toList()
        ids.forEach { destroy(it) }
    }

    private fun trimExcept(keepId: String) {
        while (views.size > maxLive) {
            val victim = views.keys.firstOrNull { it != keepId } ?: break
            destroy(victim)
        }
    }

    private fun saveAndDestroy(tabId: String, wv: WebView) {
        runCatching {
            val bundle = Bundle()
            if (wv.saveState(bundle) != null) onSaveState(tabId, bundle)
            wv.stopLoading()
            wv.removeJavascriptInterface("MakayBridge")
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
        onDestroyed(tabId)
    }

    companion object {
        const val MAX_LIVE = 5
    }
}
