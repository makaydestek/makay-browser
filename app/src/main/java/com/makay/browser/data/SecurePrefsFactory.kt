package com.makay.browser.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File

/**
 * EncryptedSharedPreferences oluşturur; Keystore / AEAD bozulursa
 * dosyayı silip yeniden dener — uygulama açılışında çökme engellenir.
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
                Log.e(TAG, "Yeniden oluşturma başarısız ($fileName), düz prefs", t2)
                app.getSharedPreferences("${fileName}_fallback", Context.MODE_PRIVATE)
            }
        }
    }

    private fun build(app: Context, fileName: String): SharedPreferences {
        val master = MasterKey.Builder(app)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            app,
            fileName,
            master,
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
