package com.makay.browser.browser

import android.net.Uri
import android.util.Patterns
import com.makay.browser.data.SearchEngine
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object UrlUtils {

    fun normalizeInput(input: String, engine: SearchEngine): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return "about:blank"
        if (trimmed.startsWith("about:", true)) return trimmed
        val hasScheme = trimmed.contains("://")
        val looksLikeUrl = Patterns.WEB_URL.matcher(trimmed).matches() ||
            (trimmed.contains('.') && !trimmed.contains(' '))
        return when {
            looksLikeUrl && hasScheme -> trimmed
            looksLikeUrl -> "https://$trimmed"
            else -> engine.queryUrl + URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        }
    }

    fun displayHost(url: String): String =
        runCatching { Uri.parse(url).host }.getOrNull()?.removePrefix("www.") ?: url

    fun isHttp(url: String): Boolean =
        url.startsWith("http://", true) || url.startsWith("https://", true)

    fun translateUrl(pageUrl: String, targetLang: String = "tr"): String {
        val encoded = URLEncoder.encode(pageUrl, StandardCharsets.UTF_8.name())
        return "https://translate.google.com/translate?hl=$targetLang&sl=auto&tl=$targetLang&u=$encoded"
    }
}
