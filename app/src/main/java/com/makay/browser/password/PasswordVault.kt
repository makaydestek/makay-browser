package com.makay.browser.password

import android.content.Context
import android.net.Uri
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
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
    private val prefs by lazy {
        val master = MasterKey.Builder(app)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            app,
            "makay_password_vault",
            master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun listAll(): List<SavedCredential> {
        val raw = prefs.getString(KEY, "[]") ?: "[]"
        val type = object : TypeToken<List<SavedCredential>>() {}.type
        return runCatching { gson.fromJson<List<SavedCredential>>(raw, type) }
            .getOrDefault(emptyList())
            .sortedByDescending { it.updatedAt }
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

    fun delete(id: String) {
        val next = listAll().filterNot { it.id == id }
        prefs.edit().putString(KEY, gson.toJson(next)).apply()
    }

    fun clearAll() {
        prefs.edit().remove(KEY).apply()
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
