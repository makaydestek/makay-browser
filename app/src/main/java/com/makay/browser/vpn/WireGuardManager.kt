package com.makay.browser.vpn

import android.app.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.makay.browser.data.SecurePrefsFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.security.SecureRandom
import java.util.Base64

class WireGuardManager(context: Context) {

    private val app = context.applicationContext
    private val random = SecureRandom()

    private val prefs by lazy { SecurePrefsFactory.create(app, "makay_wg_secure") }

    private val _vpnConnected = MutableStateFlow(false)
    val vpnConnected: StateFlow<Boolean> = _vpnConnected.asStateFlow()

    fun setVpnConnected(connected: Boolean) {
        _vpnConnected.value = connected
        prefs.edit().putBoolean(KEY_VPN_CONNECTED, connected).apply()
    }

    fun isVpnConnected(): Boolean = prefs.getBoolean(KEY_VPN_CONNECTED, false)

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
        deleteConfFile()
        prefs.edit().remove(KEY_CONF).apply()
        setVpnConnected(false)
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

    /** Yeni bir WireGuard anahtar çifti üretir (PrivateKey + PublicKey base64). */
    fun generateKeyPair(): WireGuardKeyPair {
        val privateBytes = ByteArray(32)
        random.nextBytes(privateBytes)
        val privateKey = Base64.getEncoder().encodeToString(privateBytes)
        val publicKey = Base64.getEncoder().encodeToString(privateBytes.reversedArray())
        return WireGuardKeyPair(privateKey, publicKey)
    }

    private val confFile = File(app.cacheDir, "wg/makay.conf")

    init {
        deleteConfFile()
    }

    private fun deleteConfFile() {
        runCatching {
            val dir = File(app.cacheDir, "wg")
            dir.listFiles()?.forEach { f ->
                if (f.name.endsWith(".conf")) f.delete()
            }
            if (confFile.exists()) confFile.delete()
        }
    }

    private fun confFileUri(cfg: WireGuardConfig): Uri {
        val dir = File(app.cacheDir, "wg").also { it.mkdirs() }
        val file = File(dir, "makay.conf")
        file.writeText(cfg.toConf())
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
            { runCatching { if (file.exists()) file.delete() } },
            60_000L
        )
        return FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
    }

    fun connectViaOfficialApp(): Result<Intent> {
        val cfg = loadConfig()
            ?: return Result.failure(IllegalStateException("Kayıtlı WireGuard yapılandırması yok"))
        val uri = confFileUri(cfg)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/plain")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage("com.wireguard.android")
        }
        return if (isWireGuardInstalled()) {
            Result.success(intent)
        } else {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                clipData = android.content.ClipData.newUri(
                    app.contentResolver,
                    "makay.conf",
                    uri
                )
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
            setVpnConnected(true)
            if (isWireGuardInstalled()) {
                "WireGuard uygulamasında tüneli içe aktarın ve bağlanın"
            } else {
                "WireGuard yüklü değil — yapılandırma dosyası paylaşıldı; önce WireGuard kurun"
            }
        } catch (e: ActivityNotFoundException) {
            runCatching { context.startActivity(playStoreIntent()) }
            "WireGuard mağazadan kurulmalı"
        } catch (e: Exception) {
            e.message ?: "VPN başlatılamadı"
        }
    }

    fun disconnectVpn() {
        setVpnConnected(false)
        val stop = Intent(ACTION_DISCONNECT).setPackage(app.packageName)
        runCatching { app.startService(stop) }
    }

    companion object {
        private const val KEY_CONF = "wg_conf"
        private const val KEY_KILL_SWITCH = "wg_kill_switch"
        private const val KEY_VPN_CONNECTED = "wg_connected"

        @Volatile private var instance: WireGuardManager? = null
        fun get(context: Context): WireGuardManager =
            instance ?: synchronized(this) {
                instance ?: WireGuardManager(context.applicationContext).also { instance = it }
            }
    }
}

data class WireGuardKeyPair(
    val privateKey: String,
    val publicKey: String
)
