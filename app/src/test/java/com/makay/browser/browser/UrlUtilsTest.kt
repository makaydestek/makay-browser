package com.makay.browser.browser

import com.makay.browser.data.SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** android.net.Uri kullanmayan / şema düzeyindeki kontroller. */
class UrlUtilsTest {

    @Test
    fun normalize_addsHttpsToDomain() {
        assertEquals(
            "https://example.com",
            UrlUtils.normalizeInput("example.com", SearchEngine.GOOGLE)
        )
    }

    @Test
    fun normalize_keepsExistingScheme() {
        assertEquals(
            "http://example.com/a",
            UrlUtils.normalizeInput("http://example.com/a", SearchEngine.GOOGLE)
        )
    }

    @Test
    fun normalize_searchOnWhitespace() {
        val out = UrlUtils.normalizeInput("makay browser", SearchEngine.DUCKDUCKGO)
        assertTrue(out.startsWith("https://duckduckgo.com/?q="))
        assertTrue(out.contains("makay"))
    }

    @Test
    fun normalize_localhostUsesHttp() {
        assertEquals("http://localhost:8080", UrlUtils.normalizeInput("localhost:8080", SearchEngine.GOOGLE))
    }

    @Test
    fun isHttp_detectsSchemes() {
        assertTrue(UrlUtils.isHttp("https://a.com"))
        assertTrue(UrlUtils.isHttp("http://a.com"))
        assertFalse(UrlUtils.isHttp("about:blank"))
    }
}
