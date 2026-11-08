package com.makay.browser.browser

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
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
    private var hiddenWebView: WebView? = null

    val isActive: Boolean get() = customView != null

    fun show(view: View, cb: WebChromeClient.CustomViewCallback?, webView: WebView? = null) {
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

        // Altındaki WebView (özellikle SurfaceView) dokunmayı / z-sırasını bozmasın.
        hiddenWebView = webView?.also { it.visibility = View.INVISIBLE }

        val decor = activity.window.decorView as ViewGroup
        val host = FullscreenHolder(activity).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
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
        host.elevation = 64f
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        view.requestFocus()
        container = host
        enterImmersive(activity)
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
        hiddenWebView?.visibility = View.VISIBLE
        hiddenWebView = null
        exitImmersive(activity)
        activity.requestedOrientation = originalOrientation
        if (notifyWeb) {
            runCatching { cb?.onCustomViewHidden() }
        }
        onActiveChanged(false)
    }

    /**
     * Artık dokunuşları yutan clickable FrameLayout yerine:
     * çocuklara (video kontrolleri) öncelik verir, boş alan tıklamasını yer.
     */
    private class FullscreenHolder(activity: Activity) : FrameLayout(activity) {
        init {
            setBackgroundColor(Color.BLACK)
            isFocusable = true
            isFocusableInTouchMode = true
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            // Çocuk işlemediyse yut — altındaki Compose/WebView'e sızmasın
            return true
        }
    }

    companion object {
        /**
         * Yatay + oynayan video için tarayıcı chrome'unu gizlerken sistem çubuklarını
         * immersive yap. video.requestFullscreen() ÇAĞIRMA — site oynatıcı
         * kontrolleri (oynat/duraklat/seek) WebView içinde kalır.
         */
        fun enterImmersive(activity: Activity) {
            val window = activity.window
            // enableEdgeToEdge ile uyum için setDecorFitsSystemWindows dokunulmaz
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.insetsController?.let { c ->
                    c.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                    c.systemBarsBehavior =
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            } else {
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

        fun exitImmersive(activity: Activity) {
            val window = activity.window
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.insetsController?.show(
                    WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars()
                )
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    )
            }
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}
