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

    val isActive: Boolean get() = customView != null

    @Suppress("UNUSED_PARAMETER")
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
        // Sistem çubuklarını BrowserApp hideBrowserChrome ile yönetir;
        // burada da uygula (portrait FS / erken geçiş).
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
        // exitImmersive burada YOK — yatay video devam ederken status bar
        // kısa süre açılıp kapanıyordu (Samsung’da bu flicker yok).
        // Çubukları BrowserApp hideBrowserChrome state’i yönetir.
        activity.requestedOrientation = originalOrientation
        if (notifyWeb) {
            runCatching { cb?.onCustomViewHidden() }
        }
        onActiveChanged(false)
    }

    /**
     * Çocuklara (video kontrolleri) öncelik verir; boş alan tıklamasını yer,
     * altındaki Compose/WebView'e sızdırmaz.
     */
    private class FullscreenHolder(activity: Activity) : FrameLayout(activity) {
        init {
            setBackgroundColor(Color.BLACK)
            isFocusable = true
            isFocusableInTouchMode = true
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        override fun onTouchEvent(event: MotionEvent): Boolean = true
    }

    companion object {
        /**
         * Yatay çevirince oynayan videoyu tam ekrana al.
         * 1) Sitenin kendi tam ekran düğmesi (kontroller korunur)
         * 2) HTML5 video.requestFullscreen + controls
         */
        const val REQUEST_FULLSCREEN_JS = """
(function(){
  try {
    if (document.fullscreenElement || document.webkitFullscreenElement) return 'already';
    if (document.documentElement.getAttribute('data-makay-video-fs') === '1') return 'already';
    var btnSel = [
      'button[aria-label*="Full screen" i]',
      'button[aria-label*="Fullscreen" i]',
      'button[aria-label*="Tam ekran" i]',
      'button[title*="Full screen" i]',
      'button[title*="Tam ekran" i]',
      '.ytp-fullscreen-button',
      '.vjs-fullscreen-control',
      '.jw-icon-fullscreen',
      '[data-fullscreen-button]',
      'button.fullscreen',
      '.plyr__control--fullscreen',
      '[class*="fullscreen"][role="button"]'
    ];
    for (var s = 0; s < btnSel.length; s++) {
      try {
        var nodes = document.querySelectorAll(btnSel[s]);
        for (var n = 0; n < nodes.length; n++) {
          var b = nodes[n];
          if (!b) continue;
          var st = window.getComputedStyle(b);
          if (st && (st.display === 'none' || st.visibility === 'hidden')) continue;
          b.click();
          return 'btn';
        }
      } catch (e1) {}
    }
    var list = document.querySelectorAll('video');
    var v = null;
    for (var i = 0; i < list.length; i++) {
      var cand = list[i];
      if (!cand) continue;
      if (!cand.paused && cand.readyState > 1) { v = cand; break; }
    }
    if (!v) {
      for (var j = 0; j < list.length; j++) {
        var c2 = list[j];
        if (!c2) continue;
        var r = c2.getBoundingClientRect();
        if (r.width >= 80 && r.height >= 45) { v = c2; break; }
      }
    }
    if (!v) return 'none';
    try { v.controls = true; v.setAttribute('controls', 'controls'); } catch (e2) {}
    try {
      if (v.requestFullscreen) { v.requestFullscreen(); return 'ok'; }
      if (v.webkitRequestFullscreen) { v.webkitRequestFullscreen(); return 'ok'; }
      if (v.webkitEnterFullscreen) { v.webkitEnterFullscreen(); return 'ok'; }
    } catch (e3) {}
    // Native FS yoksa: videoyu viewport'a yay (letterbox kalmasın)
    try {
      if (!v.__makayFsStyle) {
        v.__makayFsStyle = {
          position: v.style.position, left: v.style.left, top: v.style.top,
          width: v.style.width, height: v.style.height, zIndex: v.style.zIndex,
          maxWidth: v.style.maxWidth, maxHeight: v.style.maxHeight,
          objectFit: v.style.objectFit, background: v.style.background
        };
      }
      v.style.position = 'fixed';
      v.style.left = '0';
      v.style.top = '0';
      v.style.width = '100vw';
      v.style.height = '100vh';
      v.style.maxWidth = '100vw';
      v.style.maxHeight = '100vh';
      v.style.zIndex = '2147483646';
      v.style.objectFit = 'contain';
      v.style.background = '#000';
      document.documentElement.setAttribute('data-makay-video-fs', '1');
      return 'css';
    } catch (e4) { return 'unsupported'; }
  } catch (e) { return 'err'; }
})();
"""

        /** Dikey dönüşte CSS tam ekran yedeğini ve HTML fullscreen'i temizle. */
        const val EXIT_FULLSCREEN_JS = """
(function(){
  try {
    if (document.exitFullscreen) document.exitFullscreen();
    else if (document.webkitExitFullscreen) document.webkitExitFullscreen();
  } catch (e) {}
  try {
    var list = document.querySelectorAll('video');
    for (var i = 0; i < list.length; i++) {
      var v = list[i];
      if (!v || !v.__makayFsStyle) continue;
      var o = v.__makayFsStyle;
      v.style.position = o.position; v.style.left = o.left; v.style.top = o.top;
      v.style.width = o.width; v.style.height = o.height; v.style.zIndex = o.zIndex;
      v.style.maxWidth = o.maxWidth; v.style.maxHeight = o.maxHeight;
      v.style.objectFit = o.objectFit; v.style.background = o.background;
      try { delete v.__makayFsStyle; } catch (e2) { v.__makayFsStyle = null; }
    }
    document.documentElement.removeAttribute('data-makay-video-fs');
  } catch (e3) {}
  return 'ok';
})();
"""

        fun enterImmersive(activity: Activity) {
            val window = activity.window
            // enableEdgeToEdge ile uyum için setDecorFitsSystemWindows dokunulmaz
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val lp = window.attributes
                lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                window.attributes = lp
            }
            applyImmersiveFlags(window)
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        /** Yalnızca bayraklar — listener yok (yeniden tetikleme flicker’ı üretmesin). */
        private fun applyImmersiveFlags(window: android.view.Window) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.insetsController?.let { c ->
                    c.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                    // Samsung: yalnızca kenardan kaydırınca geçici bar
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
        }

        fun exitImmersive(activity: Activity) {
            val window = activity.window
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.insetsController?.show(
                    WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars()
                )
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
            }
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}
