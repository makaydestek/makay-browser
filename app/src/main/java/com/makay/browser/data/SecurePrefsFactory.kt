package com.makay.browser.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * EncryptedSharedPreferences oluşturur; Keystore / AEAD bozulursa
 * dosyayı silip yeniden dener. Düz metin prefs'e düşmez.
 */
object SecurePrefsFactory {

    private const val TAG = "SecurePrefs"
    private const val MAX_FALLBACKS = 3

    fun create(context: Context, fileName: String): SharedPreferences {
        val app = context.applicationContext
        return try {
            val ok = build(app, fileName)
            resetFallback(app, fileName)
            ok
        } catch (first: Throwable) {
            // O20: Her hata veri kaybı üretmez — Keystore/IO hataları geçici olabilir.
            // Önce bir kez daha dene; dosya yalnız kalıcı olarak açılamıyorsa silinsin.
            val retry = runCatching { build(app, fileName) }
            if (retry.isSuccess) {
                Log.w(TAG, "Encrypted prefs ilk denemede açılamadı ($fileName), yeniden denemede açıldı")
                resetFallback(app, fileName)
                return retry.getOrThrow()
            }
            val second = retry.exceptionOrNull() ?: first
            val attempts = incrementFallback(app, fileName)
            // Gerçek şifreleme bozulması ya da üst üste 3 başarısız açılış:
            // o zaman dosya sıfırlanır (tek seferlik Keystore hatası asla silmez).
            if (looksLikeCorruption(second) || attempts >= MAX_FALLBACKS) {
                Log.e(TAG, "Encrypted prefs açılamadı ($fileName), sıfırlanıyor (deneme=$attempts)", second)
                wipe(app, fileName)
                resetFallback(app, fileName)
            } else {
                Log.e(TAG, "Encrypted prefs açılamadı ($fileName); dosya KORUNUYOR, bellek içi prefs", second)
                return MemorySharedPreferences()
            }
            try {
                build(app, fileName)
            } catch (t2: Throwable) {
                Log.e(TAG, "Yeniden oluşturma başarısız ($fileName), bellek içi prefs", t2)
                MemorySharedPreferences()
            }
        }
    }

    /** Yalnız şifreleme/çözme bozulmaları dosyayı silmeyi hak eder. */
    private fun looksLikeCorruption(t: Throwable): Boolean {
        var c: Throwable? = t
        var depth = 0
        while (c != null && depth < 6) {
            if (c is javax.crypto.AEADBadTagException ||
                c is javax.crypto.BadPaddingException ||
                c is java.security.cert.CertificateException
            ) return true
            val msg = c.message.orEmpty()
            if (msg.contains("decrypt", true) ||
                msg.contains("bad tag", true) ||
                msg.contains("encode", true) ||
                msg.contains("decode", true)
            ) return true
            c = c.cause
            depth++
        }
        return false
    }

    private fun fallbackPrefs(app: Context): SharedPreferences =
        runCatching {
            app.getSharedPreferences("secure_prefs_fallback", Context.MODE_PRIVATE)
        }.getOrNull() ?: MemorySharedPreferences()

    private fun incrementFallback(app: Context, fileName: String): Int {
        val p = fallbackPrefs(app)
        val next = runCatching { p.getInt(fileName, 0) }.getOrDefault(0) + 1
        runCatching { p.edit().putInt(fileName, next).apply() }
        return next
    }

    private fun resetFallback(app: Context, fileName: String) {
        runCatching { fallbackPrefs(app).edit().remove(fileName).apply() }
    }

    private fun build(app: Context, fileName: String): SharedPreferences {
        val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        return EncryptedSharedPreferences.create(
            fileName,
            masterKeyAlias,
            app,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun wipe(app: Context, fileName: String) {
        runCatching {
            app.getSharedPreferences(fileName, Context.MODE_PRIVATE)
                .edit().clear().commit()
        }
        val dir = File(app.applicationInfo.dataDir, "shared_prefs")
        listOf("$fileName.xml", "$fileName.bak").forEach { name ->
            runCatching { File(dir, name).delete() }
        }
    }
}

/** Hassas veri için düz prefs yerine süreç içi yedek (yeniden başlatmada boşalır). */
private class MemorySharedPreferences : SharedPreferences {
    private val map = ConcurrentHashMap<String, Any?>()
    private val listeners = mutableSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()

    override fun getAll(): MutableMap<String, *> = HashMap(map)
    override fun getString(key: String?, defValue: String?): String? =
        map[key] as? String ?: defValue
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? {
        @Suppress("UNCHECKED_CAST")
        return (map[key] as? Set<String>)?.toMutableSet() ?: defValues
    }
    override fun getInt(key: String?, defValue: Int): Int = map[key] as? Int ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = map[key] as? Long ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = map[key] as? Float ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean =
        map[key] as? Boolean ?: defValue
    override fun contains(key: String?): Boolean = map.containsKey(key)
    override fun edit(): SharedPreferences.Editor = EditorImpl()
    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) {
        if (listener != null) listeners += listener
    }
    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) {
        if (listener != null) listeners -= listener
    }

    private inner class EditorImpl : SharedPreferences.Editor {
        private val pending = LinkedHashMap<String, Any?>()
        private var clearAll = false
        override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
        override fun putStringSet(key: String?, values: MutableSet<String>?) =
            apply { if (key != null) pending[key] = values?.toSet() }
        override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
        override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
        override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
        override fun putBoolean(key: String?, value: Boolean) =
            apply { if (key != null) pending[key] = value }
        override fun remove(key: String?) = apply { if (key != null) pending[key] = REMOVED }
        override fun clear() = apply { clearAll = true; pending.clear() }
        override fun commit(): Boolean {
            apply()
            return true
        }
        override fun apply() {
            val changed = mutableListOf<String>()
            if (clearAll) {
                changed += map.keys
                map.clear()
                clearAll = false
            }
            pending.forEach { (k, v) ->
                if (v === REMOVED) map.remove(k) else map[k] = v
                changed += k
            }
            pending.clear()
            changed.forEach { key ->
                listeners.forEach { it.onSharedPreferenceChanged(this@MemorySharedPreferences, key) }
            }
        }
    }

    private companion object {
        private val REMOVED = Any()
    }
}
