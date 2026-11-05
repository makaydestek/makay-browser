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
class MakayJsBridge(private val viewModel: BrowserViewModel) {
    @Volatile var pageOrigin: String = ""

    @JavascriptInterface
    fun onScroll(y: Int) {
        viewModel.onScrollY(y)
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

    fun watchers(captureLogin: Boolean, videoAutoplayDelayMs: Int = 1500): String = buildString {
        append(ssoAssist())
        append(VideoLazyPlayScript.enable(videoAutoplayDelayMs))
        append(
            """
            (function(){
              if (window.__makayWatch) return;
              window.__makayWatch = true;
              var last = 0;
              var lastShow = null;
              window.addEventListener('scroll', function(){
                var y = (window.scrollY || window.pageYOffset || 0) | 0;
                var now = Date.now();
                if (now - last < 300) return;
                var show = y > 360;
                if (lastShow === show) return;
                last = now;
                lastShow = show;
                try { MakayBridge.onScroll(y); } catch (e) {}
              }, {passive:true});
            """.trimIndent()
        )
        if (captureLogin) append(LOGIN)
        append("})();")
    }

    private const val LOGIN = """
      function makayGrab(form){
        if (!form || !form.querySelector) return;
        var p = form.querySelector('input[type=password]');
        if (!p || !p.value) return;
        var u = form.querySelector('input[type=email],input[type=text],input[name*=user i],input[name*=mail i],input[autocomplete=username]');
        try {
          MakayBridge.onLogin(JSON.stringify({u: u ? u.value : '', p: p.value}));
        } catch (e) {}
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
        var btn = t.closest('button,input[type=submit],[type=submit]');
        if (!btn) return;
        var form = btn.form || btn.closest('form');
        if (form) makayGrab(form);
      }, true);
    """
}
