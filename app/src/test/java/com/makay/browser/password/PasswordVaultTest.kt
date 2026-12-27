package com.makay.browser.password

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordVaultTest {

    @Test
    fun passwordOrigin_acceptsHttpsAndNormalizesDefaultPort() {
        assertEquals("https://example.com", passwordOrigin("https://example.com/login"))
        assertEquals("https://example.com", passwordOrigin("https://EXAMPLE.com:443/login"))
        assertEquals("https://example.com:8443", passwordOrigin("https://example.com:8443/login"))
    }

    @Test
    fun passwordOrigin_rejectsInsecureOrMalformedUrls() {
        assertNull(passwordOrigin("http://example.com/login"))
        assertNull(passwordOrigin("https://user:pass@example.com/"))
        assertNull(passwordOrigin("https:///nohost"))
        assertNull(passwordOrigin("not a url"))
        assertNull(passwordOrigin("javascript:alert(1)"))
    }

    @Test
    fun matchesUrl_requiresExactHttpsOrigin() {
        val cred = SavedCredential(host = "example.com", username = "u", password = "p")
        assertTrue(cred.matchesUrl("https://example.com/account"))
        assertTrue(cred.matchesUrl("https://example.com:443/account"))
        assertFalse(cred.matchesUrl("http://example.com/account"))
        assertFalse(cred.matchesUrl("https://evil.example.com/account"))
        assertFalse(cred.matchesUrl("https://example.com.evil.net/"))
        assertFalse(cred.matchesUrl("https://example.com:8443/"))
    }

    @Test
    fun matchesUrl_usesStoredOriginAndRejectsDifferentPort() {
        val cred = SavedCredential(
            host = "example.com",
            username = "u",
            password = "p",
            origin = "https://example.com:8443"
        )
        assertTrue(cred.matchesUrl("https://example.com:8443/login"))
        assertFalse(cred.matchesUrl("https://example.com/login"))
    }

    @Test
    fun matchesUrl_rejectsSchemeWithUserInfo() {
        val cred = SavedCredential(host = "example.com", username = "u", password = "p")
        assertFalse(cred.matchesUrl("https://example.com@evil.net/"))
        assertFalse(cred.matchesUrl("https://user@example.com/"))
    }
}
