package com.makay.browser.browser

import android.content.Context
import android.net.Uri
import java.util.concurrent.ConcurrentHashMap

/** Yerleşik host tabanlı reklam / izleyici engelleme */
class AdBlockEngine(context: Context) {

    private val blockedHosts = ConcurrentHashMap.newKeySet<String>()
    private val trackerHosts = ConcurrentHashMap.newKeySet<String>()
    @Volatile var adsBlocked: Long = 0
        private set
    @Volatile var trackersBlocked: Long = 0
        private set

    init {
        runCatching {
            context.assets.open("adblock_hosts.txt").bufferedReader().useLines { lines ->
                lines.forEach { raw ->
                    val line = raw.trim()
                    if (line.isEmpty() || line.startsWith("#")) return@forEach
                    blockedHosts.add(line.lowercase())
                    trackerHosts.add(line.lowercase())
                }
            }
        }
        // Ek bilinen izleyiciler
        listOf(
            "google-analytics.com", "googletagmanager.com", "segment.io",
            "mixpanel.com", "amplitude.com", "newrelic.com"
        ).forEach { trackerHosts.add(it) }
    }

    fun shouldBlock(url: String, blockAds: Boolean, blockTrackers: Boolean): Boolean {
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return false
        if (blockAds && matches(host, blockedHosts)) {
            adsBlocked++
            return true
        }
        if (blockTrackers && matches(host, trackerHosts)) {
            trackersBlocked++
            return true
        }
        return false
    }

    fun privacyReport(): Pair<Long, Long> = adsBlocked to trackersBlocked

    fun resetCounters() {
        adsBlocked = 0
        trackersBlocked = 0
    }

    private fun matches(host: String, set: Set<String>): Boolean {
        if (host in set) return true
        return set.any { host == it || host.endsWith(".$it") }
    }
}
