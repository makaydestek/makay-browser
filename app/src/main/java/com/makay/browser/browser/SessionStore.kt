package com.makay.browser.browser

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName

/** Açık sekmeleri kalıcı saklar (gizli mod hariç). */
class SessionStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("browser_session", Context.MODE_PRIVATE)
    private val gson = Gson()

    data class SavedTab(
        @SerializedName("id") val id: String = "",
        @SerializedName("title") val title: String = "",
        @SerializedName("url") val url: String = "",
        @SerializedName("groupId") val groupId: Long? = null,
        @SerializedName("desktopMode") val desktopMode: Boolean = false
    )

    data class SavedSession(
        @SerializedName("tabs") val tabs: List<SavedTab>? = null,
        @SerializedName("activeTabId") val activeTabId: String = ""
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
            val session = gson.fromJson(raw, SavedSession::class.java) ?: return@runCatching null
            val tabs = session.tabs
                ?.mapNotNull { tab ->
                    if (tab.id.isBlank()) null
                    else tab.copy(
                        title = tab.title.ifBlank { "Sekme" },
                        url = tab.url.orEmpty()
                    )
                }
                ?.takeIf { it.isNotEmpty() }
                ?: return@runCatching null
            session.copy(tabs = tabs)
        }.getOrElse {
            clear()
            null
        }
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    companion object {
        private const val KEY = "session_v1"
    }
}
