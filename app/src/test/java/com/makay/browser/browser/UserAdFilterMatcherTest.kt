package com.makay.browser.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserAdFilterMatcherTest {
    @Test
    fun matchesUserTermsCaseInsensitively() {
        assertTrue(UserAdFilterMatcher.matches("https://cdn.example/ad/B20/master.m3u8", setOf("b20")))
        assertTrue(UserAdFilterMatcher.matches("MeritBet bonus", setOf("MERITBET")))
    }

    @Test
    fun blankTermsNeverMatchAndUnrelatedContentPasses() {
        assertFalse(UserAdFilterMatcher.matches("https://video.example/watch", setOf("", "   ")))
        assertFalse(UserAdFilterMatcher.matches("https://video.example/watch", setOf("B20", "Meritbet")))
    }
}
