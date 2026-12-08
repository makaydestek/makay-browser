package com.makay.browser.browser

import android.content.Context
import android.net.Uri
import com.makay.browser.data.TrackingProtection
import java.util.concurrent.ConcurrentHashMap

internal object UserAdFilterMatcher {
    fun matches(value: String, filters: Collection<String>): Boolean = filters.any { raw ->
        val filter = raw.trim()
        if (filter.isBlank()) return@any false
        if ('*' !in filter) return@any value.contains(filter, ignoreCase = true)
        runCatching {
            val pattern = filter.split('*').joinToString(".*") { Regex.escape(it) }
            Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(value)
        }.getOrDefault(false)
    }
}

/**
 * Yerleşik reklam / izleyici engelleme.
 *
 * Yerleşik kurallar ve güncellenebilir filtre abonelikleri:
 * 1) Ağ engeli — istek tarayıcıdan çıkmadan kesilir
 * 2) Yol / desen engeli — EasyList tarzı alt kaynak kalıpları
 * 3) Kozmetik gizleme — [AdHideScript] (ayrı)
 * 4) Allowlist — içerik CDN / oturum yanlış pozitiflerini korur
 *
 * İlham: uBO varsayılan listeleri (EasyList, EasyPrivacy, Peter Lowe) + TR reklam sunucuları.
 */
class AdBlockEngine(context: Context) {
    private val subscriptions = FilterSubscriptions(context)

    fun refreshSubscriptions() = subscriptions.refresh()

    fun subscriptionCosmeticScript(url: String): String? {
        val uri = Uri.parse(url)
        if (uri.scheme !in setOf("http", "https")) return null
        val host = uri.host?.lowercase() ?: return null
        if (isSiteAllowed(host) || isAllowlisted(host)) return null
        return subscriptions.cosmeticScript(host)
    }

    private val siteAllowlistPrefs = context.applicationContext
        .getSharedPreferences("adblock_site_allowlist", Context.MODE_PRIVATE)

    private val blockedHosts = ConcurrentHashMap.newKeySet<String>()
    private val gamblingHosts = ConcurrentHashMap.newKeySet<String>()
    private val recentBlockedHosts = java.util.concurrent.ConcurrentLinkedDeque<String>()
    // D5: shouldBlock farklı thread'lerden çağrılır — atomik sayaç (kayıpsız sayım)
    private val _adsBlocked = java.util.concurrent.atomic.AtomicLong(0)
    private val _trackersBlocked = java.util.concurrent.atomic.AtomicLong(0)
    val adsBlocked: Long get() = _adsBlocked.get()
    val trackersBlocked: Long get() = _trackersBlocked.get()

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

    fun shouldBlock(
        url: String,
        adsEnabled: Boolean,
        level: TrackingProtection,
        isMainFrame: Boolean = false,
        pageUrl: String? = null,
        customFilters: Set<String> = emptySet()
    ): Boolean {
        if (!adsEnabled && level == TrackingProtection.OFF) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        val pageHost = if (isMainFrame) host else runCatching {
            pageUrl?.let { Uri.parse(it).host?.lowercase() }
        }.getOrNull()
        val pageAllowsAds = !pageHost.isNullOrBlank() && isSiteAllowed(pageHost)
        // A user-authored match is intentional and may target an allowlisted
        // media CDN; a site-level exemption still takes precedence.
        if (adsEnabled && !pageAllowsAds && UserAdFilterMatcher.matches(url, customFilters)) {
            _adsBlocked.incrementAndGet()
            rememberBlocked(host)
            return true
        }
        if (isAllowlisted(host)) return false
        val analytics = matches(host, ANALYTICS)
        val strictTracker = matches(host, STRICT_EXTRA)
        if ((analytics && level != TrackingProtection.OFF) ||
            (strictTracker && level == TrackingProtection.STRICT)
        ) {
            _trackersBlocked.incrementAndGet()
            rememberBlocked(host)
            return true
        }
        if (!adsEnabled || analytics || strictTracker) return false
        if (pageAllowsAds) return false

        // Video VAST/IMA — Temel+ (yalnız alt kaynakta yol kalıpları).
        // Ana çerçevede yol kalıpları ("adformat=", "/pagead/" vb.) meşru bir
        // sayfayı yanlışlıkla kesebiliyordu → boş 200 gövde = beyaz sayfa.
        // Ana çerçevede yalnızca saf reklam kökü kesilir; o da tarayıcı
        // tarafında engelleme sayfasıyla karşılanır (boş gövde değil).
        if (isVideoAdRequest(url, host) &&
            (!isMainFrame || matches(host, VIDEO_AD_HOSTS) || matches(host, AD_CORE))
        ) {
            _adsBlocked.incrementAndGet()
            rememberBlocked(host)
            return true
        }
        // Bahis / iddaa / casino — Temel+
        if (isGamblingAdRequest(url, host, isMainFrame)) {
            _adsBlocked.incrementAndGet()
            rememberBlocked(host)
            return true
        }
        // EasyList tarzı yol kalıpları — yalnızca alt kaynak (ana belgeyi bozma)
        if (!isMainFrame && isPathAdRequest(url)) {
            _adsBlocked.incrementAndGet()
            rememberBlocked(host)
            return true
        }
        if (!isMainFrame && subscriptions.blocks(host)) {
            _adsBlocked.incrementAndGet()
            rememberBlocked(host)
            return true
        }

        if (!matches(host, AD_CORE) && (isMainFrame || !matches(host, blockedHosts))) return false
        _adsBlocked.incrementAndGet()
        rememberBlocked(host)
        return true
    }

    fun recentBlockedHosts(): List<String> = recentBlockedHosts.toList()

    private fun rememberBlocked(host: String) {
        recentBlockedHosts.remove(host)
        recentBlockedHosts.addFirst(host)
        while (recentBlockedHosts.size > 20) recentBlockedHosts.pollLast()
    }

    fun isSiteAllowed(host: String): Boolean {
        val normalized = normalizeHost(host)
        if (normalized.isBlank()) return false
        return siteAllowlistPrefs.getStringSet(SITE_ALLOWLIST_KEY, emptySet()).orEmpty().any {
            normalized == it || normalized.endsWith(".$it")
        }
    }

    fun setSiteAllowed(host: String, allowed: Boolean) {
        val normalized = normalizeHost(host)
        if (normalized.isBlank()) return
        synchronized(siteAllowlistPrefs) {
            val updated = siteAllowlistPrefs.getStringSet(SITE_ALLOWLIST_KEY, emptySet())
                .orEmpty().toMutableSet()
            if (allowed) updated.add(normalized) else updated.remove(normalized)
            siteAllowlistPrefs.edit().putStringSet(SITE_ALLOWLIST_KEY, updated).apply()
        }
    }

    fun siteAllowlist(): Set<String> = siteAllowlistPrefs
        .getStringSet(SITE_ALLOWLIST_KEY, emptySet()).orEmpty().toSet()

    private fun normalizeHost(host: String): String = host.trim().lowercase()
        .removePrefix("https://").removePrefix("http://").substringBefore('/')
        .removePrefix("www.").trimEnd('.')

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

    /**
     * Bahis / iddaa / casino reklam açılış adresi mi?
     * Popup (window.open) ve çerçeve yönlendirmelerini kesmek için kullanılır;
     * adres çubuğundan yapılan bilinçli ziyaretler etkilenmez.
     */
    fun isGamblingAdUrl(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (isAllowlisted(host)) return false
        if (matches(host, GAMBLING_AFFILIATE_CORE)) return true
        if (matches(host, gamblingHosts)) return true
        if (hostLooksLikeGambling(host)) return true
        val u = url.lowercase()
        return GAMBLING_URL_MARKERS.any { it in u }
    }

    private fun hostLooksLikeGambling(host: String): Boolean {
        val labels = host.split('.')
        for (label in labels) {
            if (label in GAMBLING_HOST_LABELS) return true
            // Marka adları değişse de kategori belirten reklam alanlarını yakala.
            if (label.contains("casino") || label.contains("bahis") || label.contains("iddaa") ||
                label.contains("sportsbook") || label.contains("sports-bet")) return true
            if (GAMBLING_HOST_CONTAINS.any { it in label }) return true
            if (GAMBLING_NUMBERED_BRAND.matches(label)) return true
        }
        return false
    }

    fun privacyReport(): Pair<Long, Long> = adsBlocked to trackersBlocked

    fun resetCounters() {
        _adsBlocked.set(0)
        _trackersBlocked.set(0)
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
        private const val SITE_ALLOWLIST_KEY = "allowed_hosts"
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
            "aniview.com", "playwire.com", "primis.tech",
            // 2026-11: video reklam sunucuları / SSP / ad pod
            "springserve.com", "vid.springserve.com", "cdn.springserve.com",
            "tremorhub.com", "tremorvideo.com", "cdn.tremorhub.com",
            "telaria.com", "ads.telaria.com",
            "triplelift.com", "tlx.3lift.com", "3lift.com",
            "loopme.me", "smaato.net", "sascdn.com", "sekindo.com",
            "adtelligent.com", "rtbhouse.com", "flix360.com",
            "optidigital.com", "adnami.io", "vidora.com",
            "sharethrough.com", "unruly.io", "yieldmo.com",
            "districtm.io", "beachfront.com", "fyber.com",
            "spotx.tv", "innovid.com", "adsrvr.org", "criteo.com",
            "criteo.net", "smartadserver.com", "teads.tv",
            "pubmatic.com", "rubiconproject.com", "openx.net",
            "advertising.com", "adform.net", "casalemedia.com",
            "bidswitch.net",
            "video-ad-stats.googlesyndication.com",
            "static.criteo.net", "gum.criteo.com", "sslwidget.criteo.com",
            "hb.adscale.de", "ads.adscale.de", "adscale.de",
            "1rx.io", "rmxd.io", "nrich.ai", "adlooxtracking.com"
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
            "doubleclick.net/pagead",
            "output=vast", "output=vmap",
            "ima_sdk", "google_ima", "ad_rule=", "adschedule",
            "videoplayback?ad", "&adformat=", "ad_type=preroll",
            "ad_type=midroll", "ad_type=overlay"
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
            "clickmerkez.com", "bwcdn.xyz", "bwtsrv.com",
            // 2026-11: TR bahis affiliate / izleme ağları
            "hugobetaffiliates.com", "hugobet-affiliate.com",
            "hugobetaffiliate.com", "hugobetpartners.com",
            "betssongroupaffiliates.com", "betssonaffiliates.com",
            "bet365affiliates.com", "betwaypartners.com",
            "unibetaffiliates.com", "pokerstarspartners.com",
            "leovegas-partners.com", "williamhillaffiliates.com",
            "1xbetpartners.com", "melbetpartners.com", "mostbetpartners.com",
            "22betpartners.com", "pin-up-partners.com", "vavadapartners.com",
            "joycasino-partners.com", "kindredaffiliates.com",
            "affiliates.nesine.com", "affiliates.bilyoner.com",
            "scorbet12.com"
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
            "casinoroyaltr", "iddaabets", "iddaabet", "canlibahis",
            // 2026-11: video sponsor reklamlarında sık görülen markalar
            "hugobet", "betkom", "betist", "betcio", "betonbet", "betpuan",
            "betticket", "betkolik", "betorder", "betzula", "betibom",
            "betkanyon", "betsaddy", "betmarino", "betrikobet", "betsul",
            "betvakti", "betzmark", "birebin", "colbet", "dinamobet",
            "dumanbet", "efesbet", "forzabet", "galabet", "gbett",
            "gocasino", "gorilbet", "hiltonbet", "imperyalbet", "jetbahis",
            "jupiterbet", "kalebet", "kelbet", "kulisbet", "ladesbet",
            "limanbet", "lordcasino", "lunabet", "mariobet", "matbet",
            "mavibet", "mekabet", "melbet", "milbet", "mislibet", "mrking",
            "mrortiz", "nakitbahis", "onwin", "oslobet", "otobet",
            "paribahis", "parisbahis", "perabet", "piabet", "pinbahis",
            "piramitbet", "portbet", "privebet", "probahis", "pumabet",
            "raksbet", "rexbet", "rivalobet", "romabet", "roxbet",
            "royalbet", "safirbet", "sahabet", "setrabet", "showbet",
            "slotbar", "sportbet", "sportotobet", "superbetin",
            "tarafbet", "tempobet", "timebet", "tipobet", "torabet",
            "totobet", "trbet", "trendbet", "tulipbet", "ultrabet",
            "vdcasino", "venusbet", "verabet", "vertabet", "victorbet",
            "vizebet", "vodobet", "yakabet", "yildizbet", "yobet",
            "yuubet", "zaferbet", "zeybett", "betsson", "vavada",
            "joycasino", "1xbet", "mostbet", "nesine", "bilyoner",
            "misli", "tuttur"
        )

        private val GAMBLING_HOST_CONTAINS = listOf(
            "bahis", "iddaa", "casibom", "casinomaxi",
            "mobilbahis", "meritking", "jojobet", "betboo", "superbahis",
            "holiganbet", "marsbahis", "matadorbet", "kralbet", "sekabet",
            "betpas", "rombahis", "imajbet", "betnano", "betebet",
            "betasus", "betcup", "casinoroyal", "casino-royal",
            "canlibahis", "canli-bahis", "slotcasino", "livecasino",
            "casinosite", "betting-ad", "gambling-ad",
            // 2026-11
            "hugobet", "pusulabet", "grandpashabet", "goldenbahis",
            "restbet", "baywin", "betpark", "betlike", "betwoon",
            "betturkey", "betkanyon", "betsaddy", "betticket", "betkolik",
            "betorder", "betzula", "betibom", "betkom", "betist", "betcio",
            "betmarino", "betonbet", "betpuan", "betrikobet", "betsul",
            "betvakti", "betzmark", "birebin", "dinamobet", "nakitbahis",
            "perabet", "tipobet", "mariobet", "matbet", "tempobet",
            "timebet", "superbetin", "supertotobet", "sportotobet",
            "totobet", "vdcasino", "venusbet", "onwin", "piabet",
            "pinbahis", "sahabet", "safirbet", "setrabet", "showbet",
            "lunabet", "limanbet", "kalebet", "kulisbet", "lordcasino",
            "mrking", "paribahis", "piramitbet", "privebet", "probahis",
            "pumabet", "raksbet", "rexbet", "romabet", "roxbet",
            "royalbet", "slotbar", "tarafbet", "tulipbet", "ultrabet",
            "verabet", "vertabet", "victorbet", "vizebet", "vodobet",
            "yakabet", "yildizbet", "yuubet", "zaferbet", "zeybett",
            "melbet", "1xbet", "mostbet", "betsson", "vavada",
            "joycasino", "nesine", "bilyoner", "mislibet", "tuttur"
        )

        private val GAMBLING_NUMBERED_BRAND = Regex(
            """(?i)(?:\d+)?(?:casibom|casinomaxi|mobilbahis|meritking|jojobet|betboo|superbahis|holiganbet|marsbahis|matadorbet|kralbet|sekabet|betpas|rombahis|imajbet|betnano|betebet|betasus|betcup|bets?10|axbet|casinoroyal|bahis|casino|hugobet|pusulabet|grandpashabet|goldenbahis|restbet|baywin|betpark|betlike|betwoon|betturkey|betkanyon|betsaddy|betticket|betkolik|betorder|betzula|betibom|betkom|betist|betcio|betonbet|betpuan|betrikobet|betsul|betvakti|birebin|dinamobet|nakitbahis|perabet|tipobet|mariobet|matbet|tempobet|timebet|superbetin|supertotobet|sportotobet|totobet|trbet|vdcasino|venusbet|onwin|piabet|pinbahis|sahabet|safirbet|setrabet|showbet|lunabet|limanbet|kalebet|kulisbet|lordcasino|mrking|paribahis|piramitbet|privebet|probahis|pumabet|raksbet|rexbet|romabet|roxbet|royalbet|slotbar|tarafbet|torabet|trendbet|tulipbet|ultrabet|verabet|vertabet|victorbet|vizebet|vodobet|yakabet|yildizbet|yobet|yuubet|zaferbet|zeybett|melbet|1xbet|mostbet|betsson|vavada|joycasino|nesine|bilyoner|misli|tuttur|oley)(?:\d+[a-z]*)?"""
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
            "reklamstore", "adbetnetwork", "winaffiliates",
            // 2026-11: sponsor video / banner hedef adresleri
            "hugobet", "pusulabet", "grandpashabet", "goldenbahis",
            "restbet", "baywin", "betpark", "betlike", "betwoon",
            "betturkey", "betkanyon", "betticket", "betkolik", "betorder",
            "betzula", "betibom", "betkom", "betist", "betcio",
            "betonbet", "betpuan", "betrikobet", "betsul", "betvakti",
            "birebin", "dinamobet", "nakitbahis", "perabet", "tipobet",
            "mariobet", "matbet", "tempobet", "timebet", "superbetin",
            "supertotobet", "sportotobet", "totobet", "vdcasino",
            "venusbet", "onwin", "piabet", "pinbahis", "sahabet",
            "safirbet", "setrabet", "showbet", "lunabet", "limanbet",
            "kalebet", "kulisbet", "lordcasino", "mrking", "paribahis",
            "piramitbet", "privebet", "probahis", "pumabet", "raksbet",
            "rexbet", "romabet", "roxbet", "royalbet", "slotbar",
            "tarafbet", "tulipbet", "ultrabet", "verabet", "vertabet",
            "victorbet", "vizebet", "vodobet", "yakabet", "yildizbet",
            "yuubet", "zaferbet", "zeybett", "melbet", "1xbet",
            "mostbet", "betsson", "vavada", "joycasino", "nesine",
            "bilyoner", "misli.com", "tuttur", "oley.com",
            // Kampanya / bonus kalıpları (reklam yaratıcıları)
            "hosgeldin", "hos-geldin", "hoşgeldin", "welcomebonus",
            "welcome_bonus", "sporbonus", "spor-bonus", "sportbonus",
            "freebet", "free-bet", "denemebonusu", "deneme-bonusu",
            "cevrimsiz", "çevrimsiz", "casinobonusu", "casino-bonus",
            "bonus450", "450bonus", "bonus_450"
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
