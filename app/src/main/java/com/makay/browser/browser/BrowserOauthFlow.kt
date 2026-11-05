package com.makay.browser.browser

import android.net.Uri

/**
 * Samsung Internet tarzı «Google ile giriş» modeli (WebView eşleniği).
 *
 * Samsung Internet tam Chromium motorudur (Android WebView değil):
 * 1) Tek tarayıcı profili / ortak çerez kavanozu → google.com oturumu sahibinden OAuth’ta da geçerli
 * 2) window.open gerçek alt pencere açar; [window.opener] korunur
 * 3) Google bitince ya siteye HTTP redirect ya da opener.postMessage + window.close
 * 4) Gizli mod ayrı profil (Makay secretMode ile aynı fikir)
 *
 * Makay WebView’de Chromium popup’ının karşılığı:
 * - Ana WebView = site (opener) yerinde kalır
 * - OAuth WebView = üst katman (Samsung’daki hesap penceresi)
 * - CookieManager paylaşılır (tek profil)
 * - Bitişte: callback URL ana sekmede açılır veya ana sekme yenilenir (oturum çerezleri ortak)
 */
object BrowserOauthFlow {

    fun isAuthOrAccountUrl(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase().orEmpty()
        if (host.isEmpty()) return false
        if (host == "accounts.google.com" || host.endsWith(".accounts.google.com")) return true
        if (host == "account.google.com" || host == "myaccount.google.com") return true
        if (host.endsWith(".google.com") && (
                host.startsWith("accounts.") ||
                    host.startsWith("oauth.") ||
                    host.startsWith("gsi.") ||
                    "signin" in host
                )
        ) return true
        if (host == "appleid.apple.com" || host.endsWith(".appleid.apple.com")) return true
        if (host == "login.microsoftonline.com" || host.endsWith(".login.microsoftonline.com")) return true
        if (host == "login.live.com" || host == "account.live.com") return true
        if (host.endsWith("facebook.com") && (
                "oauth" in url || "dialog" in url || "/login" in url || "facebook.com/v" in url
                )
        ) return true
        val path = uri.path.orEmpty().lowercase()
        return "oauth" in path || "/o/oauth2" in path || "/gsi/" in path
    }

    fun isCompletionPage(url: String): Boolean {
        if (url.isBlank()) return false
        val lower = url.lowercase()
        if (lower == "about:blank" || lower.startsWith("about:blank")) return true
        if ("/gsi/status" in lower) return true
        if ("oauth2/close" in lower || "/signin/close" in lower) return true
        if ("postmessagerelay" in lower || "rpc/postmessage" in lower) return true
        return false
    }

    fun isCallbackUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (isAuthOrAccountUrl(url)) return false
        return "code=" in lower || "id_token=" in lower || "access_token=" in lower ||
            "openid.assoc" in lower || "openid.signed" in lower ||
            ("state=" in lower && ("scope=" in lower || "authuser=" in lower))
    }

    fun hostsRelated(a: String, b: String): Boolean {
        val ha = hostKey(a) ?: return false
        val hb = hostKey(b) ?: return false
        return ha == hb || ha.endsWith(".$hb") || hb.endsWith(".$ha")
    }

    fun hostKey(url: String): String? =
        runCatching { Uri.parse(url).host?.lowercase()?.removePrefix("www.") }.getOrNull()

    /** Google URL içindeki continue / redirect_uri → site adresi */
    fun extractContinueTarget(url: String): String? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val keys = listOf("continue", "redirect_uri", "return", "return_url", "next", "followup")
        for (key in keys) {
            val raw = uri.getQueryParameter(key) ?: continue
            if (!raw.startsWith("http://") && !raw.startsWith("https://")) continue
            if (isAuthOrAccountUrl(raw)) {
                extractContinueTarget(raw)?.let { return it }
                continue
            }
            return raw
        }
        // ss_domain yalnızca kök; tam callback değil — yine de https kökü döndürmeyi dene
        val ss = uri.getQueryParameter("ss_domain")?.trim().orEmpty()
        if (ss.startsWith("http://") || ss.startsWith("https://")) return ss
        return null
    }

    /**
     * Popup URL’si siteye dönüş mü?
     * @return ana WebView’de açılacak adres; null = popup’ta devam
     */
    fun resolveReturnToSite(openerUrl: String, popupUrl: String): String? {
        if (popupUrl.isBlank() || popupUrl.startsWith("about:", true)) return null
        if (!popupUrl.startsWith("http")) return null
        if (!isAuthOrAccountUrl(popupUrl)) {
            if (isCallbackUrl(popupUrl) || hostsRelated(openerUrl, popupUrl)) return popupUrl
        }
        return extractContinueTarget(popupUrl)?.takeIf { !isAuthOrAccountUrl(it) }
    }
}
