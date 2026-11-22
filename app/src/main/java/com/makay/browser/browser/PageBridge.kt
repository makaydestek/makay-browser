package com.makay.browser.browser

import android.net.http.SslCertificate
import android.webkit.JavascriptInterface
import java.text.DateFormat

data class SiteCertificateInfo(
    val subject: String,
    val issuer: String,
    val validFrom: String,
    val validUntil: String
)

fun SslCertificate?.toSiteInfo(): SiteCertificateInfo? {
    val cert = this ?: return null
    val fmt = DateFormat.getDateInstance(DateFormat.MEDIUM)
    fun dn(name: SslCertificate.DName?): String {
        if (name == null) return "—"
        return name.oName?.takeIf { it.isNotBlank() }
            ?: name.cName?.takeIf { it.isNotBlank() }
            ?: name.dName?.takeIf { it.isNotBlank() }
            ?: "—"
    }
    return SiteCertificateInfo(
        subject = dn(cert.issuedTo),
        issuer = dn(cert.issuedBy),
        validFrom = cert.validNotBeforeDate?.let { fmt.format(it) } ?: "—",
        validUntil = cert.validNotAfterDate?.let { fmt.format(it) } ?: "—"
    )
}

/**
 * Sayfa kaydırma ve giriş formu köprüsü.
 * Parola yakalama yalnızca [BrowserViewModel.acceptsPasswordBridge] true iken işlenir;
 * origin aktif sekme host'u ile eşleşmelidir.
 */
class MakayJsBridge(
    private val viewModel: BrowserViewModel,
    /** O13: Köprü kurulduğu sekmenin kimliği — olay yalnız aktif sekme için işlenir. */
    private val tabId: String = ""
) {
    @Volatile var pageOrigin: String = ""

    private fun isActiveTab(): Boolean =
        tabId.isEmpty() || tabId == viewModel.ui.value.activeTabId

    @JavascriptInterface
    fun onScroll(y: Int) {
        viewModel.onScrollY(y)
    }

    @JavascriptInterface
    fun onVideoPlayback(state: String?) {
        // O13: Arka planda çalan video, aktif sekmenin "oynuyor" durumunu
        // ele geçirip yeni sekmede istenmeyen otomatik tam ekranı tetikliyordu.
        if (!isActiveTab()) return
        val playing = state.equals("play", true) || state.equals("fs", true)
        viewModel.setVideoPlayingForTab(tabId, playing)
    }

    /**
     * O11: JS'teki `failRestore` (400ms güvenlik ağı) CSS tam ekranı sayfada
     * geri alıyor ama Kotlin bayrağı (`cssVideoFullscreen`) true kalıyordu.
     */
    @JavascriptInterface
    fun onVideoFsRestored() {
        if (!isActiveTab()) return
        viewModel.notifyCssFsRestored()
    }

    @JavascriptInterface
    fun onPasswordFocus() {
        if (!viewModel.acceptsPasswordBridge()) return
        viewModel.onPasswordFieldFocused()
    }

    @JavascriptInterface
    fun onLogin(json: String?) {
        if (!viewModel.acceptsPasswordBridge()) return
        if (!json.isNullOrBlank()) viewModel.onLoginCaptured(json, pageOrigin)
    }
}

object PageBridgeScript {
    /**
     * Google / SSO yardımcıları.
     * FedCM WebView'de yok → popup (window.open) yoluna düşsün.
     * Hesap URL'sini aynı sekmede AÇMA: site yok olunca giriş sonrası beyaz sayfada kalınır.
     * window.open → native onCreateWindow overlay (opener korunur, site arkada kalır).
     */
    fun ssoAssist(): String = """
        (function(){
          if (window.__makaySso) return;
          window.__makaySso = true;
          try {
            if (navigator.credentials && navigator.credentials.get) {
              var _get = navigator.credentials.get.bind(navigator.credentials);
              navigator.credentials.get = function(opts){
                if (opts && opts.identity) {
                  return Promise.reject(new DOMException('FedCM not supported in this browser', 'NotSupportedError'));
                }
                return _get(opts);
              };
            }
          } catch (e) {}
        })();
    """.trimIndent()

    /**
     * Kaydırma dinleyicisi YOK — Samsung gibi kaydırma WebView compositor'da kalsın.
     * FAB için native [WebView.setOnScrollChangeListener] kullanılır (JS köprüsü yok).
     */
    fun watchers(
        captureLogin: Boolean,
        videoAutoplayDelayMs: Int = 1500,
        adHide: Boolean = true,
        trackingProtection: Boolean = true
    ): String = buildString {
        append(ssoAssist())
        if (trackingProtection) append(PrivacyGuardScript.ENABLE)
        append(VideoLazyPlayScript.enable(videoAutoplayDelayMs))
        append(VideoPlaybackScript.ENABLE)
        if (adHide) append(AdHideScript.ENABLE)
        if (captureLogin) {
            append("(function(){ if (window.__makayWatch) return; window.__makayWatch = true;")
            append(LOGIN)
            append("})();")
        }
    }

    private const val LOGIN = """
      function makayFindUser(root){
        if (!root || !root.querySelector) return null;
        return root.querySelector('input[type=email],input[type=text],input[name*=user i],input[name*=mail i],input[name*=login i],input[autocomplete=username],input[autocomplete=email]');
      }
      function makayGrab(form){
        var scope = form && form.querySelector ? form : document;
        var p = scope.querySelector('input[type=password]');
        if (!p || !p.value) return;
        var u = makayFindUser(scope) || makayFindUser(document);
        try {
          MakayBridge.onLogin(JSON.stringify({u: u ? u.value : '', p: p.value}));
        } catch (e) {}
      }
      function makayGrabActivePassword(){
        var list = document.querySelectorAll('input[type=password]');
        for (var i=0;i<list.length;i++){
          var p = list[i];
          if (!p || !p.value) continue;
          var form = p.form || p.closest('form') || document;
          makayGrab(form);
          return;
        }
      }
      document.addEventListener('submit', function(e){ makayGrab(e.target); }, true);
      document.addEventListener('focusin', function(e){
        var t = e.target;
        if (t && t.type === 'password') {
          try { MakayBridge.onPasswordFocus(); } catch (err) {}
        }
      }, true);
      document.addEventListener('click', function(e){
        var t = e.target;
        if (!t || !t.closest) return;
        var btn = t.closest('button,input[type=submit],[type=submit], [role=button]');
        if (!btn) return;
        var form = btn.form || btn.closest('form');
        if (form) makayGrab(form);
        else makayGrabActivePassword();
      }, true);
      window.addEventListener('pagehide', function(){ makayGrabActivePassword(); }, true);
    """
}
