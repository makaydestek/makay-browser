package com.makay.browser.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.makay.browser.MainActivity
import com.makay.browser.R
import com.makay.browser.data.BrowserPreferences
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Yerel VpnService iskeleti (kill-switch / gelecekte gömülü tunnel).
 * Üretim tüneli: [WireGuardManager] → resmi WireGuard uygulaması (.conf aktarımı).
 * GoodbyeDPI Windows/WinDivert içindir; Android'de kullanılmaz.
 */
class MakayVpnService : VpnService() {

    private var tunInterface: ParcelFileDescriptor? = null
    private val running = AtomicBoolean(false)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpn()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> startVpn()
        }
        return START_STICKY
    }

    private fun startVpn() {
        if (running.get()) return
        val prefs = BrowserPreferences.get(this)
        val builder = Builder()
            .setSession("Makay Browser VPN")
            .setMtu(1500)
            .addAddress("10.0.0.2", 32)
            .addDnsServer("1.1.1.1")
            .addDnsServer("8.8.8.8")
            .addRoute("0.0.0.0", 0)

        // Endpoint boşsa yine de DNS yönlendirmeli yerel tünel (gizlilik / kill-switch hazırlığı)
        prefs.vpnEndpoint.value.trim().takeIf { it.isNotEmpty() }?.let {
            // İleride WireGuard peer config buraya bağlanır
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        tunInterface = builder.establish()
        if (tunInterface == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        running.set(true)
        prefs.setVpnEnabled(true)
        thread(name = "makay-vpn-loop", isDaemon = true) {
            val fd = tunInterface ?: return@thread
            val input = FileInputStream(fd.fileDescriptor)
            val output = FileOutputStream(fd.fileDescriptor)
            val packet = ByteBuffer.allocate(32767)
            try {
                while (running.get()) {
                    packet.clear()
                    val len = input.read(packet.array())
                    if (len > 0) {
                        // Yer tutucu: paketleri yutma / ileri tünel
                        // Üretimde uzak peer'a iletilecek
                        output.write(packet.array(), 0, len)
                    } else {
                        Thread.sleep(5)
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun stopVpn() {
        running.set(false)
        runCatching { tunInterface?.close() }
        tunInterface = null
        BrowserPreferences.get(this).setVpnEnabled(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "VPN", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.vpn_service_label))
            .setContentText("Bağlantı aktif")
            .setSmallIcon(R.drawable.ic_notif_browser)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.makay.browser.vpn.STOP"
        private const val CHANNEL_ID = "makay_vpn"
        private const val NOTIFICATION_ID = 77001
    }
}
