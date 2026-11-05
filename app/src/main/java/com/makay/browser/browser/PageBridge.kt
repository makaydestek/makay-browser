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
     *
     * Popup WebView'de Google hesap sayfası çoğu zaman boş açılıp window.close() ile kapanır.
     * www.google.com.tr ile aynı yol: hesap URL'sini **aynı sekmede** aç (redirect ile siteye dönüş).
     */
    fun ssoAssist(): String = """
        (function(){
          if (window.__makaySso) return;
          window.__makaySso = true;
          function isAuth(u){
            u = String(u || '');
            return /accounts\.google\.|account\.google\.|appleid\.apple\.|login\.microsoftonline\.|login\.live\.|oauth2\.googleapis\.|facebook\.com\/.*(oauth|login|dialog)|\/o\/oauth2|\/gsi\//i.test(u);
          }
          function goAuth(u){
            try { window.location.assign(u); } catch (e) {}
            return {
              closed: false,
              close: function(){},
              focus: function(){},
              blur: function(){},
              postMessage: function(){},
              location: {
                href: u,
                assign: function(x){ try { window.location.assign(x); } catch (e) {} },
                replace: function(x){ try { window.location.replace(x); } catch (e) {} }
              }
            };
          }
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
          try {
            var _open = window.open;
            window.open = function(url, name, specs){
              var u = url == null ? '' : String(url);
              if (isAuth(u)) return goAuth(u);
              var w = null;
              try { w = _open.call(window, url, name, specs); } catch (err) {}
              return w;
            };
          } catch (e3) {}
          // target=_blank hesap linklerini de aynı sekmede tut
          try {
            document.addEventListener('click', function(ev){
              var t = ev.target;
              if (!t || !t.closest) return;
              var a = t.closest('a[href]');
              if (!a) return;
              var href = a.href || '';
              if (!isAuth(href)) return;
              if (a.target === '_blank' || (a.getAttribute('rel') || '').indexOf('noopener') >= 0) {
                ev.preventDefault();
                ev.stopPropagation();
                goAuth(href);
              }
            }, true);
          } catch (e4) {}
        })();
    """.trimIndent()

    fun watchers(captureLogin: Boolean): String = buildString {
        append(ssoAssist())
        append(
            """
            (function(){
              if (window.__makayWatch) return;
              window.__makayWatch = true;
              var last = 0;
              window.addEventListener('scroll', function(){
                var y = (window.scrollY || window.pageYOffset || 0) | 0;
                var now = Date.now();
                if (now - last < 120) return;
                last = now;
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
