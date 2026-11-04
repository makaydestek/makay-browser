package com.makay.browser.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkIntegrityVerifierTest {

    @Test
    fun trusted_githubReleaseDownload() {
        assertTrue(
            ApkIntegrityVerifier.isTrustedGitHubReleaseUrl(
                "https://github.com/makaydestek/makay-browser/releases/download/1.0.10/MakayBrowser_v1.0.10.apk",
                owner = "makaydestek",
                repo = "makay-browser"
            )
        )
    }

    @Test
    fun rejects_otherRepo() {
        assertFalse(
            ApkIntegrityVerifier.isTrustedGitHubReleaseUrl(
                "https://github.com/evil/repo/releases/download/1.0.0/x.apk",
                owner = "makaydestek",
                repo = "makay-browser"
            )
        )
    }

    @Test
    fun rejects_http() {
        assertFalse(
            ApkIntegrityVerifier.isTrustedGitHubReleaseUrl(
                "http://github.com/makaydestek/makay-browser/releases/download/1.0.0/x.apk"
            )
        )
    }

    @Test
    fun objectsHost_requiresApkHint() {
        assertFalse(
            ApkIntegrityVerifier.isTrustedGitHubReleaseUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/123/secret.bin"
            )
        )
        assertTrue(
            ApkIntegrityVerifier.isTrustedGitHubReleaseUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/123/MakayBrowser_v1.0.10.apk"
            )
        )
    }

    @Test
    fun parseSha256_fromChecksumLine() {
        val text = "a".repeat(64) + "  MakayBrowser_v1.0.10.apk\n"
        assertEquals("a".repeat(64), ApkIntegrityVerifier.parseSha256Fingerprint(text, "MakayBrowser_v1.0.10.apk"))
    }
}
