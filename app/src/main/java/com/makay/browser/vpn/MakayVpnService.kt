package com.makay.browser.vpn

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import androidx.core.app.NotificationCompat
import com.makay.browser.R

/**
 * Yerleşik tünel kasıtlı olarak devre dışı.
 * Paket yutan iskelet tünel ağ bağlantısını kırıyordu; üretim VPN yolu
 * [WireGuardManager] → resmi WireGuard uygulamasıdır.
 *
 * Servis kayıtlı kalır (manifest uyumluluğu) ancak tünel açmaz ve hemen durur.
 */
class MakayVpnService : VpnService() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        notifyDisabled()
        stopSelf()
        return START_NOT_STICKY
    }

    private fun notifyDisabled() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "VPN", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.vpn_service_label))
            .setContentText(getString(R.string.vpn_use_wireguard))
            .setSmallIcon(R.drawable.ic_notif_browser)
            .setAutoCancel(true)
            .build()
        // Foreground başlatmadan bilgilendir; tünel kurulmaz.
        runCatching {
            nm.notify(NOTIFICATION_ID, n)
        }
    }

    companion object {
        const val ACTION_STOP = "com.makay.browser.vpn.STOP"
        private const val CHANNEL_ID = "makay_vpn"
        private const val NOTIFICATION_ID = 77001
    }
}
