package com.makay.browser.password

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.makay.browser.data.SecurePrefsFactory
import java.util.UUID

data class SavedCredential(
    val id: String = UUID.randomUUID().toString(),
    val host: String,
    val username: String,
    val password: String,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Cihaz içi şifre yöneticisi — Android Keystore + EncryptedSharedPreferences.
 * Bulut / cihazlar arası senkron YOK.
 */
class PasswordVault private constructor(context: Context) {

    private val app = context.applicationContext
    private val gson = Gson()
    private val prefs by lazy { SecurePrefsFactory.create(app, "makay_password_vault") }

    fun listAll(): List<SavedCredential> = load().entries

    /**
     * O21: Bozuk JSON'da `listAll()` boş döndüğü için sonraki `upsert` yeni kaydı
     * yazarken tüm kasayı sessizce siliyordu. Bozuk ham veri yedek anahtarına
     * taşınır; anahtar böylece bilinçsizce boşaltılmaz.
     */
    private fun load(): LoadResult {
        val raw = runCatching { prefs.getString(KEY, null) }.getOrNull()
        if (raw.isNullOrBlank()) return LoadResult(emptyList(), corrupt = false)
        return try {
            val type = object : TypeToken<List<SavedCredential>>() {}.type
            val parsed = gson.fromJson<List<SavedCredential>>(raw, type)
            if (parsed == null && raw.trim() != "null") throw IllegalStateException("bozuk liste")
            LoadResult(parsed.orEmpty().sortedByDescending { it.updatedAt }, corrupt = false)
        } catch (t: Throwable) {
            quarantine(raw)
            LoadResult(emptyList(), corrupt = true)
        }
    }

    /** Bozuk yükü yedek anahtarına kopyala (ilk yedek korunur). */
    private fun quarantine(raw: String) {
        runCatching {
            if (prefs.getString(BACKUP_KEY, null).isNullOrBlank()) {
                prefs.edit().putString(BACKUP_KEY, raw).apply()
            }
        }
    }

    /** Kullanıcı "yedekten geri yükle" diyebilsin diye karantina verisi okunur. */
    fun quarantinedRaw(): String? =
        runCatching { prefs.getString(BACKUP_KEY, null) }.getOrNull()?.takeIf { it.isNotBlank() }

    fun findForUrl(url: String): List<SavedCredential> {
        val host = runCatching { Uri.parse(url).host?.lowercase()?.removePrefix("www.") }
            .getOrNull() ?: return emptyList()
        return listAll().filter {
            val h = it.host.lowercase().removePrefix("www.")
            host == h || host.endsWith(".$h") || h.endsWith(".$host")
        }
    }

    fun upsert(cred: SavedCredential) {
        runCatching {
            val host = cred.host.lowercase().removePrefix("www.").trim()
            val cleaned = cred.copy(host = host, username = cred.username.trim())
            val next = load().entries
                .filterNot {
                    it.id == cleaned.id ||
                        (it.host == cleaned.host && it.username.equals(cleaned.username, true))
                }
                .toMutableList()
            next.add(cleaned)
            prefs.edit().putString(KEY, gson.toJson(next)).apply()
        }
    }

    fun delete(id: String) {
        runCatching {
            val next = load().entries.filterNot { it.id == id }
            prefs.edit().putString(KEY, gson.toJson(next)).apply()
        }
    }

    fun clearAll() {
        runCatching { prefs.edit().remove(KEY).remove(BACKUP_KEY).apply() }
    }

    private data class LoadResult(val entries: List<SavedCredential>, val corrupt: Boolean)

    companion object {
        private const val KEY = "entries"
        private const val BACKUP_KEY = "entries_quarantine"

        @Volatile private var instance: PasswordVault? = null
        fun get(context: Context): PasswordVault =
            instance ?: synchronized(this) {
                instance ?: PasswordVault(context.applicationContext).also { instance = it }
            }
    }
}
