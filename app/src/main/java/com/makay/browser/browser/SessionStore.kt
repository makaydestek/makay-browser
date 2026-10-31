package com.makay.browser.browser

import android.content.Context
import com.google.gson.Gson

/** Açık sekmeleri kalıcı saklar (gizli mod hariç). */
class SessionStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("browser_session", Context.MODE_PRIVATE)
    private val gson = Gson()

    data class SavedTab(
        val id: String,
        val title: String,
        val url: String,
        val groupId: Long? = null,
        val desktopMode: Boolean = false
    )

    data class SavedSession(
        val tabs: List<SavedTab>,
        val activeTabId: String
    )

    fun save(tabs: List<BrowserTab>, activeTabId: String, secretMode: Boolean) {
        if (secretMode) {
            // Gizli oturum diske yazılmaz
            return
        }
        val payload = SavedSession(
            tabs = tabs.filterNot { it.isSecret }.map {
                SavedTab(it.id, it.title, it.url, it.groupId, it.desktopMode)
            }.ifEmpty { listOf(SavedTab(id = "home", title = "Yeni sekme", url = "")) },
            activeTabId = activeTabId
        )
        prefs.edit().putString(KEY, gson.toJson(payload)).apply()
    }

    fun load(): SavedSession? {
        val raw = prefs.getString(KEY, null) ?: return null
        return runCatching {
            gson.fromJson(raw, SavedSession::class.java)
        }.getOrNull()?.takeIf { it.tabs.isNotEmpty() }
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    companion object {
        private const val KEY = "session_v1"
    }
}
