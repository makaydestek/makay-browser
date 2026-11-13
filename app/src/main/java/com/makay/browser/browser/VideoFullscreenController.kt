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
        // elevation KULLANMA: SurfaceView'lı görünümlerde elevation, yüzeyi
        // siyah katmanın arkasına düşürüp "siyah ekran + çalışmayan kontroller"
        // üretiyor. bringToFront() z-sırası için yeterli.
        host.bringToFront()
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        view.requestFocus()
        view.keepScreenOn = true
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
            view?.keepScreenOn = false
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
         * Yatay çevirince oynayan videoyu tam ekran boyutuna getir.
         *
         * ÖNEMLİ: `video.requestFullscreen()` / site tam ekran düğmesi ÇAĞRILMAZ.
         * O yol WebChromeClient.onShowCustomView üzerinden native yüzey katmanı
         * açıyor; bu katman siyah kalıp oynatıcı kontrolleri (durdur/başlat/ileri/
         * geri) erişilemez oluyordu. Bunun yerine oynatıcı kapsayıcısı CSS ile
         * viewport'a yayılır: kontroller DOM içinde, WebView içinde kalır ve
         * dokunmaya cevap verir.
         */
        const val REQUEST_FULLSCREEN_JS = """
(function(){
  try {
    if (document.documentElement.getAttribute('data-makay-video-fs') === '1') return 'already';
    var list = document.querySelectorAll('video');
    var arr = [];
    var i;
    for (i = 0; i < list.length; i++) arr.push(list[i]);
    if (!arr.length) {
      // Shadow DOM içindeki oynatıcılar (bazı siteler)
      try {
        var allEls = document.querySelectorAll('*');
        for (i = 0; i < allEls.length; i++) {
          var sr = allEls[i] && allEls[i].shadowRoot;
          if (!sr) continue;
          var inner = sr.querySelectorAll('video');
          for (var k = 0; k < inner.length; k++) arr.push(inner[k]);
        }
      } catch (eS) {}
    }
    var v = null;
    for (i = 0; i < arr.length; i++) {
      var cand = arr[i];
      if (cand && !cand.paused && cand.readyState > 1) { v = cand; break; }
    }
    if (!v) {
      for (i = 0; i < arr.length; i++) {
        var c2 = arr[i];
        if (!c2) continue;
        var r2 = c2.getBoundingClientRect();
        if (r2.width >= 80 && r2.height >= 45) { v = c2; break; }
      }
    }
    if (!v) return 'none';
    try { v.controls = true; v.setAttribute('controls', 'controls'); } catch (e1) {}
    function snapshot(el){
      if (!el || el.__makayFsStyle) return;
      var s = el.style;
      el.__makayFsStyle = {
        position: s.position, left: s.left, top: s.top,
        width: s.width, height: s.height,
        maxWidth: s.maxWidth, maxHeight: s.maxHeight,
        zIndex: s.zIndex, objectFit: s.objectFit,
        background: s.background, margin: s.margin, transform: s.transform
      };
    }
    // Video + oynatıcı kontrollerini kapsayan en küçük kapsayıcıyı seç
    var node = v, target = v;
    for (i = 0; i < 6; i++) {
      var p = node.parentElement;
      if (!p) {
        try {
          var rn = node.getRootNode();
          if (rn && rn.host) p = rn.host;
        } catch (eH) {}
      }
      if (!p) break;
      var tag = p.tagName;
      if (tag === 'BODY' || tag === 'HTML') break;
      var r = p.getBoundingClientRect();
      if (r.width < 160 || r.height < 90) break;
      if (r.width > window.innerWidth * 1.3) break;
      if (r.height > window.innerHeight * 1.2) break;
      target = p;
      var hasControls = false;
      try {
        hasControls = !!p.querySelector('button, [role="slider"], [class*="control" i]');
      } catch (e2) {}
      if (hasControls) break;
      node = p;
    }
    snapshot(target);
    if (target !== v) snapshot(v);
    try {
      target.style.position = 'fixed';
      target.style.left = '0';
      target.style.top = '0';
      target.style.width = '100vw';
      target.style.height = '100vh';
      target.style.maxWidth = '100vw';
      target.style.maxHeight = '100vh';
      target.style.zIndex = '2147483646';
      target.style.background = '#000';
      target.style.margin = '0';
      target.style.transform = 'none';
      v.style.width = '100%';
      v.style.height = '100%';
      v.style.maxWidth = '100%';
      v.style.maxHeight = '100%';
      v.style.objectFit = 'contain';
      v.style.background = '#000';
      document.documentElement.setAttribute('data-makay-video-fs', '1');
      // Oynatıcı yerleşimini yeniden hesaplasın (kontroller doğru konumlansın)
      try { window.dispatchEvent(new Event('resize')); } catch (e4) {}
      return 'css';
    } catch (e3) { return 'unsupported'; }
  } catch (e) { return 'err'; }
})();
"""

        /** Dikey dönüşte / video durunca CSS tam ekran yedeğini geri al. */
        const val EXIT_FULLSCREEN_JS = """
(function(){
  try {
    if (document.fullscreenElement || document.webkitFullscreenElement) {
      try {
        if (document.exitFullscreen) document.exitFullscreen();
        else if (document.webkitExitFullscreen) document.webkitExitFullscreen();
      } catch (e0) {}
    }
  } catch (e) {}
  try {
    function restoreAll(root){
      var all = root.querySelectorAll('*');
      for (var i = 0; i < all.length; i++) {
        var el = all[i];
        if (!el) continue;
        if (el.__makayFsStyle) {
          var o = el.__makayFsStyle;
          el.style.position = o.position; el.style.left = o.left; el.style.top = o.top;
          el.style.width = o.width; el.style.height = o.height;
          el.style.maxWidth = o.maxWidth; el.style.maxHeight = o.maxHeight;
          el.style.zIndex = o.zIndex; el.style.objectFit = o.objectFit;
          el.style.background = o.background; el.style.margin = o.margin;
          el.style.transform = o.transform;
          el.__makayFsStyle = null;
        }
        if (el.shadowRoot) { try { restoreAll(el.shadowRoot); } catch (e5) {} }
      }
    }
    restoreAll(document);
    document.documentElement.removeAttribute('data-makay-video-fs');
    try { window.dispatchEvent(new Event('resize')); } catch (e4) {}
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
