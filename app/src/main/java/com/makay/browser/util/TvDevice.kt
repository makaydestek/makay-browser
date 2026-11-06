package com.makay.browser.util

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

/** Android TV / Leanback cihaz tespiti. */
fun Context.isLeanbackTv(): Boolean {
    val uiMode = resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
    if (uiMode == Configuration.UI_MODE_TYPE_TELEVISION) return true
    val pm = packageManager
    if (pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)) return true
    if (pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK_ONLY)) return true
    val um = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    return um?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}
