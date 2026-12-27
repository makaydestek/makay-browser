package com.makay.browser.vpn

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.makay.browser.R
import com.makay.browser.ui.MainActivity

class MakayVpnService : VpnService() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        when (action) {
            ACTION_CONNECT -> startTunnel()
            ACTION_DISCONNECT -> stopTunnel()
            else -> notifyDisabled()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        stopForeground(true)
    }

    private fun startTunnel() {
        val ctx = applicationContext
        val nm = ContextCompat.getSystemService(ctx, NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "VPN", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val pi = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setContentTitle(ctx.getString(R.string.vpn_service_label))
            .setContentText(ctx.getString(R.string.vpn_tunnel_active))
            .setSmallIcon(R.drawable.ic_notif_browser)
            .setContentIntent(pi)
            .setOngoing(true)
            .setAutoCancel(false)
            .build()
        startForeground(NOTIFICATION_ID, n)
    }

    private fun stopTunnel() {
        stopForeground(true)
        stopSelf()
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
        runCatching {
            nm.notify(NOTIFICATION_ID, n)
        }
    }

    companion object {
        const val ACTION_STOP = "com.makay.browser.vpn.STOP"
        const val ACTION_CONNECT = "com.makay.browser.vpn.CONNECT"
        const val ACTION_DISCONNECT = "com.makay.browser.vpn.DISCONNECT"
        private const val CHANNEL_ID = "makay_vpn"
        private const val NOTIFICATION_ID = 77001
    }
}
