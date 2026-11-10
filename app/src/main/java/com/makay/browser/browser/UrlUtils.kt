package com.makay.browser.browser

import android.net.Uri
import com.makay.browser.data.SearchEngine
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object UrlUtils {

    private val DOMAIN_REGEX = Regex(
        """^(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\.)+[a-zA-Z]{2,}(?::\d{1,5})?(?:[/?#].*)?$"""
    )
    private val IP_REGEX = Regex(
        """^(?:\d{1,3}\.){3}\d{1,3}(?::\d{1,5})?(?:[/?#].*)?$"""
    )
    private val LOCALHOST_REGEX = Regex(
        """^localhost(?::\d{1,5})?(?:[/?#].*)?$""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Adres çubuğu girdisi: site adresi ise https:// ekler, değilse arama motoruna gider.
     * Patterns.WEB_URL "google.com" için güvenilir değildir; bu yüzden kullanılmaz.
     */
    fun normalizeInput(input: String, engine: SearchEngine): String {
        val trimmed = input.trim()
            .trim('\u200B', '\uFEFF', '\u00A0')
        if (trimmed.isEmpty()) return "about:blank"
        if (trimmed.startsWith("about:", true)) return trimmed

        // Zaten şema var
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            return trimmed
        }
        if (trimmed.startsWith("//")) {
            return "https:$trimmed"
        }

        // Boşluk / arama niyeti
        if (trimmed.any { it.isWhitespace() }) {
            return search(trimmed, engine)
        }

        // localhost / IP
        if (LOCALHOST_REGEX.matches(trimmed) || IP_REGEX.matches(trimmed)) {
            return "http://$trimmed"
        }

        // alanadı.tld veya alanadı.tld/yol
        val candidate = trimmed.removePrefix("www.")
        if (DOMAIN_REGEX.matches(trimmed) || DOMAIN_REGEX.matches(candidate)) {
            return "https://$trimmed"
        }

        // "google." gibi yarım adres değilse ara
        return search(trimmed, engine)
    }

    private fun search(query: String, engine: SearchEngine): String =
        engine.queryUrl + URLEncoder.encode(query, StandardCharsets.UTF_8.name())

    fun displayHost(url: String): String =
        runCatching { Uri.parse(url).host }
            .getOrNull()
            ?.removePrefix("www.")
            ?.ifBlank { null }
            ?: url.takeIf { it.isNotBlank() && !it.startsWith("about:", true) }.orEmpty()

    /** Adres çubuğunda gösterim: mümkünse sade host, düzenlerken tam URL kullanılır. */
    fun displayForOmnibox(url: String): String {
        if (url.isBlank() || url.startsWith("about:", true) || url.startsWith("data:", true)) {
            return ""
        }
        return displayHost(url).ifBlank { url }
    }

    fun isHttp(url: String): Boolean =
        url.startsWith("http://", true) || url.startsWith("https://", true)

    /**
     * KVKK / gizlilik: bilinen izleme sorgu parametrelerini kaldırır (utm, fbclid, gclid…).
     * Ana belge navigasyonunda arka planda uygulanır; işlevsel query’lere dokunulmaz.
     */
    fun stripTrackingParams(url: String): String {
        if (!isHttp(url)) return url
        return runCatching {
            val uri = Uri.parse(url)
            val names = uri.queryParameterNames
            if (names.isNullOrEmpty()) return url
            val drop = TRACKING_QUERY_PARAMS
            var changed = false
            val b = uri.buildUpon().clearQuery()
            for (name in names) {
                if (name.lowercase(Locale.US) in drop) {
                    changed = true
                    continue
                }
                for (value in uri.getQueryParameters(name)) {
                    b.appendQueryParameter(name, value)
                }
            }
            if (!changed) url else b.build().toString()
        }.getOrDefault(url)
    }

    private val TRACKING_QUERY_PARAMS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id",
        "utm_reader", "utm_name", "utm_social", "utm_social-type",
        "fbclid", "gclid", "gbraid", "wbraid", "dclid", "msclkid",
        "mc_cid", "mc_eid", "_hsenc", "_hsmi", "igshid", "igsh",
        "mkt_tok", "vero_id", "yclid", "ymclid", "rb_clickid",
        "twclid", "li_fat_id", "s_kwcid", "sscid", "gclsrc"
    )

    fun translateUrl(pageUrl: String, targetLang: String = "tr"): String {
        val encoded = URLEncoder.encode(pageUrl, StandardCharsets.UTF_8.name())
        return "https://translate.google.com/translate?hl=$targetLang&sl=auto&tl=$targetLang&u=$encoded"
    }

    fun faviconLetter(title: String, url: String): String {
        val host = displayHost(url)
        val base = when {
            title.isNotBlank() && !title.equals(host, true) -> title
            host.isNotBlank() -> host
            else -> "?"
        }
        return base.firstOrNull { it.isLetterOrDigit() }
            ?.uppercase(Locale.getDefault())
            ?.toString()
            ?: "?"
    }
}
