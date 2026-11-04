package com.makay.browser.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeBrowsingTest {

    @Test
    fun allowsBlankAndAbout() {
        assertFalse(SafeBrowsing.isDangerous(""))
        assertFalse(SafeBrowsing.isDangerous("about:blank"))
        assertFalse(SafeBrowsing.isDangerous("data:text/html,hi"))
    }

    @Test
    fun blocksKnownHost() {
        assertTrue(SafeBrowsing.isDangerous("https://ianfette.org/payload"))
    }

    @Test
    fun allowsNormalSite() {
        assertFalse(SafeBrowsing.isDangerous("https://www.google.com/"))
    }

    @Test
    fun flagsSuspiciousTldPattern() {
        assertTrue(SafeBrowsing.isDangerous("https://paypal-secure-login.tk/auth"))
    }
}
