package com.makay.browser.browser

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher

object DefaultBrowserHelper {

    fun isDefaultBrowser(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = context.getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_BROWSER)) {
                    return rm.isRoleHeld(RoleManager.ROLE_BROWSER)
                }
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
            val resolve = intent.resolveActivity(context.packageManager) ?: return false
            resolve.packageName == context.packageName
        } catch (_: Exception) {
            false
        }
    }

    /** Android 10+ RoleManager; daha eski için uygulama ayarları. */
    fun requestDefaultBrowser(
        context: Context,
        roleLauncher: ActivityResultLauncher<Intent>?
    ): Intent? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_BROWSER)) {
                if (rm.isRoleHeld(RoleManager.ROLE_BROWSER)) return null
                val intent = rm.createRequestRoleIntent(RoleManager.ROLE_BROWSER)
                roleLauncher?.launch(intent)
                return intent
            }
        }
        return Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).also {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(it)
        }
    }

    fun openAppDetails(context: Context) {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun canHandleHttp(context: Context): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
        val list = context.packageManager.queryIntentActivities(
            intent,
            PackageManager.MATCH_DEFAULT_ONLY
        )
        return list.any { it.activityInfo.packageName == context.packageName }
    }
}
