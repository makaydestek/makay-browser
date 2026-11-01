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

    fun listAll(): List<SavedCredential> {
        return runCatching {
            val raw = prefs.getString(KEY, "[]") ?: "[]"
            val type = object : TypeToken<List<SavedCredential>>() {}.type
            gson.fromJson<List<SavedCredential>>(raw, type).orEmpty()
                .sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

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
            val next = listAll()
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
            val next = listAll().filterNot { it.id == id }
            prefs.edit().putString(KEY, gson.toJson(next)).apply()
        }
    }

    fun clearAll() {
        runCatching { prefs.edit().remove(KEY).apply() }
    }

    companion object {
        private const val KEY = "entries"

        @Volatile private var instance: PasswordVault? = null
        fun get(context: Context): PasswordVault =
            instance ?: synchronized(this) {
                instance ?: PasswordVault(context.applicationContext).also { instance = it }
            }
    }
}
