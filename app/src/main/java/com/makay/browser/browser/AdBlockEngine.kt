package com.makay.browser.browser

import android.content.Context
import android.net.Uri
import com.makay.browser.data.TrackingProtection
import java.util.concurrent.ConcurrentHashMap

/**
 * Yerleşik reklam / izleyici engelleme.
 *
 * uBlock Origin yaklaşımı (APK içi, uzak EasyList yok):
 * 1) Ağ engeli — istek tarayıcıdan çıkmadan kesilir
 * 2) Yol / desen engeli — EasyList tarzı alt kaynak kalıpları
 * 3) Kozmetik gizleme — [AdHideScript] (ayrı)
 * 4) Allowlist — içerik CDN / oturum yanlış pozitiflerini korur
 *
 * İlham: uBO varsayılan listeleri (EasyList, EasyPrivacy, Peter Lowe) + TR reklam sunucuları.
 */
class AdBlockEngine(context: Context) {

    private val blockedHosts = ConcurrentHashMap.newKeySet<String>()
    private val gamblingHosts = ConcurrentHashMap.newKeySet<String>()
    @Volatile var adsBlocked: Long = 0
        private set
    @Volatile var trackersBlocked: Long = 0
        private set

    init {
        loadHostAsset(context, "adblock_hosts.txt", blockedHosts)
        loadHostAsset(context, "gambling_ad_hosts.txt", gamblingHosts)
        ANALYTICS.forEach { blockedHosts.add(it) }
        GAMBLING_AFFILIATE_CORE.forEach { gamblingHosts.add(it) }
    }

    private fun loadHostAsset(context: Context, name: String, into: MutableSet<String>) {
        runCatching {
            context.assets.open(name).bufferedReader().useLines { lines ->
                lines.forEach { raw ->
                    val line = raw.trim()
                    if (line.isEmpty() || line.startsWith("#")) return@forEach
                    into.add(line.lowercase())
                }
            }
        }
    }

    /**
     * Temel: çekirdek reklam ağları + video + bahis.
     * Dengeli: yerleşik listenin tamamı + yol kalıpları.
     * Sıkı: dengeli + parmak izi / oturum kaydı alan adları.
     */
    fun shouldBlock(
        url: String,
        level: TrackingProtection,
        isMainFrame: Boolean = false
    ): Boolean {
        if (level == TrackingProtection.OFF) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (isAllowlisted(host)) return false

        // Video VAST/IMA — Temel+
        if (isVideoAdRequest(url, host)) {
            adsBlocked++
            return true
        }
        // Bahis / iddaa / casino — Temel+
        if (isGamblingAdRequest(url, host, isMainFrame)) {
            adsBlocked++
            return true
        }
        // EasyList tarzı yol kalıpları — yalnızca alt kaynak (ana belgeyi bozma)
        if (!isMainFrame && level != TrackingProtection.BASIC && isPathAdRequest(url)) {
            adsBlocked++
            return true
        }

        val hit = when (level) {
            TrackingProtection.OFF -> false
            TrackingProtection.BASIC ->
                matches(host, AD_CORE) || matches(host, VIDEO_AD_HOSTS)
            TrackingProtection.BALANCED ->
                matches(host, blockedHosts) || matches(host, VIDEO_AD_HOSTS)
            TrackingProtection.STRICT ->
                matches(host, blockedHosts) || matches(host, VIDEO_AD_HOSTS) ||
                    matches(host, STRICT_EXTRA)
        }
        if (!hit) return false
        // Ana çerçevede yalnızca saf reklam / izleyici köklerini kes
        // (içerik sitesi yanlışlıkla listede olsa bile gezinmeyi bozma)
        if (isMainFrame && !isPureAdOrTrackerHost(host)) return false

        if (matches(host, ANALYTICS) || matches(host, STRICT_EXTRA)) trackersBlocked++ else adsBlocked++
        return true
    }

    private fun isPureAdOrTrackerHost(host: String): Boolean =
        matches(host, AD_CORE) ||
            matches(host, VIDEO_AD_HOSTS) ||
            matches(host, ANALYTICS) ||
            matches(host, GAMBLING_AFFILIATE_CORE) ||
            matches(host, STRICT_EXTRA)

    private fun isVideoAdRequest(url: String, host: String): Boolean {
        if (matches(host, VIDEO_AD_HOSTS)) return true
        val u = url.lowercase()
        return VIDEO_AD_PATH_MARKERS.any { it in u }
    }

    private fun isPathAdRequest(url: String): Boolean {
        val u = url.lowercase()
        // Çok kısa / belirsiz URL’lerde yanlış pozitif riskini azalt
        if (u.length < 16) return false
        return NETWORK_PATH_MARKERS.any { it in u }
    }

    private fun isGamblingAdRequest(url: String, host: String, isMainFrame: Boolean): Boolean {
        if (matches(host, GAMBLING_AFFILIATE_CORE)) return true
        if (isMainFrame) return false
        if (matches(host, gamblingHosts)) return true
        if (hostLooksLikeGambling(host)) return true
        val u = url.lowercase()
        return GAMBLING_URL_MARKERS.any { it in u }
    }

    private fun hostLooksLikeGambling(host: String): Boolean {
        val labels = host.split('.')
        for (label in labels) {
            if (label in GAMBLING_HOST_LABELS) return true
            if (GAMBLING_HOST_CONTAINS.any { it in label }) return true
            if (GAMBLING_NUMBERED_BRAND.matches(label)) return true
        }
        return false
    }

    fun privacyReport(): Pair<Long, Long> = adsBlocked to trackersBlocked

    fun resetCounters() {
        adsBlocked = 0
        trackersBlocked = 0
    }

    /** O(alan adı derinliği) — listedeki her host için endsWith taraması yok. */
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
        /** uBO @@ istisnaları — içerik / oturum CDN’leri asla kesilmez */
        private fun isAllowlisted(host: String): Boolean {
            if (isAuthHost(host)) return true
            if (host in ALLOW_EXACT || matchesAllow(host)) return true
            return false
        }

        private fun matchesAllow(host: String): Boolean {
            var start = 0
            while (true) {
                val dot = host.indexOf('.', start)
                if (dot < 0 || dot >= host.length - 1) return false
                if (host.substring(dot + 1) in ALLOW_SUFFIX) return true
                start = dot + 1
            }
        }

        private fun isAuthHost(host: String): Boolean {
            if (host == "accounts.google.com" || host.endsWith(".accounts.google.com")) return true
            if (host == "account.google.com" || host == "myaccount.google.com") return true
            if (host == "oauth2.googleapis.com" || host == "www.googleapis.com") return true
            if (host == "appleid.apple.com" || host.endsWith(".appleid.apple.com")) return true
            if (host == "login.microsoftonline.com" || host.endsWith(".login.microsoftonline.com")) return true
            if (host == "login.live.com") return true
            if (host == "gstatic.com" || host.endsWith(".gstatic.com")) return true
            if (host == "google.com" || host.endsWith(".google.com")) {
                if (host.startsWith("accounts.") || host.startsWith("gsi.") || host.startsWith("oauth.")) {
                    return true
                }
            }
            return false
        }

        private val ALLOW_EXACT = setOf(
            "ytimg.com", "i.ytimg.com", "s.ytimg.com", "ggpht.com",
            "googlevideo.com", "jnn-pa.googleapis.com",
            "fonts.googleapis.com", "fonts.gstatic.com",
            "maps.googleapis.com", "maps.gstatic.com",
            "clients1.google.com", "clients2.google.com", "clients4.google.com",
            "play.google.com", "lh3.googleusercontent.com",
            "fbcdn.net", "scontent.xx.fbcdn.net",
            "cdninstagram.com", "twimg.com", "abs.twimg.com",
            "redditstatic.com", "redditmedia.com", "redd.it",
            "tiktokcdn.com", "tiktokv.com", "musical.ly"
        )

        private val ALLOW_SUFFIX = setOf(
            "ytimg.com", "ggpht.com", "googlevideo.com", "gstatic.com",
            "googleusercontent.com", "fbcdn.net", "cdninstagram.com",
            "twimg.com", "redditstatic.com", "redditmedia.com",
            "tiktokcdn.com", "tiktokv.com", "akamaihd.net"
        )

        private val VIDEO_AD_HOSTS = setOf(
            "imasdk.googleapis.com", "googleads.g.doubleclick.net",
            "googleads4.g.doubleclick.net", "googleads.g.doubleclick.net",
            "pubads.g.doubleclick.net", "securepubads.g.doubleclick.net",
            "pagead2.googlesyndication.com", "tpc.googlesyndication.com",
            "ade.googlesyndication.com", "ad.youtube.com", "s0.2mdn.net",
            "s1.2mdn.net", "s2.2mdn.net", "static.doubleclick.net", "ad.doubleclick.net",
            "video-ad-stats.googlesyndication.com", "partnerad.l.doubleclick.net",
            "adserver.adtech.de", "ads.stickyadstv.com", "cdn.adsafeprotected.com",
            "pixel.adsafeprotected.com", "static.adsafeprotected.com",
            "fwmrm.net", "v.fwmrm.net",
            "adservice.google.com", "pagead.l.doubleclick.net",
            "ads.mopub.com", "ads.yahoo.com", "ads.twitter.com",
            "an.facebook.com", "advertising.amazon.com",
            "secure-assets.rubiconproject.com", "eus.rubiconproject.com",
            "acdn.adnxs.com", "ib.adnxs.com", "secure.cdn.fastclick.net",
            "ads.exoclick.com", "syndication.exoclick.com",
            "cdn.adledge.com", "engine.adzerk.net",
            "servedby.flashtalking.com", "cdn.flashtalking.com",
            "adserver.ctasnet.com",
            "wrappers.moatads.com", "js.moatads.com",
            "btloader.com", "api.btloader.com",
            "connatix.com", "cds.connatix.com", "vidoomy.com",
            "aniview.com", "playwire.com", "primis.tech"
        )

        private val VIDEO_AD_PATH_MARKERS = listOf(
            "/pagead/", "/pagead2/", "/pcs/view", "/pcs/click",
            "/vast/", "/vmap/", "vast.xml", "vmap.xml",
            "/ima3.js", "/ima3_debug.js", "/imasdk/",
            "/ad_status.js", "/activeview", "/sponsorship/",
            "ad_type=video", "output=xml_vast",
            "/video_ads_", "/get_video_info?adformat", "adformat=",
            "iu_parts=", "/gampad/", "/adunit/",
            "doubleclick.net/gampad", "/ads?ad_type",
            "/api/stats/ads", "/ptracking", "/pagead/adview",
            "/pagead/conversion", "/pagead/gen_204",
            "get_midroll_", "/ad_break", "/adbreak/",
            "yt_ad", "/videoplayback/ad",
            "innovid.com", "spotxchange.com", "teads.tv",
            "/adsystem/", "amazon-adsystem",
            "googlesyndication.com/pagead",
            "doubleclick.net/pagead"
        )

        /**
         * EasyList general_block tarzı yol kalıpları (yalnızca alt kaynak).
         * Bilinçli olarak dar tutuldu — `/ads/` gibi geniş kalıplar yok.
         */
        private val NETWORK_PATH_MARKERS = listOf(
            "adsbygoogle", "/pagead/", "/pagead2/",
            "/js/ads.js", "/js/ads.min.js", "/ads.js?", "/ad.js?",
            "/banner.js", "/banner.min.js",
            "/popunder", "popunder.js", "/smartpop/",
            "/ad-manager/", "/ads-manager/",
            "/gpt.js", "/gpt/pubads", "/pubads_",
            "googlesyndication", "googleadservices",
            "doubleclick.net", "amazon-adsystem",
            "/adserver/", "/ad-server/",
            "/sponsor.js", "/sponsored.js",
            "/prebid", "/hb.js", "/headerbidding",
            "adservice.google", "/pagead/js/",
            "/video_ads_", "/get_midroll",
            "taboola.com", "outbrain.com", "mgid.com",
            "revcontent.com", "contentad.net",
            "exoclick.com", "juicyads.com", "propellerads",
            "popads.net", "popcash.net", "adsterra",
            "/a_kutu/", "pageskin-reklam"
        )

        private val GAMBLING_AFFILIATE_CORE = setOf(
            "reklamstore.com", "adbetnetwork.com", "adbetnet.com",
            "artemisaffiliates.com", "fvbaffiliate.com", "winaffiliates.com",
            "winaffiliates1.com", "vdaffiliates.com", "noxaffiliates.com",
            "rotabetaffiliates.com", "betburdaaffiliates.com",
            "betbooaffiliates.com", "partners.betbooaffiliates.com",
            "superbahisaffiliates248.com", "partner.superbahisaffiliates248.com",
            "bethub.io", "partnerx.bethub.io", "betwinnerpromo.com",
            "vegabet.net", "hepaffiliates.com", "marsaffiliates.com",
            "erosaffiliates.com", "ruyabet-affiliate.com",
            "o-networkaffiliates.com",
            "reklam.bahisanaliz.com", "reklam.bahisanaliz2.com",
            "adbreak.net", "adhouse.pro", "theadx.com", "makroo.com",
            "gmgreklam.com", "reklam7.com", "reklam8.net",
            "reklamaction.com", "reklamagaci.com", "reklamatik.com",
            "reklamnative.com", "piaads.com", "nativendo.com",
            "clickmerkez.com", "bwcdn.xyz", "bwtsrv.com"
        )

        private val GAMBLING_HOST_LABELS = setOf(
            "iddaa", "casibom", "casinomaxi", "meritking",
            "jojobet", "betboo", "superbahis", "mobilbahis", "betnano",
            "betebet", "holiganbet", "marsbahis", "matadorbet", "kralbet",
            "sekabet", "betpas", "rombahis", "imajbet", "betcup", "betasus",
            "betx", "bets10", "bet10", "casinoroyal", "casino-royal",
            "axbet", "axbetb", "axbetb2", "supertotobet", "supertolobet",
            "goldenbahis", "grandpashabet", "pusulabet", "restbet",
            "baywin", "betpark", "betlike", "betwoon", "betturkey",
            "casinoroyaltr", "iddaabets", "iddaabet", "canlibahis"
        )

        private val GAMBLING_HOST_CONTAINS = listOf(
            "bahis", "iddaa", "casibom", "casinomaxi",
            "mobilbahis", "meritking", "jojobet", "betboo", "superbahis",
            "holiganbet", "marsbahis", "matadorbet", "kralbet", "sekabet",
            "betpas", "rombahis", "imajbet", "betnano", "betebet",
            "betasus", "betcup", "casinoroyal", "casino-royal",
            "canlibahis", "canli-bahis", "slotcasino", "livecasino",
            "casinosite", "betting-ad", "gambling-ad"
        )

        private val GAMBLING_NUMBERED_BRAND = Regex(
            """(?i)(?:\d+)?(?:casibom|casinomaxi|mobilbahis|meritking|jojobet|betboo|superbahis|holiganbet|marsbahis|matadorbet|kralbet|sekabet|betpas|rombahis|imajbet|betnano|betebet|betasus|betcup|bets?10|axbet|casinoroyal|bahis|casino)(?:\d+[a-z]*)?"""
        )

        private val GAMBLING_URL_MARKERS = listOf(
            "casinoroyal", "casino-royal", "casino_royal",
            "casibom", "jojobet", "mobilbahis", "meritking",
            "superbahis", "holiganbet", "marsbahis", "matadorbet",
            "betboo", "casinomaxi", "betnano", "betasus", "betcup",
            "canli-bahis", "canlibahis", "kralbet", "sekabet",
            "imajbet", "betpas", "rombahis", "iddaabets",
            "btag=", "/go/bet", "/goto/casino",
            "pageskin-reklam", "/a_kutu/", "kutu_iddaa",
            "reklamstore", "adbetnetwork", "winaffiliates"
        )

        private val AD_CORE = setOf(
            "doubleclick.net", "googleadservices.com", "googlesyndication.com",
            "adservice.google.com", "ads.yahoo.com", "adnxs.com", "advertising.com",
            "amazon-adsystem.com", "2mdn.net", "pubmatic.com", "openx.net",
            "rubiconproject.com", "criteo.com", "taboola.com", "outbrain.com",
            "ads-twitter.com", "ads.linkedin.com", "popads.net", "popcash.net",
            "adsterra.com", "fastclick.net", "serving-sys.com", "admob.com",
            "moatads.com", "adsafeprotected.com", "casalemedia.com", "bidswitch.net",
            "smartadserver.com", "adform.net", "mgid.com", "revcontent.com",
            "exoclick.com", "juicyads.com", "propellerads.com", "media.net",
            "teads.tv", "connatix.com", "pixad.com.tr", "reklamstore.com"
        ) + VIDEO_AD_HOSTS

        private val ANALYTICS = setOf(
            "google-analytics.com", "googletagmanager.com", "segment.io",
            "mixpanel.com", "amplitude.com", "newrelic.com", "nr-data.net",
            "hotjar.com", "clarity.ms", "sentry-cdn.com", "chartbeat.com",
            "scorecardresearch.com", "quantserve.com", "fullstory.com",
            "mouseflow.com", "crazyegg.com"
        )

        private val STRICT_EXTRA = setOf(
            "fingerprintjs.com", "fpjs.io", "fingerprint.com", "api.fpjs.io",
            "logrocket.com", "lr-in.com", "inspectlet.com", "luckyorange.com",
            "hotjar.io", "sessioncam.com", "clicktale.net", "decibelinsight.net",
            "browser-intake-datadoghq.com", "logs.datadoghq.com",
            "px.ads.linkedin.com", "snap.licdn.com"
        )
    }
}
