package com.makay.browser.browser

import android.net.Uri

/** Yerleşik zararlı / phishing host listesi (çevrimdışı koruma). */
object SafeBrowsing {

    private val blocked = setOf(
        "malware.testing.google.test",
        "ianfette.org",
        "malware.wicar.org",
        "testsecure.com",
        "phishing.example",
        // Bilinen sahte/phishing kalıpları (örnek set)
        "login-appleid-secure.com",
        "secure-paypal-login.net",
        "account-google-verify.com"
    )

    private val suspiciousPatterns = listOf(
        Regex("""(?i)(paypal|appleid|microsoft|google|bank).*(login|verify|secure).*\.(tk|ml|ga|cf|gq|xyz|top)"""),
        Regex("""(?i)\d{1,3}(\.\d{1,3}){3}/.*(login|wallet|seed|mnemonic)""")
    )

    fun isDangerous(url: String): Boolean {
        if (url.isBlank() || url.startsWith("about:", true) || url.startsWith("data:", true)) {
            return false
        }
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return false
        if (host in blocked || blocked.any { host.endsWith(".$it") }) return true
        return suspiciousPatterns.any { it.containsMatchIn(url) }
    }
}
