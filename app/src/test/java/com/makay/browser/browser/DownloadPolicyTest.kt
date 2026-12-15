package com.makay.browser.browser

import org.junit.Assert.*
import org.junit.Test

class DownloadPolicyTest {
    @Test fun usesPdfAndApkHandlersForGenericResponses() {
        assertEquals("application/pdf", DownloadPolicy.mime("belge.PDF", "application/octet-stream"))
        assertEquals(DownloadPolicy.APK, DownloadPolicy.mime("app (1).apk", null))
    }

    @Test fun removesPathAndControlCharacters() {
        assertEquals("_dir_a_.pdf", DownloadPolicy.safeName("../dir/a\n.pdf"))
        assertEquals("indirme", DownloadPolicy.safeName(".."))
        assertTrue(DownloadPolicy.safeName("a".repeat(300) + ".apk").endsWith(".apk"))
    }

    @Test fun limitsRefererToOriginOnCrossSiteRequests() {
        val page = "https://example.org/list?q=private#anchor"
        assertEquals("https://example.org/", DownloadPolicy.referer(page, "https://cdn.example.org/a"))
        assertEquals("https://example.org/list?q=private", DownloadPolicy.referer(page, "https://example.org/a"))
        assertNull(DownloadPolicy.referer(page, "http://example.org/a"))
        assertNull(DownloadPolicy.referer("file:///data/local", "https://example.org/a"))
    }

    @Test fun distinguishesFailureReasons() {
        assertTrue(DownloadPolicy.label("failed:123:403").contains("Erişim"))
        assertTrue(DownloadPolicy.label("failed:123:1006").contains("yetersiz"))
        assertTrue(DownloadPolicy.label("failed:123:503").contains("503"))
        assertEquals("İndirildi", DownloadPolicy.label("completed:123"))
    }
}
