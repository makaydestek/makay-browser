package com.makay.browser.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ToolbarPosition { BOTTOM, TOP }

/** Samsung sekme ekranı görünümleri */
enum class TabLayout(val label: String) { GRID("Izgara"), STACK("Yığın"), LIST("Liste") }
enum class SearchEngine(val label: String, val queryUrl: String) {
    GOOGLE("Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q="),
    BING("Bing", "https://www.bing.com/search?q="),
    YANDEX("Yandex", "https://yandex.com/search/?text=")
}

/** Samsung Smart Anti-Tracking benzeri seviyeler */
enum class TrackingProtection(val label: String, val summary: String) {
    OFF("Kapalı", "İzleyici filtresi kapalı. Reklam engelleme ayrı ayarlanır."),
    BALANCED(
        "Dengeli",
        "Bilinen analiz ve izleyici istekleri engellenir. Tanınan takip parametreleri temizlenir. Üçüncü taraf çerezler açık."
    ),
    STRICT(
        "Sıkı",
        "Parmak izi ve oturum kaydı hizmetleri de engellenir. Üçüncü taraf çerezler ve HTTPS sayfalarındaki HTTP kaynakları kısıtlanır. Bazı girişler ve oynatıcılar etkilenebilir."
    )
}

class BrowserPreferences private constructor(context: Context) {

    private val appCtx = context.applicationContext
    private val prefs: SharedPreferences =
        appCtx.getSharedPreferences("browser_prefs", Context.MODE_PRIVATE)
    private val secretPinStore by lazy { SecretPinStore.get(appCtx) }

    private fun <T> flowOf(key: String, read: () -> T): MutableStateFlow<T> =
        MutableStateFlow(read()).also { /* seeded */ }

    private val _searchEngine = MutableStateFlow(readEngine())
    val searchEngine: StateFlow<SearchEngine> = _searchEngine.asStateFlow()

    /** Chrome tarzı: «Belirli bir sayfayı aç» — varsayılan Google */
    private val _homePage = MutableStateFlow(
        prefs.getString("home_page", DEFAULT_HOME)?.trim().orEmpty().ifBlank { DEFAULT_HOME }
    )
    val homePage: StateFlow<String> = _homePage.asStateFlow()

    private val _toolbarPosition = MutableStateFlow(
        runCatching { ToolbarPosition.valueOf(prefs.getString("toolbar", ToolbarPosition.BOTTOM.name)!!) }
            .getOrDefault(ToolbarPosition.BOTTOM)
    )
    val toolbarPosition: StateFlow<ToolbarPosition> = _toolbarPosition.asStateFlow()

    private val _adBlock = MutableStateFlow(prefs.getBoolean("ad_block", true))
    val adBlock: StateFlow<Boolean> = _adBlock.asStateFlow()

    /** User supplied text markers used by network and page-level ad filters. */
    private val _customAdFilters = MutableStateFlow(
        prefs.getStringSet("custom_ad_filters", emptySet()).orEmpty().toSet()
    )
    val customAdFilters: StateFlow<Set<String>> = _customAdFilters.asStateFlow()

    private val _trackingProtection = MutableStateFlow(readTracking())
    val trackingProtection: StateFlow<TrackingProtection> = _trackingProtection.asStateFlow()

    private val _textZoom = MutableStateFlow(prefs.getInt("text_zoom", 100).coerceIn(50, 200))
    val textZoom: StateFlow<Int> = _textZoom.asStateFlow()

    private val _forceDark = MutableStateFlow(prefs.getBoolean("force_dark", false))
    val forceDark: StateFlow<Boolean> = _forceDark.asStateFlow()

    private val _desktopMode = MutableStateFlow(prefs.getBoolean("desktop_mode", false))
    val desktopMode: StateFlow<Boolean> = _desktopMode.asStateFlow()

    private val _javascript = MutableStateFlow(prefs.getBoolean("javascript", true))
    val javascript: StateFlow<Boolean> = _javascript.asStateFlow()

    private val _blockPopups = MutableStateFlow(prefs.getBoolean("block_popups", true))
    val blockPopups: StateFlow<Boolean> = _blockPopups.asStateFlow()

    private val _videoAssistant = MutableStateFlow(prefs.getBoolean("video_assistant", true))
    val videoAssistant: StateFlow<Boolean> = _videoAssistant.asStateFlow()

    /** Son kullanılan video ses durumu — varsayılan açık; kullanıcı kapatırsa hatırlanır. */
    private val _videoSoundOn = MutableStateFlow(prefs.getBoolean("video_sound_on", true))
    val videoSoundOn: StateFlow<Boolean> = _videoSoundOn.asStateFlow()

    /**
     * Video otomatik oynatma gecikmesi (saniye).
     * 0 = kaydırırken oynatma (yalnızca dokununca), 1–5 = o kadar sn görünür kalınca oyna.
     */
    private val _videoAutoplayDelaySec = MutableStateFlow(
        prefs.getInt("video_autoplay_delay_sec", 2).coerceIn(0, 5)
    )
    val videoAutoplayDelaySec: StateFlow<Int> = _videoAutoplayDelaySec.asStateFlow()

    private val _safeBrowsing = MutableStateFlow(prefs.getBoolean("safe_browsing", true))
    val safeBrowsing: StateFlow<Boolean> = _safeBrowsing.asStateFlow()

    private val _secretStay = MutableStateFlow(prefs.getBoolean("secret_stay", false))
    val secretStay: StateFlow<Boolean> = _secretStay.asStateFlow()

    /** true = gizli modda ekran görüntüsüne izin ver (FLAG_SECURE kapalı). Varsayılan: engelle. */
    private val _secretScreenshots = MutableStateFlow(prefs.getBoolean("secret_shots", false))
    val secretScreenshots: StateFlow<Boolean> = _secretScreenshots.asStateFlow()

    /** Çocuk modu açıkken bahis / yetişkin içerik sunucuları her zaman engellenir. */
    private val _kidsMode = MutableStateFlow(prefs.getBoolean("kids_mode", false))
    val kidsMode: StateFlow<Boolean> = _kidsMode.asStateFlow()

    private val _savePasswords = MutableStateFlow(prefs.getBoolean("save_passwords", true))
    val savePasswords: StateFlow<Boolean> = _savePasswords.asStateFlow()

    private val _restoreSession = MutableStateFlow(prefs.getBoolean("restore_session", true))
    val restoreSession: StateFlow<Boolean> = _restoreSession.asStateFlow()

    private val _historyDays = MutableStateFlow(prefs.getInt("history_days", 90))
    val historyDays: StateFlow<Int> = _historyDays.asStateFlow()

    private val _menuOrder = MutableStateFlow(
        prefs.getString("menu_order", DEFAULT_MENU) ?: DEFAULT_MENU
    )
    val menuOrder: StateFlow<String> = _menuOrder.asStateFlow()

    private val _extensionsJson = MutableStateFlow(
        prefs.getString("extensions", DEFAULT_EXTENSIONS) ?: DEFAULT_EXTENSIONS
    )
    val extensionsJson: StateFlow<String> = _extensionsJson.asStateFlow()

    private val _vpnEnabled = MutableStateFlow(prefs.getBoolean("vpn_enabled", false))
    val vpnEnabled: StateFlow<Boolean> = _vpnEnabled.asStateFlow()

    private val _vpnEndpoint = MutableStateFlow(prefs.getString("vpn_endpoint", "") ?: "")
    val vpnEndpoint: StateFlow<String> = _vpnEndpoint.asStateFlow()

    private val _accountEmail = MutableStateFlow(prefs.getString("account_email", "") ?: "")
    val accountEmail: StateFlow<String> = _accountEmail.asStateFlow()

    private val _syncEnabled = MutableStateFlow(prefs.getBoolean("sync_enabled", false))
    val syncEnabled: StateFlow<Boolean> = _syncEnabled.asStateFlow()

    private val _dataSaver = MutableStateFlow(prefs.getBoolean("data_saver", false))
    val dataSaver: StateFlow<Boolean> = _dataSaver.asStateFlow()

    /** Açıkken ev düğmesi URL yerine boş hızlı erişim ızgarasını açar. */
    private val _quickAccessHome = MutableStateFlow(prefs.getBoolean("qa_home", false))
    val quickAccessHome: StateFlow<Boolean> = _quickAccessHome.asStateFlow()

    private val _bookmarkBar = MutableStateFlow(prefs.getBoolean("bookmark_bar", false))
    val bookmarkBar: StateFlow<Boolean> = _bookmarkBar.asStateFlow()

    /**
     * Web sayfalarında yukarı/aşağı kaydırma FAB’ları.
     * Varsayılan kapalı — kullanıcı Ayarlar’dan açabilir.
     */
    private val _scrollButtons = MutableStateFlow(prefs.getBoolean("scroll_buttons", false))
    val scrollButtons: StateFlow<Boolean> = _scrollButtons.asStateFlow()

    fun setSearchEngine(engine: SearchEngine) {
        prefs.edit().putString("search_engine", engine.name).apply()
        _searchEngine.value = engine
    }

    fun setHomePage(url: String) {
        val normalized = url.trim().ifBlank { DEFAULT_HOME }
        prefs.edit().putString("home_page", normalized).apply()
        _homePage.value = normalized
    }

    fun setToolbarPosition(pos: ToolbarPosition) {
        prefs.edit().putString("toolbar", pos.name).apply()
        _toolbarPosition.value = pos
    }

    private val _tabLayout = MutableStateFlow(
        runCatching { TabLayout.valueOf(prefs.getString("tab_layout", TabLayout.GRID.name)!!) }
            .getOrDefault(TabLayout.GRID)
    )
    val tabLayout: StateFlow<TabLayout> = _tabLayout.asStateFlow()

    fun setTabLayout(layout: TabLayout) {
        prefs.edit().putString("tab_layout", layout.name).apply()
        _tabLayout.value = layout
    }

    fun setAdBlock(v: Boolean) { prefs.edit().putBoolean("ad_block", v).apply(); _adBlock.value = v }
    fun setCustomAdFilters(filters: Collection<String>) {
        val cleaned = filters.asSequence()
            .map { it.trim().removeSurrounding("*").trim() }
            .filter { it.length in 1..100 }
            .distinctBy { it.lowercase() }
            .take(80)
            .toSet()
        prefs.edit().putStringSet("custom_ad_filters", cleaned).apply()
        _customAdFilters.value = cleaned
    }
    fun setTrackingProtection(level: TrackingProtection) {
        prefs.edit().putString("tracking_protection", level.name)
            .putBoolean("tracker_block", level != TrackingProtection.OFF).apply()
        _trackingProtection.value = level
    }

    fun setTextZoom(percent: Int) {
        val v = percent.coerceIn(50, 200)
        prefs.edit().putInt("text_zoom", v).apply()
        _textZoom.value = v
    }
    fun setForceDark(v: Boolean) { prefs.edit().putBoolean("force_dark", v).apply(); _forceDark.value = v }
    fun setDesktopMode(v: Boolean) { prefs.edit().putBoolean("desktop_mode", v).apply(); _desktopMode.value = v }
    fun setJavascript(v: Boolean) { prefs.edit().putBoolean("javascript", v).apply(); _javascript.value = v }
    fun setBlockPopups(v: Boolean) { prefs.edit().putBoolean("block_popups", v).apply(); _blockPopups.value = v }
    fun setVideoAssistant(v: Boolean) { prefs.edit().putBoolean("video_assistant", v).apply(); _videoAssistant.value = v }
    fun setVideoSoundOn(v: Boolean) { prefs.edit().putBoolean("video_sound_on", v).apply(); _videoSoundOn.value = v }

    fun setVideoAutoplayDelaySec(sec: Int) {
        val v = sec.coerceIn(0, 5)
        prefs.edit().putInt("video_autoplay_delay_sec", v).apply()
        _videoAutoplayDelaySec.value = v
    }
    fun setSafeBrowsing(v: Boolean) { prefs.edit().putBoolean("safe_browsing", v).apply(); _safeBrowsing.value = v }
    fun setSecretStay(v: Boolean) { prefs.edit().putBoolean("secret_stay", v).apply(); _secretStay.value = v }
    fun setSecretScreenshots(v: Boolean) { prefs.edit().putBoolean("secret_shots", v).apply(); _secretScreenshots.value = v }

    fun setKidsMode(v: Boolean) { prefs.edit().putBoolean("kids_mode", v).apply(); _kidsMode.value = v }
    fun setSavePasswords(v: Boolean) { prefs.edit().putBoolean("save_passwords", v).apply(); _savePasswords.value = v }
    fun setRestoreSession(v: Boolean) { prefs.edit().putBoolean("restore_session", v).apply(); _restoreSession.value = v }
    fun setHistoryDays(v: Int) { prefs.edit().putInt("history_days", v).apply(); _historyDays.value = v }
    fun setMenuOrder(v: String) { prefs.edit().putString("menu_order", v).apply(); _menuOrder.value = v }
    fun setExtensionsJson(v: String) { prefs.edit().putString("extensions", v).apply(); _extensionsJson.value = v }
    fun setVpnEnabled(v: Boolean) { prefs.edit().putBoolean("vpn_enabled", v).apply(); _vpnEnabled.value = v }
    fun setVpnEndpoint(v: String) { prefs.edit().putString("vpn_endpoint", v).apply(); _vpnEndpoint.value = v }
    fun setAccountEmail(v: String) { prefs.edit().putString("account_email", v).apply(); _accountEmail.value = v }
    fun setSyncEnabled(v: Boolean) { prefs.edit().putBoolean("sync_enabled", v).apply(); _syncEnabled.value = v }
    fun setDataSaver(v: Boolean) { prefs.edit().putBoolean("data_saver", v).apply(); _dataSaver.value = v }
    fun setQuickAccessHome(v: Boolean) { prefs.edit().putBoolean("qa_home", v).apply(); _quickAccessHome.value = v }
    fun setBookmarkBar(v: Boolean) { prefs.edit().putBoolean("bookmark_bar", v).apply(); _bookmarkBar.value = v }
    fun setScrollButtons(v: Boolean) { prefs.edit().putBoolean("scroll_buttons", v).apply(); _scrollButtons.value = v }

    fun hasSecretPassword(): Boolean = secretPinStore.hasPassword()
    fun setSecretPassword(pin: String) = secretPinStore.setPassword(pin)
    fun checkSecretPassword(pin: String): Boolean = secretPinStore.checkPassword(pin)
    fun clearSecretPassword() = secretPinStore.clearPassword()

    /** D19: PIN brute-force kilidi — kalan süre (ms), 0 = açık. */
    fun secretPinLockRemainingMs(): Long = secretPinStore.lockRemainingMs()

    /** D19: Kilit mesajı — "X sn sonra tekrar deneyin" (kilit yoksa null). */
    fun secretPinLockMessage(): String? {
        val ms = secretPinStore.lockRemainingMs()
        if (ms <= 0) return null
        val sec = (ms + 999) / 1000
        return when {
            sec >= 60 -> "Çok fazla hatalı deneme — ${sec / 60} dk ${sec % 60} sn sonra tekrar deneyin"
            else -> "Çok fazla hatalı deneme — $sec sn sonra tekrar deneyin"
        }
    }

    private fun readEngine(): SearchEngine {
        val name = prefs.getString("search_engine", SearchEngine.GOOGLE.name)
        return runCatching { SearchEngine.valueOf(name!!) }.getOrDefault(SearchEngine.GOOGLE)
    }

    private fun readTracking(): TrackingProtection {
        val raw = prefs.getString("tracking_protection", null)
        if (raw == "BASIC") return TrackingProtection.OFF
        if (raw != null) {
            return runCatching { TrackingProtection.valueOf(raw) }.getOrDefault(TrackingProtection.BALANCED)
        }
        // Eski boolean’lardan türet
        return if (prefs.getBoolean("tracker_block", true)) TrackingProtection.BALANCED
        else TrackingProtection.OFF
    }

    companion object {
        const val DEFAULT_HOME = "https://www.google.com/"
        const val DEFAULT_MENU =
            "bookmarks,history,downloads,secret,bookmark,share,copy,quick,desktop,reader,find,translate,video,qr,passwords,extensions,settings"
        const val DEFAULT_EXTENSIONS =
            """[{"id":"adblock","name":"Reklam Engelleyici","enabled":true,"type":"content_blocker"},{"id":"translate","name":"Çevirmen","enabled":true,"type":"translate"},{"id":"dark","name":"Koyu Tema Zorla","enabled":false,"type":"dark"},{"id":"shopping","name":"Akıllı Alışveriş","enabled":false,"type":"shopping"}]"""

        @Volatile private var instance: BrowserPreferences? = null
        fun get(context: Context): BrowserPreferences =
            instance ?: synchronized(this) {
                instance ?: BrowserPreferences(context.applicationContext).also { instance = it }
            }
    }
}
