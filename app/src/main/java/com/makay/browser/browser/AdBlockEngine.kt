package com.makay.browser.browser

import android.content.Context
import android.net.Uri
import com.makay.browser.data.TrackingProtection
import java.util.concurrent.ConcurrentHashMap

/** Yerleşik host tabanlı reklam / izleyici engelleme */
class AdBlockEngine(context: Context) {

    private val blockedHosts = ConcurrentHashMap.newKeySet<String>()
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
                }
            }
        }
        ANALYTICS.forEach { blockedHosts.add(it) }
    }

    /**
     * Temel: yalnız çekirdek reklam ağları.
     * Dengeli: yerleşik listenin tamamı.
     * Sıkı: dengeli liste + oturum kaydı / parmak izi alan adları.
     */
    fun shouldBlock(url: String, level: TrackingProtection): Boolean {
        if (level == TrackingProtection.OFF) return false
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return false
        // Google / Apple oturum açma uçları asla engellenmez
        if (isAuthHost(host)) return false
        val hit = when (level) {
            TrackingProtection.OFF -> false
            TrackingProtection.BASIC -> matches(host, AD_CORE)
            TrackingProtection.BALANCED -> matches(host, blockedHosts)
            TrackingProtection.STRICT -> matches(host, blockedHosts) || matches(host, STRICT_EXTRA)
        }
        if (!hit) return false
        if (matches(host, ANALYTICS) || matches(host, STRICT_EXTRA)) trackersBlocked++ else adsBlocked++
        return true
    }

    fun privacyReport(): Pair<Long, Long> = adsBlocked to trackersBlocked

    fun resetCounters() {
        adsBlocked = 0
        trackersBlocked = 0
    }

    /**
     * O(alan adı derinliği) — listedeki her host için endsWith taraması YAPMAZ.
     * Kaydırırken lazy-load isteklerinde Samsung kadar hafif kalmak için kritik.
     */
    private fun matches(host: String, set: Set<String>): Boolean {
        if (host in set) return true
        var start = 0
        while (true) {
            val dot = host.indexOf('.', start)
            if (dot < 0 || dot >= host.length - 1) return false
            val suffix = host.substring(dot + 1)
            if (suffix in set) return true
            start = dot + 1
        }
    }

    companion object {
        private fun isAuthHost(host: String): Boolean {
            if (host == "accounts.google.com" || host.endsWith(".accounts.google.com")) return true
            if (host == "account.google.com" || host == "myaccount.google.com") return true
            if (host == "oauth2.googleapis.com" || host == "www.googleapis.com") return true
            if (host == "appleid.apple.com" || host.endsWith(".appleid.apple.com")) return true
            if (host == "login.microsoftonline.com" || host.endsWith(".login.microsoftonline.com")) return true
            if (host == "login.live.com") return true
            if (host == "gstatic.com" || host.endsWith(".gstatic.com")) return true
            if (host == "google.com" || host.endsWith(".google.com")) {
                // Yalnızca hesap / GSI yolları için host bazlı muafiyet: gsi alt alanları
                if (host.startsWith("accounts.") || host.startsWith("gsi.") || host.startsWith("oauth.")) {
                    return true
                }
            }
            return false
        }

        /** Temel seviyede kesilen reklam ağları. Analitik hostlar burada yok. */
        private val AD_CORE = setOf(
            "doubleclick.net", "googleadservices.com", "googlesyndication.com",
            "adservice.google.com", "ads.yahoo.com", "adnxs.com", "advertising.com",
            "amazon-adsystem.com", "2mdn.net", "pubmatic.com", "openx.net",
            "rubiconproject.com", "criteo.com", "taboola.com", "outbrain.com",
            "ads-twitter.com", "ads.linkedin.com", "popads.net", "popcash.net",
            "adsterra.com", "fastclick.net", "serving-sys.com", "admob.com",
            "moatads.com", "adsafeprotected.com", "casalemedia.com", "bidswitch.net",
            "smartadserver.com", "adform.net"
        )

        private val ANALYTICS = setOf(
            "google-analytics.com", "googletagmanager.com", "segment.io",
            "mixpanel.com", "amplitude.com", "newrelic.com", "nr-data.net",
            "hotjar.com", "clarity.ms", "sentry-cdn.com", "chartbeat.com",
            "scorecardresearch.com", "quantserve.com", "fullstory.com",
            "mouseflow.com", "crazyegg.com"
        )

        /** Yalnızca Sıkı seviyede. Ziyaret edilen sitelerin kendisi değil. */
        private val STRICT_EXTRA = setOf(
            "fingerprintjs.com", "fpjs.io", "fingerprint.com", "api.fpjs.io",
            "logrocket.com", "lr-in.com", "inspectlet.com", "luckyorange.com",
            "hotjar.io", "sessioncam.com", "clicktale.net", "decibelinsight.net",
            "browser-intake-datadoghq.com", "logs.datadoghq.com",
            "px.ads.linkedin.com", "snap.licdn.com"
        )
    }
}
