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

    fun create(context: Context, fileName: String): SharedPreferences {
        val app = context.applicationContext
        return try {
            build(app, fileName)
        } catch (t: Throwable) {
            Log.e(TAG, "Encrypted prefs bozuldu ($fileName), sıfırlanıyor", t)
            wipe(app, fileName)
            try {
                build(app, fileName)
            } catch (t2: Throwable) {
                Log.e(TAG, "Yeniden oluşturma başarısız ($fileName), bellek içi prefs", t2)
                MemorySharedPreferences()
            }
        }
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
