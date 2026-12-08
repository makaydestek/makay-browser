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
    fun supportsWildcardBrandFilters() {
        assertTrue(UserAdFilterMatcher.matches("Multwin 2.000 TL bonus", setOf("*Multwin*")))
        assertTrue(UserAdFilterMatcher.matches("cdn.example/ad/B20/video.m3u8", setOf("*/ad/*")))
        assertFalse(UserAdFilterMatcher.matches("Meritbet bonus", setOf("*Multwin*")))
    }

    @Test
    fun blankTermsNeverMatchAndUnrelatedContentPasses() {
        assertFalse(UserAdFilterMatcher.matches("https://video.example/watch", setOf("", "   ")))
        assertFalse(UserAdFilterMatcher.matches("https://video.example/watch", setOf("B20", "Meritbet")))
    }
}
