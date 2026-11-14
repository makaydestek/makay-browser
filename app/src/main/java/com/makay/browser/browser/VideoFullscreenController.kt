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
            // Ardışık çağrı — eskisini kapat. D9: ilk callback'e bildirilmezse
            // Chromium tarafı "açık" takılı kalır (kapatma haberi düşer).
            hideInternal(notifyWeb = true)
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
        // Altındaki WebView (özellikle kendi video yüzeyi) tam ekran yüzeyiyle
        // çakışmasın: gizle, çıkarken geri aç (v1.0.33 davranışı).
        hiddenWebView = webView?.also {
            runCatching { it.visibility = View.INVISIBLE }
        }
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
        runCatching { hiddenWebView?.visibility = View.VISIBLE }
        hiddenWebView = null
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
        /** Snapshot/restore edilen inline CSS alanları (tek liste — iki script de aynı). */
        private val FS_KEYS = listOf(
            "position", "left", "top", "right", "bottom",
            "width", "height", "maxWidth", "maxHeight", "minWidth", "minHeight",
            "zIndex", "objectFit", "background", "margin", "transform",
            "boxSizing", "overflowX", "overflowY"
        )

        /**
         * Yatay çevirince oynayan videoyu tam ekran boyutuna getir.
         *
         * ÖNEMLİ: `video.requestFullscreen()` / site tam ekran düğmesi ÇAĞRILMAZ.
         * O yol WebChromeClient.onShowCustomView üzerinden native yüzey katmanı
         * açıyor; bu katman siyah kalıp oynatıcı kontrolleri erişilemez oluyordu.
         *
         * ÖNEMLİ 2: `position: fixed` KULLANILMAZ — Android WebView'de fixed
         * konumlu video katmanı siyah boyanıyor (videojs #2031). Bunun yerine
         * `position: absolute` + offsetParent tabanlı konum + kaydırma kilidi
         * kullanılıyor; kontroller DOM içinde kaldığı için dokunmaya cevap verir.
         */
        val REQUEST_FULLSCREEN_JS = buildFsJs(enter = true)

        /** Dikey dönüşte / video durunca CSS tam ekran yedeğini geri al. */
        val EXIT_FULLSCREEN_JS = buildFsJs(enter = false)

        private fun buildFsJs(enter: Boolean): String {
            val keysJs = FS_KEYS.joinToString(", ") { "'$it'" }
            return if (enter) """
(function(){
  var KEYS = [$keysJs];
  function restoreAll(root){
    var all = root.querySelectorAll('*');
    for (var i = 0; i < all.length; i++) {
      var el = all[i];
      if (!el) continue;
      if (el.__makayFsStyle) {
        var o = el.__makayFsStyle;
        for (var j = 0; j < KEYS.length; j++) {
          var key = KEYS[j];
          try { el.style[key] = o[key]; } catch (eK) {}
        }
        el.__makayFsStyle = null;
      }
      // D7: Zorla açılan tarayıcı controls çubuğu çıkışta geri alınsın
      var ctl = el.__makayFsCtl;
      if (ctl) {
        try {
          el.controls = ctl.c;
          if (ctl.a) el.setAttribute('controls', 'controls');
          else el.removeAttribute('controls');
        } catch (eC2) {}
        el.__makayFsCtl = null;
      }
      if (el.shadowRoot) { try { restoreAll(el.shadowRoot); } catch (eSR) {} }
    }
  }
  function snapshot(el){
    if (!el || el.__makayFsStyle) return;
    var s = el.style, o = {};
    for (var j = 0; j < KEYS.length; j++) {
      var key = KEYS[j];
      try { o[key] = s[key] || ''; } catch (eS2) { o[key] = ''; }
    }
    el.__makayFsStyle = o;
  }
  function failRestore(){
    try {
      restoreAll(document);
      document.documentElement.removeAttribute('data-makay-video-fs');
      try { window.dispatchEvent(new Event('resize')); } catch (eD) {}
    } catch (eR) {}
    // O11: Kotlin bayrağını güncelle — aksi halde cssVideoFullscreen true kalıp
    // "video durdu / sekme değişti" efektleri yanlış HTTP durumuna göre çalışıyordu.
    try {
      if (window.MakayBridge && MakayBridge.onVideoFsRestored) MakayBridge.onVideoFsRestored();
    } catch (eN) {}
  }
  try {
    if (document.documentElement.getAttribute('data-makay-video-fs') === '1') return 'already';
    var list = document.querySelectorAll('video');
    var arr = [];
    var i;
    for (i = 0; i < list.length; i++) arr.push(list[i]);
    // D8: Shadow-DOM araması yalnız light-DOM BOŞKEN yapılmıyordu —
    // light DOM'da ufak/başka video varsa shadow oynatıcı hiç bulunamıyordu.
    try {
      var allEls = document.querySelectorAll('*');
      for (i = 0; i < allEls.length; i++) {
        var sr = allEls[i] && allEls[i].shadowRoot;
        if (!sr) continue;
        var inner = sr.querySelectorAll('video');
        for (var k = 0; k < inner.length; k++) arr.push(inner[k]);
      }
    } catch (eS) {}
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
    try {
      // D7: Orijinal controls durumunu sakla — tam ekran çıkışında geri alınır
      if (v.__makayFsCtl === undefined) {
        v.__makayFsCtl = { c: !!v.controls, a: v.hasAttribute('controls') };
      }
      v.controls = true; v.setAttribute('controls', 'controls');
    } catch (e1) {}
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
    var W = window.innerWidth;
    var H = window.innerHeight;
    // Kaydırma kilidi: html/body + kaydırılabilir atalar
    var scrollEls = [document.documentElement, document.body];
    var anc = target.parentElement;
    while (anc && anc !== document.body && anc !== document.documentElement) {
      var st = null;
      try { st = window.getComputedStyle(anc); } catch (eG) {}
      if (st && (st.overflowY === 'auto' || st.overflowY === 'scroll' ||
                 st.overflowX === 'auto' || st.overflowX === 'scroll')) {
        scrollEls.push(anc);
      }
      anc = anc.parentElement;
    }
    for (var si = 0; si < scrollEls.length; si++) {
      var se = scrollEls[si];
      if (!se) continue;
      snapshot(se);
      try { se.style.overflowX = 'hidden'; se.style.overflowY = 'hidden'; } catch (eL) {}
    }
    try {
      // absolute + offsetParent tabanlı konum: viewport (0,0) noktasına oturt.
      // fixed YOK — Android WebView'de fixed video katmanını siyah bırakıyor.
      var left = 0, top = 0;
      var op = target.offsetParent;
      if (op) {
        var orct = op.getBoundingClientRect();
        var opst = window.getComputedStyle(op);
        var bl = parseFloat(opst.borderLeftWidth) || 0;
        var bt = parseFloat(opst.borderTopWidth) || 0;
        left = -(orct.left + bl);
        top = -(orct.top + bt);
      } else {
        left = window.scrollX || window.pageXOffset || 0;
        top = window.scrollY || window.pageYOffset || 0;
      }
      target.style.position = 'absolute';
      target.style.left = Math.round(left) + 'px';
      target.style.top = Math.round(top) + 'px';
      target.style.right = 'auto';
      target.style.bottom = 'auto';
      target.style.width = W + 'px';
      target.style.height = H + 'px';
      target.style.maxWidth = W + 'px';
      target.style.maxHeight = H + 'px';
      target.style.minWidth = '0';
      target.style.minHeight = '0';
      target.style.boxSizing = 'border-box';
      target.style.zIndex = '2147483646';
      target.style.background = '#000';
      target.style.margin = '0';
      target.style.transform = 'none';
      var vpos = 'static';
      try { vpos = window.getComputedStyle(v).position; } catch (eVC) {}
      if (vpos !== 'static') {
        v.style.left = '0';
        v.style.top = '0';
        v.style.right = 'auto';
        v.style.bottom = 'auto';
      }
      v.style.width = '100%';
      v.style.height = '100%';
      v.style.maxWidth = '100%';
      v.style.maxHeight = '100%';
      v.style.objectFit = 'contain';
      v.style.background = '#000';
      v.style.boxSizing = 'border-box';
      document.documentElement.setAttribute('data-makay-video-fs', '1');
      // Oynatıcı yerleşimini yeniden hesaplasın (kontroller doğru konumlansın)
      try { window.dispatchEvent(new Event('resize')); } catch (e4) {}
      // Güvenlik ağı: konumlama bozuksa (video ekranda değilse) 400ms içinde
      // geri al — siyah ekran bırakma.
      setTimeout(function(){
        try {
          if (document.documentElement.getAttribute('data-makay-video-fs') !== '1') return;
          var vr = target.getBoundingClientRect();
          var visW = Math.min(vr.right, window.innerWidth) - Math.max(vr.left, 0);
          var visH = Math.min(vr.bottom, window.innerHeight) - Math.max(vr.top, 0);
          if (vr.width < 24 || vr.height < 24 || visW < 24 || visH < 24) failRestore();
        } catch (eT) {}
      }, 400);
      return 'css';
    } catch (e3) { failRestore(); return 'unsupported'; }
  } catch (e) { return 'err'; }
})();
""" else """
(function(){
  var KEYS = [$keysJs];
  try {
    if (document.fullscreenElement || document.webkitFullscreenElement) {
      try {
        if (document.exitFullscreen) document.exitFullscreen();
        else if (document.webkitExitFullscreen) document.webkitExitFullscreen();
      } catch (e0) {}
    }
  } catch (e) {}
  try {
    var all = document.querySelectorAll('*');
    for (var i = 0; i < all.length; i++) {
      var el = all[i];
      if (!el) continue;
      if (el.__makayFsStyle) {
        var o = el.__makayFsStyle;
        for (var j = 0; j < KEYS.length; j++) {
          var key = KEYS[j];
          try { el.style[key] = o[key]; } catch (eK) {}
        }
        el.__makayFsStyle = null;
      }
      // D7: Zorla açılan controls çubuğu orijinal durumuna dönsün
      var ctl = el.__makayFsCtl;
      if (ctl) {
        try {
          el.controls = ctl.c;
          if (ctl.a) el.setAttribute('controls', 'controls');
          else el.removeAttribute('controls');
        } catch (eC2) {}
        el.__makayFsCtl = null;
      }
      if (el.shadowRoot) { try {
        var inner = el.shadowRoot.querySelectorAll('*');
        for (var m = 0; m < inner.length; m++) {
          var ie = inner[m];
          if (!ie) continue;
          if (ie.__makayFsStyle) {
            var io = ie.__makayFsStyle;
            for (var n = 0; n < KEYS.length; n++) {
              var ikey = KEYS[n];
              try { ie.style[ikey] = io[ikey]; } catch (eIK) {}
            }
            ie.__makayFsStyle = null;
          }
          var ictl = ie.__makayFsCtl;
          if (ictl) {
            try {
              ie.controls = ictl.c;
              if (ictl.a) ie.setAttribute('controls', 'controls');
              else ie.removeAttribute('controls');
            } catch (eIC) {}
            ie.__makayFsCtl = null;
          }
        }
      } catch (eSR) {} }
    }
    document.documentElement.removeAttribute('data-makay-video-fs');
    try { window.dispatchEvent(new Event('resize')); } catch (e4) {}
  } catch (e3) {}
  return 'ok';
})();
"""
        }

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
