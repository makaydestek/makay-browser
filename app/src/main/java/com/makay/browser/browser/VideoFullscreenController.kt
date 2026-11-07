package com.makay.browser.browser

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.widget.FrameLayout

/**
 * HTML5 video [WebChromeClient.onShowCustomView] — Samsung Internet benzeri
 * tam ekran katmanı (Activity decorView üzerinde).
 */
class VideoFullscreenController(
    private val activity: Activity,
    private val onActiveChanged: (Boolean) -> Unit
) {
    private var customView: View? = null
    private var callback: WebChromeClient.CustomViewCallback? = null
    private var container: FrameLayout? = null
    private var originalOrientation: Int = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private var originalSystemUi: Int = 0

    val isActive: Boolean get() = customView != null

    fun show(view: View, cb: WebChromeClient.CustomViewCallback?) {
        if (customView != null) {
            // Ardışık çağrı — eskisini kapat
            hideInternal(notifyWeb = false)
        }
        customView = view
        callback = cb
        originalOrientation = activity.requestedOrientation
        // SENSOR_LANDSCAPE yerine SENSOR: dikeye çevirince Activity portreye geçebilsin
        // ve otomatik tam ekran çıkışı tetiklensin.
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR

        val decor = activity.window.decorView as ViewGroup
        val host = FrameLayout(activity).apply {
            setBackgroundColor(Color.BLACK)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isClickable = true
            isFocusable = true
            addView(
                view,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        decor.addView(host)
        host.bringToFront()
        container = host
        enterImmersive()
        onActiveChanged(true)
    }

    fun hide() {
        if (customView == null) return
        hideInternal(notifyWeb = true)
    }

    private fun hideInternal(notifyWeb: Boolean) {
        val host = container
        val view = customView
        val cb = callback
        container = null
        customView = null
        callback = null

        runCatching {
            (view?.parent as? ViewGroup)?.removeView(view)
            (host?.parent as? ViewGroup)?.removeView(host)
        }
        exitImmersive()
        activity.requestedOrientation = originalOrientation
        if (notifyWeb) {
            runCatching { cb?.onCustomViewHidden() }
        }
        onActiveChanged(false)
    }

    private fun enterImmersive() {
        val window = activity.window
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let { c ->
                c.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                c.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            originalSystemUi = window.decorView.systemUiVisibility
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun exitImmersive() {
        val window = activity.window
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(true)
            window.insetsController?.show(
                WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars()
            )
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = originalSystemUi
        }
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    companion object {
        /** Oynayan videoyu HTML5 fullscreen'e al (yatay otomatik için). */
        const val REQUEST_FULLSCREEN_JS = """
(function(){
  try {
    if (document.fullscreenElement || document.webkitFullscreenElement) return 'already';
    var list = document.querySelectorAll('video');
    var v = null;
    for (var i=0;i<list.length;i++){
      var cand = list[i];
      if (!cand) continue;
      if (!cand.paused && cand.readyState > 1) { v = cand; break; }
    }
    if (!v) {
      for (var j=0;j<list.length;j++){
        var c2 = list[j];
        if (!c2) continue;
        var r = c2.getBoundingClientRect();
        if (r.width >= 80 && r.height >= 45) { v = c2; break; }
      }
    }
    if (!v) return 'none';
    if (v.requestFullscreen) { v.requestFullscreen(); return 'ok'; }
    if (v.webkitRequestFullscreen) { v.webkitRequestFullscreen(); return 'ok'; }
    if (v.webkitEnterFullscreen) { v.webkitEnterFullscreen(); return 'ok'; }
    return 'unsupported';
  } catch (e) { return 'err'; }
})();
"""
    }
}
