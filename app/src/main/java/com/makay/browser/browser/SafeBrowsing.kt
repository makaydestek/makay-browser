package com.makay.browser.browser

import java.net.URI

/** Yerleşik zararlı / phishing host listesi (çevrimdışı koruma). */
object SafeBrowsing {

    private val blocked = setOf(
        "malware.testing.google.test",
        "ianfette.org",
        "malware.wicar.org",
        "testsecure.com",
        "phishing.example",
        "login-appleid-secure.com",
        "secure-paypal-login.net",
        "account-google-verify.com",
        "appleid-secure-login.com",
        "paypal-secure-auth.com",
        "microsoft-account-verify.net",
        "google-secure-login.xyz",
        "bankofamerica-secure-login.com",
        "chase-secure-verify.com",
        "wellsfargo-online-secure.com",
        "amazon-account-confirm.net",
        "facebook-login-secure.tk",
        "instagram-verify-account.ml",
        "whatsapp-secure-session.gq",
        "crypto-wallet-connect.xyz",
        "metamask-airdrop.top",
        "binance-secure-login.cf",
        "steamcommunity-gift.ga",
        "icloud-verify-apple.com",
        "netflix-billing-update.net",
        "spotify-premium-verify.com"
    )

    private val suspiciousPatterns = listOf(
        Regex("""(?i)(paypal|appleid|microsoft|google|bank|amazon|facebook|instagram|whatsapp|binance|metamask|steam|icloud|netflix|spotify).*(login|verify|secure|auth|confirm|update|session).*\.(tk|ml|ga|cf|gq|xyz|top|pw|cc|buzz)"""),
        Regex("""(?i)\d{1,3}(\.\d{1,3}){3}/.*(login|wallet|seed|mnemonic|private.?key|recovery)"""),
        Regex("""(?i)(wallet|seed|mnemonic|private.?key).*\.(tk|ml|ga|cf|gq|xyz|top)"""),
        Regex("""(?i)https?://[^/]*-(secure|verify|login|auth)\.(tk|ml|ga|cf|gq|xyz|top)/""")
    )

    fun isDangerous(url: String): Boolean {
        if (url.isBlank() || url.startsWith("about:", true) || url.startsWith("data:", true)) {
            return false
        }
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return false
        if (host in blocked || blocked.any { host == it || host.endsWith(".$it") }) return true
        return suspiciousPatterns.any { it.containsMatchIn(url) }
    }
}
