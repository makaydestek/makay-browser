package com.makay.browser.vpn

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File

/**
 * WireGuard yönetimi — Android'de en yaygın ve doğru yöntem.
 *
 * GoodbyeDPI-Turkey yalnızca Windows + yönetici + WinDivert ile çalışır;
 * Android'e taşınamaz. Android karşılığı yerel VpnService + WireGuard tünelidir.
 *
 * Bağlantı: resmi WireGuard uygulamasına .conf aktarımı (en güvenilir / en çok kullanılan).
 * Yerleşik go-tunnel NDK gömme sonraki sürümde eklenebilir.
 */
class WireGuardManager(context: Context) {

    private val app = context.applicationContext

    private val prefs by lazy {
        val master = MasterKey.Builder(app)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            app,
            "makay_wg_secure",
            master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun saveConfig(confText: String): WireGuardConfig {
        val cfg = WireGuardConfig.parse(confText)
        require(cfg.isValid) { "Geçersiz WireGuard yapılandırması (PrivateKey / PublicKey / Endpoint gerekli)" }
        prefs.edit()
            .putString(KEY_CONF, cfg.toConf())
            .putBoolean(KEY_KILL_SWITCH, prefs.getBoolean(KEY_KILL_SWITCH, true))
            .apply()
        return cfg
    }

    fun loadConfig(): WireGuardConfig? {
        val raw = prefs.getString(KEY_CONF, null) ?: return null
        return WireGuardConfig.parse(raw).takeIf { it.isValid }
    }

    fun clearConfig() {
        prefs.edit().remove(KEY_CONF).apply()
    }

    fun setKillSwitch(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KILL_SWITCH, enabled).apply()
    }

    fun isKillSwitchEnabled(): Boolean = prefs.getBoolean(KEY_KILL_SWITCH, true)

    fun hasConfig(): Boolean = !prefs.getString(KEY_CONF, null).isNullOrBlank()

    fun isWireGuardInstalled(): Boolean {
        return listOf(
            "com.wireguard.android",
            "com.wireguard.android.debug"
        ).any { pkg ->
            runCatching {
                if (Build.VERSION.SDK_INT >= 33) {
                    app.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    app.packageManager.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
        }
    }

    /** Resmi WireGuard uygulamasına tünel dosyası gönder. */
    fun connectViaOfficialApp(): Result<Intent> {
        val cfg = loadConfig() ?: return Result.failure(IllegalStateException("Kayıtlı WireGuard yapılandırması yok"))
        val dir = File(app.cacheDir, "wg").also { it.mkdirs() }
        val file = File(dir, "makay.conf")
        file.writeText(cfg.toConf())
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/plain")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage("com.wireguard.android")
        }
        // Paket yoksa genel paylaşım
        return if (isWireGuardInstalled()) {
            Result.success(intent)
        } else {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, cfg.toConf())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            Result.success(Intent.createChooser(share, "WireGuard yapılandırmasını aç"))
        }
    }

    fun playStoreIntent(): Intent =
        Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=com.wireguard.android")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun openWireGuardOrStore(context: Context): String {
        return try {
            val intent = connectViaOfficialApp().getOrThrow()
            context.startActivity(intent)
            if (isWireGuardInstalled()) {
                "WireGuard uygulamasında tüneli içe aktarın ve bağlanın"
            } else {
                "WireGuard yüklü değil — yapılandırma paylaşıldı; önce WireGuard kurun"
            }
        } catch (e: ActivityNotFoundException) {
            runCatching { context.startActivity(playStoreIntent()) }
            "WireGuard mağazadan kurulmalı"
        } catch (e: Exception) {
            e.message ?: "VPN başlatılamadı"
        }
    }

    companion object {
        private const val KEY_CONF = "wg_conf"
        private const val KEY_KILL_SWITCH = "wg_kill_switch"

        @Volatile private var instance: WireGuardManager? = null
        fun get(context: Context): WireGuardManager =
            instance ?: synchronized(this) {
                instance ?: WireGuardManager(context.applicationContext).also { instance = it }
            }
    }
}
