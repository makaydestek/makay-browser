package com.makay.browser.browser

import android.content.Context
import android.net.Uri
import com.makay.browser.data.TrackingProtection
import java.util.concurrent.ConcurrentHashMap

/** Yerleşik host tabanlı reklam / izleyici engelleme */
class AdBlockEngine(context: Context) {

    private val blockedHosts = ConcurrentHashMap.newKeySet<String>()
    private val gamblingHosts = ConcurrentHashMap.newKeySet<String>()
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
        runCatching {
            context.assets.open("gambling_ad_hosts.txt").bufferedReader().useLines { lines ->
                lines.forEach { raw ->
                    val line = raw.trim()
                    if (line.isEmpty() || line.startsWith("#")) return@forEach
                    gamblingHosts.add(line.lowercase())
                }
            }
        }
        ANALYTICS.forEach { blockedHosts.add(it) }
        GAMBLING_AFFILIATE_CORE.forEach { gamblingHosts.add(it) }
    }

    /**
     * Temel: yalnız çekirdek reklam ağları + bahis reklamları.
     * Dengeli: yerleşik listenin tamamı.
     * Sıkı: dengeli liste + oturum kaydı / parmak izi alan adları.
     *
     * @param isMainFrame true ise kullanıcı navigasyonu; bahis keyword/host engeli
     *        yalnızca alt kaynaklarda uygulanır (bilerek siteye girişi bozmaz).
     */
    fun shouldBlock(
        url: String,
        level: TrackingProtection,
        isMainFrame: Boolean = false
    ): Boolean {
        if (level == TrackingProtection.OFF) return false
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return false
        // Google / Apple oturum açma uçları asla engellenmez
        if (isAuthHost(host)) return false
        // Sponsor / VAST / IMA video reklam yolları (tüm seviyelerde Temel+)
        if (isVideoAdRequest(url, host)) {
            adsBlocked++
            return true
        }
        // Bahis / iddaa / casino reklamları — Temel+ her seviyede öncelikli
        if (isGamblingAdRequest(url, host, isMainFrame)) {
            adsBlocked++
            return true
        }
        val hit = when (level) {
            TrackingProtection.OFF -> false
            TrackingProtection.BASIC -> matches(host, AD_CORE) || matches(host, VIDEO_AD_HOSTS)
            TrackingProtection.BALANCED -> matches(host, blockedHosts) || matches(host, VIDEO_AD_HOSTS)
            TrackingProtection.STRICT ->
                matches(host, blockedHosts) || matches(host, VIDEO_AD_HOSTS) || matches(host, STRICT_EXTRA)
        }
        if (!hit) return false
        if (matches(host, ANALYTICS) || matches(host, STRICT_EXTRA)) trackersBlocked++ else adsBlocked++
        return true
    }

    private fun isVideoAdRequest(url: String, host: String): Boolean {
        if (matches(host, VIDEO_AD_HOSTS)) return true
        val u = url.lowercase()
        return VIDEO_AD_PATH_MARKERS.any { it in u }
    }

    /**
     * İddaa / bahis / casino reklam istekleri.
     * Affiliate hostlar her zaman; marka/keyword eşleşmeleri yalnızca iframe/script vb. alt kaynaklarda
     * (kullanıcının adres çubuğundan siteye girmesini bozmaz).
     */
    private fun isGamblingAdRequest(url: String, host: String, isMainFrame: Boolean): Boolean {
        if (matches(host, GAMBLING_AFFILIATE_CORE)) return true
        if (isMainFrame) return false
        if (matches(host, gamblingHosts)) return true
        if (hostLooksLikeGambling(host)) return true
        val u = url.lowercase()
        return GAMBLING_URL_MARKERS.any { it in u }
    }

    private fun hostLooksLikeGambling(host: String): Boolean {
        // Label bazlı: "better.com" gibi yanlış pozitifleri azaltmak için
        // yalnızca bahis markası / TR kumar kalıpları.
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

        /** Sponsor / pre-roll / VAST video reklam sunucuları */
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
            "fwmrm.net", "v.fwmrm.net", "ad.foxitsoftware.com",
            "adservice.google.com", "pagead.l.doubleclick.net",
            "ads.mopub.com", "ads.yahoo.com", "ads.twitter.com",
            "an.facebook.com", "advertising.amazon.com",
            "secure-assets.rubiconproject.com", "eus.rubiconproject.com",
            "acdn.adnxs.com", "ib.adnxs.com", "secure.cdn.fastclick.net",
            "ads.exoclick.com", "syndication.exoclick.com",
            "cdn.adledge.com", "engine.adzerk.net",
            "servedby.flashtalking.com", "cdn.flashtalking.com",
            "adserver.ctasnet.com", "ads.stickyadstv.com",
            "wrappers.moatads.com", "js.moatads.com",
            "btloader.com", "api.btloader.com"
        )

        private val VIDEO_AD_PATH_MARKERS = listOf(
            "/pagead/", "/pagead2/", "/pcs/view", "/pcs/click",
            "/vast/", "/vmap/", "vast.xml", "vmap.xml",
            "/ima3.js", "/ima3_debug.js", "/imasdk/",
            "/ad_status.js", "/activeview", "/sponsorship/",
            "/sponsor/", "ad_type=video", "output=xml_vast",
            "/video_ads_", "/get_video_info?adformat", "adformat=",
            "iu_parts=", "/gampad/", "/adunit/",
            "doubleclick.net/gampad", "/ads?ad_type",
            "/api/stats/ads", "/ptracking", "/pagead/adview",
            "/pagead/conversion", "/pagead/gen_204",
            "get_midroll_", "/ad_break", "/adbreak/",
            "yt_ad", "ad_unit", "/videoplayback/ad",
            "innovid.com", "spotxchange.com", "teads.tv",
            "/adsystem/", "amazon-adsystem",
            "googlesyndication.com/pagead",
            "doubleclick.net/pagead"
        )

        /**
         * Bahis affiliate / reklam ağları — ana çerçevede de engellenir
         * (kullanıcı hedefi değil, reklam yönlendirme katmanı).
         */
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

        /** Host label tam eşleşme (tek etiket) — çıplak "bahis"/"casino" yok (haber siteleri) */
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

        /** Label içinde marka / TR kumar kalıpları (genel "casino" haber domainlerini vurmaz) */
        private val GAMBLING_HOST_CONTAINS = listOf(
            "bahis", "iddaa", "casibom", "casinomaxi",
            "mobilbahis", "meritking", "jojobet", "betboo", "superbahis",
            "holiganbet", "marsbahis", "matadorbet", "kralbet", "sekabet",
            "betpas", "rombahis", "imajbet", "betnano", "betebet",
            "betasus", "betcup", "casinoroyal", "casino-royal",
            "canlibahis", "canli-bahis", "slotcasino", "livecasino",
            "casinosite", "betting-ad", "gambling-ad"
        )

        /**
         * Dönen ayna domainleri: 9940casibom, 10001bets10, 1510bet10, m-sekabet1340
         * Çıplak "bet" kullanılmaz (better/beta yanlış pozitifi).
         */
        private val GAMBLING_NUMBERED_BRAND = Regex(
            """(?i)(?:\d+)?(?:casibom|casinomaxi|mobilbahis|meritking|jojobet|betboo|superbahis|holiganbet|marsbahis|matadorbet|kralbet|sekabet|betpas|rombahis|imajbet|betnano|betebet|betasus|betcup|bets?10|axbet|casinoroyal|bahis|casino)(?:\d+[a-z]*)?"""
        )

        /** Alt kaynak URL — yalnızca net bahis reklam / affiliate işaretleri */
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
        ) + VIDEO_AD_HOSTS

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
