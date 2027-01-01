package com.makay.browser.browser

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.makay.browser.account.MakayAccountRepository
import com.makay.browser.assist.BrowsingAssist
import com.makay.browser.data.BrowserPreferences
import com.makay.browser.data.SearchEngine
import com.makay.browser.data.ThemeRepository
import com.makay.browser.data.ToolbarPosition
import com.makay.browser.data.TrackingProtection
import com.makay.browser.data.db.BookmarkEntity
import com.makay.browser.data.db.BrowserDatabase
import com.makay.browser.data.db.HistoryEntity
import com.makay.browser.data.db.LikeEscape
import com.makay.browser.data.db.QuickAccessEntity
import com.makay.browser.data.db.SavedPageEntity
import com.makay.browser.data.db.TabGroupEntity
import com.makay.browser.password.PasswordVault
import com.makay.browser.password.SavedCredential
import com.makay.browser.password.passwordOrigin
import com.makay.browser.ui.PdfViewerActivity
import com.makay.browser.ui.theme.ThemeMode
import com.makay.browser.ui.VideoPlayerActivity
import com.makay.browser.vpn.WireGuardManager
import com.makay.browser.data.db.DownloadEntity
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class ExtensionItem(
    val id: String,
    val name: String,
    val enabled: Boolean,
    val type: String
)

enum class BrowserSheet {
    None, Tabs, Menu, Bookmarks, History, Downloads, Settings,
    Extensions, Assist, Find, QrInfo, SavedPages, TabGroups, Account, Privacy,
    Passwords, Vpn, PrivacyPolicy, SiteInfo, MenuCustomize, BookmarkTransfer
}

data class PasswordOffer(
    val credentials: List<SavedCredential>
)

data class PasswordSaveOffer(
    val host: String,
    val username: String,
    val password: String,
    val origin: String
)

data class LinkContext(
    val url: String,
    val isImage: Boolean = false
)

data class BrowserUiState(
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabId: String = "",
    val secretMode: Boolean = false,
    val addressText: String = "",
    val sheet: BrowserSheet = BrowserSheet.None,
    val sheetStack: List<BrowserSheet> = emptyList(),
    val findQuery: String = "",
    val findBarVisible: Boolean = false,
    val pageTextCache: String = "",
    val recentlyClosedTab: BrowserTab? = null,
    val pageLoadError: String? = null,
    val assistAnswer: String = "",
    val adsBlocked: Long = 0,
    val trackersBlocked: Long = 0,
    val snackbar: String? = null,
    val pendingLoadUrl: String? = null,
    val pendingJs: String? = null,
    /** Sayfa bitişinde enjekte edilen yardımcı script'ler — kullanıcı isteklerini EZEZ (O2). */
    val pendingHelperJs: String? = null,
    val pendingFind: String? = null,
    val pendingFindNav: String? = null,
    /**
     * D3: Aynı değerli komut StateFlow tarafından yutuluyordu (hızlı çift
     * dokunuşta tek adım) — jeton her komutta değişir, efekt yeniden çalışır.
     */
    val pendingFindNavToken: Long = 0,
    val pendingNav: String? = null,
    val pendingNavToken: Long = 0,
    val webReloadToken: Long = 0,
    val linkContext: LinkContext? = null,
    val focusOmniboxToken: Long = 0,
    val passwordOffer: PasswordOffer? = null,
    val passwordSave: PasswordSaveOffer? = null,
    val siteCertificate: SiteCertificateInfo? = null,
    val pendingScroll: String? = null,
    /** Google SSO üst penceresi açık — kaydırma/gesture çakışmasını önlemek için */
    val oauthOverlayVisible: Boolean = false
)

class BrowserViewModel(app: Application) : AndroidViewModel(app) {

    val prefs = BrowserPreferences.get(app)
    val themeRepo = ThemeRepository.getInstance(app)
    private val db = BrowserDatabase.get(app)
    val adBlock = AdBlockEngine(app)
    private val accountRepo = MakayAccountRepository(app)
    private val sessionStore = SessionStore(app)
    private val downloadHelper = DownloadHelper(app)
    private val activeStates = setOf("queued", "pending", "running", "paused")
    private val passwordVault by lazy { PasswordVault.get(app) }
    val wireGuard = WireGuardManager.get(app)
    private val gson = Gson()

    private val _passwords = MutableStateFlow<List<SavedCredential>>(emptyList())
    val passwords: StateFlow<List<SavedCredential>> = _passwords.asStateFlow()

    private val _pendingVideo = MutableStateFlow<Pair<String, String>?>(null)
    val pendingVideo: StateFlow<Pair<String, String>?> = _pendingVideo

    private var tts: TextToSpeech? = null

    private val _ui = MutableStateFlow(freshHomeSession())
    val ui: StateFlow<BrowserUiState> = _ui.asStateFlow()

    private val _unsafePrompt = MutableStateFlow<String?>(null)
    val unsafePrompt: StateFlow<String?> = _unsafePrompt

    private val _sslPrompt = MutableStateFlow<String?>(null)
    val sslPrompt: StateFlow<String?> = _sslPrompt

    private val _isDefaultBrowser = MutableStateFlow(false)
    val isDefaultBrowser: StateFlow<Boolean> = _isDefaultBrowser

    /** Kullanıcının «Yine de aç» ile onayladığı host'lar (oturum boyu). */
    private val unsafeAllowHosts = ConcurrentHashMap.newKeySet<String>()

    /** Sekme başına WebView geri/ileri geçmişi (LRU evict / restore). */
    private val webViewStates = ConcurrentHashMap<String, Bundle>()

    /** Havuzda canlı tutulan sekme id'leri. */
    private val liveWebViews = ConcurrentHashMap.newKeySet<String>()

    val bookmarks = db.bookmarks().observe(false)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val secretBookmarks = db.bookmarks().observe(true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val historyQuery = MutableStateFlow("")
    @OptIn(ExperimentalCoroutinesApi::class)
    val history = combine(historyQuery, prefs.historyDays) { q, days -> q.trim() to days }
        .flatMapLatest { (q, days) ->
            // D2: "Geçmişi tut" süresi değişince liste yeni kesim tarihine göre tazelenir
            val since = System.currentTimeMillis() - days * 86_400_000L
            if (q.isEmpty()) db.history().observeRecent(since)
            // D27: %/_ joker kaçışı — "%%" araması artık tüm kayıtları çekmiyor
            else db.history().search(LikeEscape.escape(q))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * O22: Adres çubuğu önerileri geçmiş sayfasının arama sorgusundan BAĞIMSIZ —
     * "xyz" aratıp kapatınca öneriler filtreli kalmıyordu.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val omniboxHistory = prefs.historyDays.flatMapLatest { days ->
        val since = System.currentTimeMillis() - days * 86_400_000L
        db.history().observeRecent(since)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val quickAccess = db.quickAccess().observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val downloads = db.downloads().observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val savedPages = db.savedPages().observe(false)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val tabGroups = db.tabGroups().observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                val rows = downloads.first { list -> list.any { it.status.substringBefore(':') in activeStates } }
                rows.filter { it.status.substringBefore(':') in activeStates }.forEach { refreshDownload(it) }
                kotlinx.coroutines.delay(2000)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            prefs.adBlock.collectLatest { enabled ->
                if (enabled) {
                    while (true) {
                        adBlock.refreshSubscriptions()
                        kotlinx.coroutines.delay(24L * 60 * 60 * 1000)
                    }
                }
            }
        }
        refreshDefaultBrowserFlag()
        if (prefs.restoreSession.value) {
            restoreSessionIfAny()
        }
        viewModelScope.launch(Dispatchers.IO) {
            val cutoff = System.currentTimeMillis() - prefs.historyDays.value * 86_400_000L
            db.history().pruneOlderThan(cutoff)
            seedQuickAccessIfEmpty()
            ensureQuickAccessPositions()
        }
        if (prefs.secretStay.value && !prefs.hasSecretPassword()) {
            _ui.update { it.copy(secretMode = true) }
        }
    }

    private fun restoreSessionIfAny() {
        val saved = sessionStore.load() ?: return
        val tabs = saved.tabs.orEmpty().map { s ->
            BrowserTab(
                id = s.id.ifBlank { UUID.randomUUID().toString() },
                title = s.title.ifBlank { "Sekme" },
                url = s.url,
                groupId = s.groupId,
                desktopMode = s.desktopMode,
                isSecret = false,
                isLoading = s.url.isNotBlank()
            )
        }.ifEmpty { return }
        val active = tabs.find { it.id == saved.activeTabId }?.id ?: tabs.first().id
        val activeTab = tabs.first { it.id == active }
        _ui.value = BrowserUiState(
            tabs = tabs,
            activeTabId = active,
            addressText = activeTab.url,
            pendingLoadUrl = activeTab.url
        )
    }

    private fun homeUrl(): String =
        prefs.homePage.value.ifBlank { BrowserPreferences.DEFAULT_HOME }

    /** Hızlı erişim ana sayfası açıksa boş ızgara, değilse kayıtlı URL. */
    private fun startUrl(): String =
        if (prefs.quickAccessHome.value) "" else homeUrl()

    private fun homeTab(secret: Boolean = false): BrowserTab {
        val url = startUrl()
        return BrowserTab(
            url = url,
            title = if (url.isBlank()) "Hızlı erişim" else "Ana sayfa",
            isSecret = secret,
            isLoading = url.isNotBlank()
        )
    }

    private fun freshHomeSession(): BrowserUiState {
        val tab = homeTab()
        return BrowserUiState(
            tabs = listOf(tab),
            activeTabId = tab.id,
            addressText = tab.url,
            pendingLoadUrl = tab.url
        )
    }

    /** Gizli mod hariç açık sekmeleri kaydeder (restore_session açıksa). */
    fun persistSession() {
        val state = _ui.value
        if (!prefs.restoreSession.value || state.secretMode) {
            if (state.secretMode) sessionStore.clear()
            return
        }
        sessionStore.save(state.tabs, state.activeTabId, secretMode = false)
    }

    fun saveWebViewState(tabId: String, bundle: Bundle) {
        // O5: destroy sırasındaki geri kayıt, kapatılmış sekmenin Bundle'ını
        // geri getiriyordu (bellek sızıntısı + gizli sekme URL'lerinin RAM'de kalması).
        if (_ui.value.tabs.none { it.id == tabId }) return
        webViewStates[tabId] = bundle
    }

    fun takeWebViewState(tabId: String): Bundle? = webViewStates.remove(tabId)

    fun clearWebViewState(tabId: String) {
        webViewStates.remove(tabId)
        liveWebViews.remove(tabId)
    }

    fun markWebViewLive(tabId: String) {
        liveWebViews.add(tabId)
    }

    fun unmarkWebViewLive(tabId: String) {
        liveWebViews.remove(tabId)
    }

    fun liveWebViewIds(): Set<String> = liveWebViews.toSet()

    fun clearLiveWebViews() {
        liveWebViews.clear()
    }

    fun hasLiveOrSavedWebView(tabId: String): Boolean =
        tabId in liveWebViews || webViewStates.containsKey(tabId)

    fun isUnsafeAllowed(url: String): Boolean {
        val host = Uri.parse(url).host?.lowercase(Locale.US) ?: return false
        return host in unsafeAllowHosts
    }

    fun goHome() {
        val home = startUrl()
        _ui.update { state ->
            val tabs = state.tabs.map { t ->
                if (t.id == state.activeTabId) {
                    t.copy(
                        url = home,
                        isLoading = home.isNotBlank(),
                        progress = 0,
                        title = if (home.isBlank()) "Hızlı erişim" else "Ana sayfa",
                        // K2: Ana sayfa boşken (hızlı erişim) geri/ileri geçmişi yok sayılır;
                        // aksi halde bayat `canGoBack` geri tuşunu yanlış aktif tutuyordu.
                        canGoBack = false,
                        canGoForward = false
                    )
                } else t
            }
            state.copy(
                tabs = tabs,
                addressText = home,
                pendingLoadUrl = home,
                // K2: Askıda kalmış geri/ileri talebi bir sonraki WebView'e sıçramasın
                pendingNav = null,
                sheet = BrowserSheet.None,
                sheetStack = emptyList(),
                findBarVisible = false,
                webReloadToken = System.currentTimeMillis()
            )
        }
    }

    fun newHomeTab() = newTab(startUrl(), secret = _ui.value.secretMode)

    fun setHistoryQuery(q: String) {
        historyQuery.value = q
    }

    fun setHomePage(url: String) {
        val normalized = UrlUtils.normalizeInput(url, prefs.searchEngine.value)
            .takeIf { UrlUtils.isHttp(it) }
            ?: BrowserPreferences.DEFAULT_HOME
        prefs.setHomePage(normalized)
    }

    fun refreshDefaultBrowserFlag() {
        _isDefaultBrowser.value = DefaultBrowserHelper.isDefaultBrowser(getApplication())
    }

    fun warnUnsafeUrl(url: String) {
        _unsafePrompt.value = url
        snack("Güvensiz site engellendi")
    }

    fun dismissUnsafe() {
        _unsafePrompt.value = null
    }

    fun proceedUnsafe(url: String) {
        _unsafePrompt.value = null
        Uri.parse(url).host?.lowercase(Locale.US)?.let { unsafeAllowHosts.add(it) }
        _ui.update { it.copy(pendingLoadUrl = url, addressText = url) }
        patchActive { it.copy(url = url) }
    }

    fun warnSsl(url: String) {
        _sslPrompt.value = url.ifBlank { "bilinmeyen" }
        snack("SSL sertifika hatası — bağlantı iptal edildi")
    }

    fun dismissSsl() {
        _sslPrompt.value = null
    }

    private val enqueueLock = kotlinx.coroutines.sync.Mutex()
    private val permissionRequest = MutableStateFlow<(() -> Unit)?>(null)
    val pendingDownloadPermission = permissionRequest.asStateFlow()
    private val notices = kotlinx.coroutines.channels.Channel<DownloadEntity>(kotlinx.coroutines.channels.Channel.UNLIMITED)
    suspend fun nextDownloadNotice() = notices.receive()

    fun resumeDownload(granted: Boolean) {
        val start = permissionRequest.value ?: return
        permissionRequest.value = null
        if (granted) start() else snack("İndirmek için depolama izni gerekiyor")
    }

    fun downloadUrl(url: String, userAgent: String? = null, disposition: String? = null,
                    mime: String? = null, page: String? = null) {
        if (!android.webkit.URLUtil.isNetworkUrl(url)) return snack("Bağlantı desteklenmiyor")
        val app = getApplication<Application>()
        fun start() {
            viewModelScope.launch {
                try {
                    enqueueLock.withLock {
                        downloadHelper.enqueue(
                            url, userAgent, disposition, mime, page,
                            recordInDb = !_ui.value.secretMode
                        )
                    }
                    snack("İndirme sıraya alındı")
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    snack("İndirme başlatılamadı. Depolama iznini ve bağlantıyı kontrol edin.")
                }
            }
        }
        if (android.os.Build.VERSION.SDK_INT < 29 &&
            app.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permissionRequest.value = ::start
        } else start()
    }

    fun clearBrowsingData(
        cookies: Boolean,
        cache: Boolean,
        history: Boolean,
        downloadsMeta: Boolean
    ) {
        viewModelScope.launch {
            // Seçime sadık temizleme — yalnız geçmiş seçilince çerez silinmez (KVKK minimizasyon)
            if (cookies || history || downloadsMeta || cache) {
                BrowsingDataCleaner.clearAll(
                    getApplication(),
                    includeCookies = cookies,
                    includeHistory = history,
                    includeDownloadsMeta = downloadsMeta,
                    includeCache = cache
                )
                // O17: DB geçmişle birlikte canlı WebView geri/ileri listeleri de
                if (history) notifyWebHistoryCleared()
            }
            if (cache) BrowsingDataCleaner.clearCache(getApplication())
            snack("Tarama verileri temizlendi")
        }
    }

    fun cancelDownload(item: com.makay.browser.data.db.DownloadEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            downloadHelper.deleteFromDevice(item)
            db.downloads().delete(item)
            snack("İndirme iptal edildi ve cihazdan silindi")
        }
    }

    fun deleteDownloadsFromDevice(items: List<com.makay.browser.data.db.DownloadEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            items.forEach { item ->
                downloadHelper.deleteFromDevice(item)
                db.downloads().delete(item)
            }
            snack(
                if (items.size == 1) "Dosya listeden ve cihazdan silindi"
                else "${items.size} dosya listeden ve cihazdan silindi"
            )
        }
    }

    fun openDownloadsFolder() {
        val intent = Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { getApplication<Application>().startActivity(intent) }
            .onFailure { snack("İndirilenler klasörü açılamadı") }
    }

    fun openDownload(item: com.makay.browser.data.db.DownloadEntity) {
        val id = downloadHelper.parseSystemId(item.status) ?: return
        val uri = downloadHelper.openDownload(id) ?: return snack("Dosya bulunamadı")
        val mime = DownloadPolicy.mime(item.fileName, getApplication<Application>().contentResolver.getType(uri))
        val ctx = getApplication<Application>()
        if (mime == "application/pdf") {
            viewModelScope.launch {
                val localPath = downloadHelper.localPathForId(id)
                if (localPath.isNotBlank()) {
                    val act = ctx as? Activity ?: return@launch
                    act.startActivity(PdfViewerActivity.intent(act, localPath))
                }
            }
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(intent) }
            .onFailure { snack("Dosya açılamadı") }
    }

    fun shareDownload(item: com.makay.browser.data.db.DownloadEntity): Intent? {
        val id = downloadHelper.parseSystemId(item.status) ?: return null
        val uri = downloadHelper.openDownload(id) ?: return null
        val mime = java.net.URLConnection.guessContentTypeFromName(item.fileName) ?: "*/*"
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, item.fileName)
            clipData = android.content.ClipData.newRawUri(item.fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun snackMessage(msg: String) = snack(msg)

    fun reportPageLoadError(message: String) { _ui.update { it.copy(pageLoadError = message) } }
    fun clearPageLoadError() { _ui.update { it.copy(pageLoadError = null) } }
    fun openCurrentPageExternally() {
        val url = activeTab()?.url?.takeIf { UrlUtils.isHttp(it) } ?: return
        runCatching {
            getApplication<Application>().startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { snack("Harici tarayıcı açılamadı") }
    }

    fun deleteQuickAccess(item: com.makay.browser.data.db.QuickAccessEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.quickAccess().delete(item)
            snack("Hızlı erişimden kaldırıldı")
        }
    }

    fun addQuickAccessCurrent() {
        val tab = activeTab() ?: return
        if (!UrlUtils.isHttp(tab.url)) {
            snack("Geçerli sayfa eklenemez")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            bumpQuickAccess(tab.title.ifBlank { UrlUtils.displayHost(tab.url) }, tab.url)
            snack("Hızlı erişime eklendi")
        }
    }

    fun addQuickAccess(title: String, url: String) {
        val normalized = UrlUtils.normalizeInput(url, prefs.searchEngine.value)
        if (!UrlUtils.isHttp(normalized)) {
            snack("Geçerli bir adres girin")
            return
        }
        val name = title.trim().ifBlank { UrlUtils.displayHost(normalized) }
        viewModelScope.launch(Dispatchers.IO) {
            val existing = db.quickAccess().findByUrl(normalized)
            if (existing != null) {
                db.quickAccess().update(existing.copy(title = name))
            } else {
                val pos = db.quickAccess().maxPosition() + 1
                db.quickAccess().upsert(
                    QuickAccessEntity(title = name, url = normalized, position = pos)
                )
            }
            snack("Hızlı erişime eklendi")
        }
    }

    fun updateQuickAccess(item: QuickAccessEntity, title: String, url: String) {
        val normalized = UrlUtils.normalizeInput(url, prefs.searchEngine.value)
        if (!UrlUtils.isHttp(normalized)) {
            snack("Geçerli bir adres girin")
            return
        }
        val name = title.trim().ifBlank { UrlUtils.displayHost(normalized) }
        viewModelScope.launch(Dispatchers.IO) {
            db.quickAccess().update(item.copy(title = name, url = normalized))
            snack("Hızlı erişim güncellendi")
        }
    }

    fun moveQuickAccess(item: QuickAccessEntity, delta: Int) {
        if (delta == 0) return
        viewModelScope.launch(Dispatchers.IO) {
            val list = db.quickAccess().listAll().toMutableList()
            val from = list.indexOfFirst { it.id == item.id }
            val to = from + delta
            if (from < 0 || to !in list.indices) return@launch
            val moved = list.removeAt(from)
            list.add(to, moved)
            list.forEachIndexed { index, entry ->
                db.quickAccess().update(entry.copy(position = index))
            }
        }
    }

    /**
     * Yalnızca «yukarı/aşağı» FAB görünürlüğü — sürekli px güncellemesi Compose'u kilitlemesin.
     */
    private val _showScrollFabs = MutableStateFlow(false)
    val showScrollFabs: StateFlow<Boolean> = _showScrollFabs.asStateFlow()

    private val _videoPlaying = MutableStateFlow(false)
    val videoPlaying: StateFlow<Boolean> = _videoPlaying.asStateFlow()

    private val _videoFullscreen = MutableStateFlow(false)
    val videoFullscreen: StateFlow<Boolean> = _videoFullscreen.asStateFlow()

    fun setVideoPlaying(playing: Boolean) {
        if (_videoPlaying.value != playing) _videoPlaying.value = playing
    }

    /** JS köprüsü: kullanıcının son video ses tercihi kalıcı olsun. */
    fun setVideoSoundOn(on: Boolean) {
        if (prefs.videoSoundOn.value != on) prefs.setVideoSoundOn(on)
    }

    /** O13: Sekme bazlı oynatma durumu — yalnız aktif sekme global state'i etkiler. */
    private val videoPlayingTabs =
        java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun setVideoPlayingForTab(tabId: String, playing: Boolean) {
        if (tabId.isEmpty()) {
            setVideoPlaying(playing)
            return
        }
        if (playing) videoPlayingTabs.add(tabId) else videoPlayingTabs.remove(tabId)
        if (tabId == _ui.value.activeTabId) setVideoPlaying(playing)
    }

    /** Sekme değişiminde yeni aktif sekmenin bilinen oynatma durumuna geç. */
    fun syncVideoPlayingForActiveTab() {
        setVideoPlaying(videoPlayingTabs.contains(_ui.value.activeTabId))
    }

    /** O11: JS failRestore — CSS tam ekran sayfada geri alındı (bayrak senkronu). */
    private val _videoFsRestoreToken = MutableStateFlow(0L)
    val videoFsRestoreToken: StateFlow<Long> = _videoFsRestoreToken.asStateFlow()

    fun notifyCssFsRestored() {
        _videoFsRestoreToken.value = _videoFsRestoreToken.value + 1
    }

    /** O17: Geçmiş silinince havuzdaki WebView'lerin geri/ileri listesi de temizlenir. */
    private val _webClearHistoryToken = MutableStateFlow(0L)
    val webClearHistoryToken: StateFlow<Long> = _webClearHistoryToken.asStateFlow()

    private fun notifyWebHistoryCleared() {
        _webClearHistoryToken.value = System.currentTimeMillis()
    }

    /** 1c: Geri tuşu açık popup'ı kapatsın — BrowserWebView bu jetonla onClose'u çağırır. */
    private val _oauthDismissToken = MutableStateFlow(0L)
    val oauthDismissToken: StateFlow<Long> = _oauthDismissToken.asStateFlow()

    fun requestOauthPopupDismiss() {
        _oauthDismissToken.value = System.currentTimeMillis()
    }

    fun setVideoFullscreen(active: Boolean) {
        if (_videoFullscreen.value != active) _videoFullscreen.value = active
    }

    /** WebView katmanı tarafından bağlanır — native custom view kapatma */
    @Volatile
    var hideVideoFullscreen: (() -> Unit)? = null

    fun exitVideoFullscreen() {
        hideVideoFullscreen?.invoke()
        setVideoFullscreen(false)
    }

    fun onScrollY(y: Int) {
        val enabled = prefs.scrollButtons.value
        val show = enabled && y > 360
        if (_showScrollFabs.value != show) _showScrollFabs.value = show
    }

    fun scrollToTop() = _ui.update { it.copy(pendingScroll = "top") }
    fun scrollToBottom() = _ui.update { it.copy(pendingScroll = "bottom") }
    fun consumePendingScroll() = _ui.update { it.copy(pendingScroll = null) }

    fun setOauthOverlayVisible(visible: Boolean) {
        if (_ui.value.oauthOverlayVisible == visible) return
        _ui.update { it.copy(oauthOverlayVisible = visible) }
    }

    fun dismissPasswordOffer() = _ui.update { it.copy(passwordOffer = null) }
    fun dismissPasswordSave() = _ui.update { it.copy(passwordSave = null) }

    /**
     * D24: Şifre teklifi/doldurma/kayıt yalnız GÜVENLİ kökenlerde —
     * Parola işlemleri yalnız geçerli HTTPS kaynaklarında yapılır.
     */
    private fun isSecurePasswordOrigin(url: String): Boolean = passwordOrigin(url) != null

    fun onPasswordFieldFocused() {
        if (_ui.value.secretMode) return
        if (_ui.value.passwordOffer != null || _ui.value.passwordSave != null) return
        offerPasswordsIfAny()
    }

    fun onLoginCaptured(json: String, bridgeOrigin: String) {
        if (!acceptsPasswordBridge() || json.length > 16_384) return
        val page = activeTab()?.url.orEmpty()
        val origin = passwordOrigin(page) ?: return
        if (origin != bridgeOrigin) return
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return
        val user = obj.optString("u").trim()
        val pass = obj.optString("p")
        if (pass.isEmpty()) return
        val host = Uri.parse(origin).encodedAuthority ?: return
        val already = passwordVault.findForUrl(page).any {
            it.username.equals(user, true) && it.password == pass
        }
        if (already) return
        val current = _ui.value.passwordSave
        if (current != null && current.origin == origin && current.username == user && current.password == pass) return
        _ui.update { it.copy(passwordSave = PasswordSaveOffer(host, user, pass, origin), passwordOffer = null) }
    }

    fun acceptsPasswordBridge(): Boolean {
        if (_ui.value.secretMode || !prefs.savePasswords.value) return false
        val url = activeTab()?.url.orEmpty()
        // D24: Form köprüsü yalnız güvenli kökenlerde çalışır
        if (!isSecurePasswordOrigin(url)) return false
        // Google/Apple hesap sayfalarında form köprüsü SSO akışını bozmasın
        val host = runCatching { Uri.parse(url).host?.lowercase(Locale.US) }.getOrNull().orEmpty()
        if (host == "accounts.google.com" || host.endsWith(".accounts.google.com") ||
            host == "appleid.apple.com" || host.contains("login.microsoftonline.com")
        ) return false
        return true
    }

    fun confirmPasswordSave() {
        val offer = _ui.value.passwordSave ?: return
        _ui.update { it.copy(passwordSave = null) }
        savePassword(offer.host, offer.username, offer.password, offer.origin)
    }

    fun offerPasswordsIfAny() {
        if (_ui.value.secretMode || !prefs.savePasswords.value) return
        // D24: http kökeninde kayıtlı şifreler teklif edilmez
        if (!isSecurePasswordOrigin(activeTab()?.url.orEmpty())) return
        val list = credentialsForActivePage()
        if (list.isEmpty()) return
        _ui.update { it.copy(passwordOffer = PasswordOffer(list)) }
    }

    fun fillPassword(cred: SavedCredential) {
        // O19: Doldurma anında host yeniden doğrulanır — open-redirect ile
        // başka bir sayfaya kayıtlı şifre enjekte edilemesin.
        val page = activeTab()?.url.orEmpty()
        val origin = passwordOrigin(page)
        if (_ui.value.secretMode || !prefs.savePasswords.value || origin == null || !cred.matchesUrl(page)) {
            snack("Şifre bu sayfaya doldurulamıyor (site eşleşmiyor)")
            _ui.update { it.copy(passwordOffer = null) }
            return
        }
        val userLit = JSONObject.quote(cred.username)
        val passLit = JSONObject.quote(cred.password)
        val js = """
            (function(){
              if (window !== window.top || location.origin !== ${JSONObject.quote(origin)}) return 'blocked';
              var p=document.querySelector('input[type=password]');
              if (!p) return 'none';
              var form = p.form;
              if (form && new URL(form.action, location.href).origin !== location.origin) return 'blocked';
              if (form && Array.prototype.some.call(document.querySelectorAll('[formaction]'), function(control){
                return control.form === form && new URL(control.formAction, location.href).origin !== location.origin;
              })) return 'blocked';
              var scope = form || document;
              var user = $userLit;
              var pass = $passLit;
              function setVal(el, v){
                if(!el) return;
                el.focus();
                el.value = v;
                el.dispatchEvent(new Event('input',{bubbles:true}));
                el.dispatchEvent(new Event('change',{bubbles:true}));
              }
              var u=scope.querySelector('input[type=email],input[type=text],input[name*=user i],input[name*=mail i],input[autocomplete=username]');
              setVal(u, user);
              setVal(p, pass);
              return (u||p) ? 'ok' : 'none';
            })();
        """.trimIndent()
        _ui.update { it.copy(pendingJs = js, passwordOffer = null) }
        snack("Şifre dolduruldu")
    }

    private suspend fun refreshDownload(item: DownloadEntity) {
        val sid = downloadHelper.parseSystemId(item.status) ?: return
        val state = runCatching { downloadHelper.queryStatus(sid) }.getOrNull() ?: return
        val status = if (state.startsWith("failed:")) state else "$state:$sid"
        if (item.status == status) return
        val updated = item.copy(status = status)
        db.downloads().update(updated)
        if (item.status.substringBefore(':') in activeStates && state.substringBefore(':') !in activeStates)
            notices.trySend(updated)
    }

    fun refreshDownloadStatuses() {
        viewModelScope.launch(Dispatchers.IO) {
            downloads.value.filterNot { it.status.substringBefore(':') in activeStates }
                .forEach { refreshDownload(it) }
        }
    }

    fun refreshPasswords() {
        _passwords.value = passwordVault.listAll()
    }

    fun savePassword(host: String, username: String, password: String, origin: String? = null) {
        if (host.isBlank() || password.isBlank()) {
            snack("Host ve şifre gerekli")
            return
        }
        passwordVault.upsert(
            SavedCredential(host = host, username = username, password = password, origin = origin)
        )
        refreshPasswords()
        snack("Şifre cihazda şifreli kaydedildi")
    }

    fun deletePassword(id: String) {
        passwordVault.delete(id)
        refreshPasswords()
        snack("Şifre silindi")
    }

    fun credentialsForActivePage(): List<SavedCredential> {
        val url = activeTab()?.url.orEmpty()
        // D24: Yalnız güvenli kökenlerde kimlik bilgisi listelenir
        if (!isSecurePasswordOrigin(url)) return emptyList()
        return passwordVault.findForUrl(url)
    }

    fun saveWireGuardConfig(text: String) {
        runCatching {
            wireGuard.saveConfig(text)
            snack("WireGuard yapılandırması kaydedildi")
        }.onFailure { snack(it.message ?: "Geçersiz yapılandırma") }
    }

    fun connectWireGuard() {
        val msg = wireGuard.openWireGuardOrStore(getApplication())
        snack(msg)
    }

    fun clearWireGuard() {
        wireGuard.clearConfig()
        snack("VPN yapılandırması silindi")
    }

    fun openVideoPip() {
        // O3: boş sekmede bekleyen script bir sonraki sayfaya sıçramasın
        if (activeTab()?.url?.let { UrlUtils.isHttp(it) } != true) {
            snack("Önce bir web sayfası açın")
            return
        }
        _ui.update { it.copy(pendingJs = VideoDetectScript.EXTRACT, sheet = BrowserSheet.None, sheetStack = emptyList()) }
    }

    fun consumePendingVideo() {
        _pendingVideo.value = null
    }

    fun handleVideoDetectResult(json: String) {
        val cleaned = json.trim().removeSurrounding("\"").replace("\\\"", "\"")
        val obj = runCatching { JSONObject(cleaned) }.getOrNull() ?: return
        if (!obj.optBoolean("ok")) {
            snack(
                when (obj.optString("reason")) {
                    "blob" -> "Bu video akışı yakalanamadı (blob)"
                    "no_video" -> "Sayfada video bulunamadı"
                    else -> "Video URL bulunamadı"
                }
            )
            return
        }
        val src = obj.optString("src")
        val title = obj.optString("title")
        if (src.isBlank()) {
            snack("Video URL boş")
            return
        }
        _pendingVideo.value = src to title
        val ctx = getApplication<Application>()
        ctx.startActivity(
            VideoPlayerActivity.intent(ctx, src, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        consumePendingVideo()
    }

    fun privacyPolicyText(): String = """
        Makay Browser gizlilik özeti
        
        • Yer imleri, geçmiş, şifreler ve VPN yapılandırması yalnızca bu cihazda tutulur.
        • Şifreler Android Keystore ile şifrelenir; bulut senkronu yoktur.
        • Güncelleme denetimi: github.com/makaydestek/makay-browser
        • Reklam/izleyici engelleme ve korumalı tarama cihaz üzerinde çalışır.
        • WireGuard: yapılandırma cihazda saklanır; tünel resmi WireGuard uygulaması ile kurulur.
        • GoodbyeDPI Windows içindir; Android’de kullanılmaz.
        • Gizli mod: geçmiş, indirme kaydı, çerezler ve form verileri kalıcı olarak saklanmaz; çıkışta gizli oturumun çerezleri ve site verileri silinir.
        • Eski arama önerileri: Geçmiş → Temizle, WebView otomatik doldurma kayıtlarını siler. Yeni arama kayıtları tutulmaz.
        • Şifre yöneticisi ekranı ekran görüntüsüne ve uygulama önizlemesine kapatılır.
        
        İzinler ve nedenleri bu cihazda yalnız işlem sırasında sorulur:
        • İnternet: web sayfaları, güncelleme denetimi ve filtre listeleri.
        • Bildirimler: yeni sürüm bildirimi, indirme bildirimi ve açık VPN bildirimi. İzin vermezseniz uygulama içi uyarılar çalışmaya devam eder.
        • Kamera: QR kod tarama ve siz izin verirseniz sitelerin kamera isteği.
        • Mikrofon: yalnızca bir site ses isteyip siz izin verirseniz.
        • Konum: yalnızca bir site konum isteyip siz izin verirseniz.
        • Depolama (Android 9 ve altı): indirilen dosyayı ve yer imi dışa aktarımını İndirilenler klasörüne kaydetmek için. Android 10 ve üzerinde bu izin gerekmez.
        • Biyometrik: yalnızca gizli mod kilidini açmak için.
        • VPN: yalnızca siz WireGuard bağlantısını başlatırsanız kullanılır.
        • Bilinmeyen uygulama kurulumu: yalnızca doğrulanmış güncelleme APK’sını kurmak için istenir.
        
        Tam metin: uygulama deposundaki PRIVACY.md
    """.trimIndent()

    fun extensions(): List<ExtensionItem> {
        val type = object : TypeToken<List<ExtensionItem>>() {}.type
        return runCatching {
            gson.fromJson<List<ExtensionItem>>(prefs.extensionsJson.value, type)
        }.getOrDefault(emptyList()).map { extension ->
            if (extension.id == "adblock") extension.copy(enabled = prefs.adBlock.value) else extension
        }
    }

    fun setExtensionEnabled(id: String, enabled: Boolean) {
        val updated = extensions().map { if (it.id == id) it.copy(enabled = enabled) else it }
        prefs.setExtensionsJson(gson.toJson(updated))
        when (id) {
            "adblock" -> setAdBlocking(enabled)
            "dark" -> prefs.setForceDark(enabled)
        }
        snack(if (enabled) "Eklenti açıldı" else "Eklenti kapatıldı")
    }

    fun openSheet(sheet: BrowserSheet) = _ui.update { it.pushMenu(sheet) }
    fun closeSheet() = _ui.update { it.popMenu() }
    fun clearSnackbar() = _ui.update { it.copy(snackbar = null) }
    fun consumePendingLoad() = _ui.update { it.copy(pendingLoadUrl = null) }
    fun consumePendingJs() = _ui.update { it.copy(pendingJs = null) }
    fun consumePendingHelperJs() = _ui.update { it.copy(pendingHelperJs = null) }
    fun consumePendingFind() = _ui.update { it.copy(pendingFind = null) }
    fun consumePendingNav() = _ui.update { it.copy(pendingNav = null) }
    /** D3: Aynı değerli komut tekrarı StateFlow'da yutulmasın — jeton her adımda değişir. */
    private val pendingCmdSeq = java.util.concurrent.atomic.AtomicLong(0)
    fun navBack() = _ui.update {
        it.copy(pendingNav = "back", pendingNavToken = pendingCmdSeq.incrementAndGet())
    }
    fun navForward() = _ui.update {
        it.copy(pendingNav = "forward", pendingNavToken = pendingCmdSeq.incrementAndGet())
    }
    fun navReload() = _ui.update {
        it.copy(pendingNav = "reload", pendingNavToken = pendingCmdSeq.incrementAndGet())
    }

    fun activeTab(): BrowserTab? {
        val s = _ui.value
        return s.tabs.firstOrNull { it.id == s.activeTabId } ?: s.tabs.firstOrNull()
    }

    fun updateAddress(text: String) = _ui.update { it.copy(addressText = text) }

    fun submitAddress(raw: String) {
        val url = UrlUtils.normalizeInput(raw, prefs.searchEngine.value)
        loadUrl(url)
    }

    fun loadUrl(url: String) {
        // Savunma derinliği (K1): çalıştırılabilir/yerel şemalar hiçbir kaynaktan
        // (intent, yer imi, menü) yüklenemez — javascript: o anki sayfanın bağlamında
        // çalışıp oturum çalabilir.
        val probe = url.trim()
        if (probe.startsWith("javascript:", true) ||
            probe.startsWith("vbscript:", true) ||
            probe.startsWith("file:", true) ||
            probe.startsWith("content:", true)
        ) return
        val cleaned = if (prefs.trackingProtection.value != TrackingProtection.OFF) {
            UrlUtils.stripTrackingParams(url)
        } else url
        _ui.update { state ->
            val tabs = state.tabs.map { t ->
                if (t.id == state.activeTabId) t.copy(url = cleaned, isLoading = true, progress = 0)
                else t
            }
            state.copy(
                tabs = tabs,
                addressText = cleaned,
                pendingLoadUrl = cleaned,
                sheet = BrowserSheet.None,
                sheetStack = emptyList()
            )
        }
    }

    fun onPageStarted(url: String) {
        _showScrollFabs.value = false
        // O6: Gizli oturumda ziyaret edilen kökenler çıkışta hedefli temizlenir
        trackSecretOrigin(url)
        // O2: Sayfa değişti — eski sayfaya ait bekleyen JS istekleri geçersiz
        awaitingHtmlSave = false
        awaitingSelectedText = false
        awaitingAssistCapture = false
        patchActive { it.copy(url = url, isLoading = true, progress = 0, title = it.title) }
        _ui.update {
            it.copy(
                addressText = url,
                siteCertificate = null,
                pageLoadError = null,
                pendingJs = null,
                // O19: Navigasyonda şifre teklifleri temizlenmiyordu — açık kalan
                // teklif/kayıt penceresi yeni sayfaya yanlışlıkla uygulanabiliyordu.
                passwordOffer = null,
                passwordSave = null,
                pageTextCache = if (url.startsWith("data:text/html", true)) it.pageTextCache else ""
            )
        }
    }

    /** O1: Arka planda biten sayfa — yalnız o sekmeyi güncelle, global durumu değil. */
    fun onPageStartedBackground(tabId: String, url: String) {
        trackSecretOrigin(url)
        _ui.update { state ->
            state.copy(
                tabs = state.tabs.map { t ->
                    if (t.id == tabId) t.copy(url = url, isLoading = true, progress = 0) else t
                }
            )
        }
    }

    /** O1: Arka planda biten sayfa — `isLoading`'ı kapat (aksi halde takılı kalıyordu). */
    fun onPageFinishedBackground(tabId: String) {
        _ui.update { state ->
            state.copy(
                tabs = state.tabs.map { t ->
                    if (t.id == tabId) t.copy(isLoading = false, progress = 100) else t
                }
            )
        }
    }

    /** O1: Arka planda gezinme durumu (geri/ileri) — o sekmenin bayrağını güncelle. */
    fun onNavigationStateBackground(tabId: String, canBack: Boolean, canForward: Boolean) {
        _ui.update { state ->
            state.copy(
                tabs = state.tabs.map { t ->
                    if (t.id == tabId) t.copy(canGoBack = canBack, canGoForward = canForward) else t
                }
            )
        }
    }

    fun onSiteCertificate(info: SiteCertificateInfo?) {
        if (_ui.value.siteCertificate == info) return
        _ui.update { it.copy(siteCertificate = info) }
    }

    fun onProgress(p: Int) {
        val tab = activeTab() ?: return
        // Progress çizimi pahalı — seyrek güncelle (kaydırma sırasında jank önler)
        if (tab.progress == p) return
        if (p in 1..99 && kotlin.math.abs(p - tab.progress) < 20) return
        patchActive { it.copy(progress = p) }
    }

    fun onPageFinished(url: String, title: String, canBack: Boolean, canForward: Boolean) {
        patchActive {
            it.copy(
                url = url,
                title = title.ifBlank { UrlUtils.displayHost(url) },
                isLoading = false,
                progress = 100,
                canGoBack = canBack,
                canGoForward = canForward
            )
        }
        _ui.update {
            it.copy(
                addressText = url,
                adsBlocked = adBlock.adsBlocked,
                trackersBlocked = adBlock.trackersBlocked
            )
        }
        if (!_ui.value.secretMode && UrlUtils.isHttp(url)) {
            viewModelScope.launch(Dispatchers.IO) {
                db.history().insert(
                    HistoryEntity(title = title.ifBlank { url }, url = url, secret = false)
                )
                bumpQuickAccess(title.ifBlank { UrlUtils.displayHost(url) }, url)
            }
            persistSession()
            offerPasswordsIfAny()
        }
        injectPageHelpers()
    }

    fun onNavigationState(canBack: Boolean, canForward: Boolean) {
        val tab = activeTab() ?: return
        if (tab.canGoBack == canBack && tab.canGoForward == canForward) return
        patchActive { it.copy(canGoBack = canBack, canGoForward = canForward) }
    }

    fun newTab(url: String = "", secret: Boolean = _ui.value.secretMode) {
        val tab = BrowserTab(url = url, isSecret = secret, title = if (url.isBlank()) "Yeni sekme" else url)
        _ui.update {
            it.copy(
                tabs = it.tabs + tab,
                activeTabId = tab.id,
                addressText = url,
                pendingLoadUrl = url.ifBlank { null },
                pageTextCache = "",
                pageLoadError = null,
                sheet = BrowserSheet.None,
                sheetStack = emptyList()
            )
        }
        persistSession()
    }

    fun closeTab(id: String, dismissTabs: Boolean = false) {
        val closing = _ui.value.tabs.firstOrNull { it.id == id } ?: return
        clearWebViewState(id)
        dropTabThumbnails(listOf(id))
        _ui.update { state ->
            val remaining = state.tabs.filterNot { it.id == id }
            val tabs = remaining.ifEmpty { listOf(homeTab(secret = state.secretMode)) }
            val active = when {
                state.activeTabId != id -> state.activeTabId
                else -> tabs.last().id
            }
            val activeUrl = tabs.firstOrNull { it.id == active }?.url.orEmpty()
            val keep = hasLiveOrSavedWebView(active)
            state.copy(
                tabs = tabs,
                activeTabId = active,
                addressText = activeUrl,
                recentlyClosedTab = closing,
                pageLoadError = null,
                pageTextCache = if (state.activeTabId == id) "" else state.pageTextCache,
                pendingLoadUrl = if (keep) null else activeUrl.takeIf { it.isNotBlank() },
                sheet = if (dismissTabs) BrowserSheet.None else BrowserSheet.Tabs,
                sheetStack = if (dismissTabs) emptyList() else state.sheetStack
            )
        }
        videoPlayingTabs.remove(id)
        syncVideoPlayingForActiveTab()
        persistSession()
    }

    fun undoCloseTab() {
        val tab = _ui.value.recentlyClosedTab ?: return
        val restored = tab.copy(isLoading = false, progress = 0, canGoBack = false, canGoForward = false)
        _ui.update { state ->
            // D1: Yalnız otomatik oluşan BOŞ yer tutucu sekme kaldırılır —
            // kullanıcının kendi boş sekmeleri geri alımda silinmiyordu.
            val current = state.tabs
            val placeholderOnly = current.size == 1 &&
                current[0].url.isBlank() &&
                (current[0].title == "Yeni sekme" || current[0].title == "Hızlı erişim")
            val base = if (placeholderOnly) emptyList() else current
            val tabs = base + restored
            state.copy(
                tabs = tabs,
                activeTabId = restored.id,
                addressText = restored.url,
                pendingLoadUrl = restored.url.takeIf { it.isNotBlank() },
                recentlyClosedTab = null,
                pageLoadError = null,
                pageTextCache = "",
                sheet = BrowserSheet.Tabs
            )
        }
        persistSession()
        snack("Sekme yeniden açıldı")
    }

    fun closeAllTabs() {
        webViewStates.clear()
        _tabThumbnails.value = emptyMap()
        liveWebViews.clear()
        val tab = homeTab(secret = _ui.value.secretMode)
        _ui.update {
            it.copy(
                tabs = listOf(tab),
                activeTabId = tab.id,
                addressText = tab.url,
                pendingLoadUrl = tab.url,
                recentlyClosedTab = null,
                pageLoadError = null,
                pageTextCache = "",
                sheet = BrowserSheet.None,
                sheetStack = emptyList()
            )
        }
        persistSession()
    }

    /** Sekme önizleme görüntüleri (Samsung benzeri kart); yalnızca bellekte tutulur. */
    private val _tabThumbnails = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val tabThumbnails: StateFlow<Map<String, Bitmap>> = _tabThumbnails.asStateFlow()

    fun setTabThumbnail(id: String, bitmap: Bitmap) {
        _tabThumbnails.update { it + (id to bitmap) }
    }

    private fun dropTabThumbnails(ids: Collection<String>) {
        _tabThumbnails.update { it - ids.toSet() }
    }

    /** Samsung «Diğer sekmeleri kapat»: seçilen sekme dışındakileri kapatır. */
    fun closeOtherTabs(keepId: String) {
        val state = _ui.value
        if (state.tabs.none { it.id == keepId }) return
        val closing = state.tabs.filter { it.id != keepId }
        closing.forEach {
            clearWebViewState(it.id)
            videoPlayingTabs.remove(it.id)
        }
        dropTabThumbnails(closing.map { it.id })
        _ui.update { it.copy(tabs = it.tabs.filter { t -> t.id == keepId }, recentlyClosedTab = null) }
        selectTab(keepId)
        _ui.update { it.copy(sheet = BrowserSheet.Tabs) }
        snackMessage("${closing.size} sekme kapatıldı")
    }

    /** Sekmeyi listede bir konum sola (-1) veya sağa (+1) taşır. */
    fun moveTab(id: String, delta: Int) {
        _ui.update { state ->
            val list = state.tabs.toMutableList()
            val from = list.indexOfFirst { it.id == id }
            val to = (from + delta).coerceIn(0, list.lastIndex)
            if (from < 0 || to == from) return@update state
            list.add(to, list.removeAt(from))
            state.copy(tabs = list)
        }
        persistSession()
    }

    fun selectTab(id: String) {
        val tab = _ui.value.tabs.firstOrNull { it.id == id } ?: return
        val keep = hasLiveOrSavedWebView(id)
        _ui.update {
            it.copy(
                activeTabId = id,
                addressText = tab.url,
                sheet = BrowserSheet.None,
                sheetStack = emptyList(),
                pageLoadError = null,
                pageTextCache = "",
                // K2/O14: Askıda kalmış geri/ileri/tam ekran talebi yeni sekmede uygulanmasın
                pendingNav = null,
                // Canlı WebView veya kayıtlı state varsa yeniden loadUrl yapma
                pendingLoadUrl = if (keep) null else tab.url.ifBlank { null }
            )
        }
        // O13: Yeni aktif sekmenin oynatma durumuna geç (eskisinin "çalıyor" bayrağı
        // kalırsa rotasyonda olmayan bir video tam ekranı tetiklenirdi)
        syncVideoPlayingForActiveTab()
        persistSession()
    }

    fun toggleSecretMode(enable: Boolean) {
        if (!enable) {
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    db.history().clearSecret()
                    // O6: önce gizli oturumun çerezleri atılır, ardından normal
                    // oturumun girişleri geri yüklenir (global wipe tek başına
                    // normal oturumdaki tüm girişleri kalıcı siliyordu).
                    wipeAllCookies()
                    restoreNormalCookies()
                    clearSecretOriginStorage()
                }
                clearClipboardQuietly()
                webViewStates.clear()
                liveWebViews.clear()
                val tab = homeTab(secret = false)
                _ui.update {
                    it.copy(
                        secretMode = false,
                        tabs = listOf(tab),
                        activeTabId = tab.id,
                        addressText = tab.url,
                        pendingLoadUrl = tab.url,
                        recentlyClosedTab = null,
                        pageTextCache = "",
                        webReloadToken = System.currentTimeMillis()
                    )
                }
                persistSession()
            }
        } else {
            persistSession()
            viewModelScope.launch {
                // O6: normal çerezler yedeklenip temizlenir — gizli oturum tertemiz
                // başlar, çıkışta normal girişler aynen geri gelir.
                withContext(Dispatchers.IO) { snapshotAndWipeNormalCookies() }
                sessionStore.clear()
                webViewStates.clear()
                liveWebViews.clear()
                val tab = homeTab(secret = true)
                _ui.update {
                    it.copy(
                        secretMode = true,
                        tabs = listOf(tab),
                        activeTabId = tab.id,
                        addressText = tab.url,
                        pendingLoadUrl = tab.url,
                        recentlyClosedTab = null,
                        pageLoadError = null,
                        pageTextCache = "",
                        webReloadToken = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    // ---- O6: gizli oturum çerez / depolama izolasyonu ----

    /** Girişte yedeklenen normal oturum çerezleri: url → "ad=değer; ad2=değer2". */
    @Volatile
    private var secretCookieBackup: Map<String, String> = emptyMap()

    /** Gizli oturumda ziyaret edilen kökenler — çıkışta yalnız onlar temizlenir. */
    private val secretOrigins =
        java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private suspend fun snapshotAndWipeNormalCookies() {
        val cm = CookieManager.getInstance()
        val hosts = linkedSetOf<String>()
        fun addHost(url: String?) {
            if (url.isNullOrBlank()) return
            runCatching { Uri.parse(url).host?.lowercase() }.getOrNull()?.let { hosts.add(it) }
        }
        addHost(activeTab()?.url)
        runCatching {
            db.history()
                .observeRecent(System.currentTimeMillis() - 90L * 24 * 60 * 60 * 1000, 500)
                .first()
                .forEach { addHost(it.url) }
        }
        runCatching {
            db.bookmarks().observe(false).first().forEach { addHost(it.url) }
        }
        runCatching {
            quickAccess.first().forEach { addHost(it.url) }
        }

        val backup = LinkedHashMap<String, String>()
        for (host in hosts.take(300)) {
            val pairs = LinkedHashMap<String, String>()
            for (scheme in listOf("https", "http")) {
                val raw = runCatching { cm.getCookie("$scheme://$host") }.getOrNull() ?: continue
                raw.split(';').forEach { part ->
                    val p = part.trim()
                    val eq = p.indexOf('=')
                    if (eq > 0) pairs[p.substring(0, eq)] = p.substring(eq + 1)
                }
            }
            if (pairs.isNotEmpty()) {
                backup["https://$host"] =
                    pairs.entries.joinToString("; ") { "${it.key}=${it.value}" }
            }
        }
        secretCookieBackup = backup
        secretOrigins.clear()
        wipeAllCookies()
    }

    private fun wipeAllCookies() {
        val cm = CookieManager.getInstance()
        val latch = java.util.concurrent.CountDownLatch(1)
        val started = runCatching { cm.removeAllCookies { latch.countDown() } }.isSuccess
        if (started) runCatching { latch.await(2, java.util.concurrent.TimeUnit.SECONDS) }
        runCatching { cm.flush() }
    }

    private fun restoreNormalCookies() {
        val backup = secretCookieBackup
        secretCookieBackup = emptyMap()
        if (backup.isEmpty()) return
        val cm = CookieManager.getInstance()
        for ((url, header) in backup) {
            header.split(';').forEach { part ->
                val p = part.trim()
                if (p.isNotEmpty()) runCatching { cm.setCookie(url, p) }
            }
        }
        runCatching { cm.flush() }
    }

    /** O6: `deleteAllData()` normal sitelerin localStorage'unu da siliyordu. */
    private fun clearSecretOriginStorage() {
        val ws = WebStorage.getInstance()
        val origins = secretOrigins.toList()
        secretOrigins.clear()
        origins.forEach { origin -> runCatching { ws.deleteOrigin(origin) } }
    }

    private fun trackSecretOrigin(url: String) {
        if (!_ui.value.secretMode) return
        runCatching {
            val u = Uri.parse(url)
            if (u.scheme == "http" || u.scheme == "https") {
                val host = u.host ?: return@runCatching
                secretOrigins.add("${u.scheme}://$host")
            }
        }
    }

    /** Gizli mod çıkışında panoya sızan olası kişisel veriyi temizle. */
    private fun clearClipboardQuietly() {
        runCatching {
            val cm = getApplication<Application>()
                .getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                as android.content.ClipboardManager
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                cm.clearPrimaryClip()
            } else {
                cm.setPrimaryClip(android.content.ClipData.newPlainText("", ""))
            }
        }
    }

    fun toggleBookmark() {
        val tab = activeTab() ?: return
        if (tab.url.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val secret = _ui.value.secretMode
            if (db.bookmarks().exists(tab.url, secret)) {
                db.bookmarks().deleteByUrl(tab.url, secret)
                snack("Yer imi kaldırıldı")
            } else {
                val folder = "Genel"
                val pos = db.bookmarks().maxPosition(secret, folder) + 1
                db.bookmarks().upsert(
                    BookmarkEntity(
                        title = tab.title,
                        url = tab.url,
                        folder = folder,
                        secretOnly = secret,
                        position = pos
                    )
                )
                snack("Yer imi eklendi")
            }
        }
    }

    fun saveBookmarkToFolder(folder: String) {
        val tab = activeTab() ?: return
        if (!UrlUtils.isHttp(tab.url)) {
            snack("Bu sayfa yer imine eklenemez")
            return
        }
        val name = folder.trim().ifBlank { "Genel" }
        viewModelScope.launch(Dispatchers.IO) {
            val secret = _ui.value.secretMode
            val existing = db.bookmarks().find(tab.url, secret)
            if (existing != null) {
                db.bookmarks().setFolder(existing.id, name)
                snack("Klasör güncellendi")
            } else {
                val pos = db.bookmarks().maxPosition(secret, name) + 1
                db.bookmarks().upsert(
                    BookmarkEntity(
                        title = tab.title.ifBlank { UrlUtils.displayHost(tab.url) },
                        url = tab.url,
                        folder = name,
                        secretOnly = secret,
                        position = pos
                    )
                )
                snack("Yer imi eklendi")
            }
        }
    }

    fun moveBookmark(item: BookmarkEntity, folder: String) {
        moveBookmarks(listOf(item.id), folder)
    }

    fun updateBookmark(item: BookmarkEntity, title: String, url: String) {
        val cleanTitle = title.trim()
        val cleanUrl = url.trim()
        if (cleanTitle.isBlank() || !(cleanUrl.startsWith("https://", true) || cleanUrl.startsWith("http://", true))) {
            snack("Geçerli bir ad ve http/https adresi girin")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val existing = db.bookmarks().find(cleanUrl, item.secretOnly)
                require(existing == null || existing.id == item.id) { "Bu adres zaten yer imlerinde var" }
                db.bookmarks().update(item.copy(title = cleanTitle, url = cleanUrl))
            }.onSuccess {
                snack("Yer imi güncellendi")
            }.onFailure { error ->
                snack(error.message?.takeIf(String::isNotBlank) ?: "Yer imi güncellenemedi")
            }
        }
    }

    fun moveBookmarks(ids: List<Long>, folder: String) {
        val name = folder.trim().ifBlank { "Genel" }
        if (ids.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            db.bookmarks().setFolderForIds(ids, name)
            snack(
                if (ids.size == 1) "Yer imi «$name» klasörüne taşındı"
                else "${ids.size} yer imi «$name» klasörüne taşındı"
            )
        }
    }

    fun deleteBookmark(item: BookmarkEntity) {
        deleteBookmarks(listOf(item.id))
    }

    fun deleteBookmarks(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            db.bookmarks().deleteByIds(ids)
            snack(if (ids.size == 1) "Yer imi silindi" else "${ids.size} yer imi silindi")
        }
    }

    /** Aynı klasördeki yer imlerini yeni sıraya göre kaydet. */
    fun reorderBookmarks(orderedIds: List<Long>) {
        if (orderedIds.size < 2) return
        viewModelScope.launch(Dispatchers.IO) {
            orderedIds.forEachIndexed { index, id ->
                db.bookmarks().setPosition(id, index)
            }
        }
    }

    fun renameBookmarkFolder(oldName: String, newName: String) {
        val from = oldName.trim().ifBlank { return }
        val to = newName.trim().ifBlank { "Genel" }
        if (from == to) return
        viewModelScope.launch(Dispatchers.IO) {
            db.bookmarks().renameFolder(from, to, _ui.value.secretMode)
            snack("Klasör «$to» olarak yeniden adlandırıldı")
        }
    }

    /** Klasörü siler; içindeki yer imleri köke (Genel) taşınır. */
    fun deleteBookmarkFolder(name: String) {
        val from = name.trim().ifBlank { return }
        viewModelScope.launch(Dispatchers.IO) {
            db.bookmarks().renameFolder(from, "Genel", _ui.value.secretMode)
            snack("Klasör silindi, yer imleri köke taşındı")
        }
    }

    private val _bookmarkTransferBusy = MutableStateFlow(false)
    val bookmarkTransferBusy: StateFlow<Boolean> = _bookmarkTransferBusy.asStateFlow()

    private val _bookmarkTransferNeedFile = MutableStateFlow<String?>(null)
    /** Tek tık başarısız olursa UI dosya seçici açsın (kaynak tarayıcı adı). */
    val bookmarkTransferNeedFile: StateFlow<String?> = _bookmarkTransferNeedFile.asStateFlow()

    private val _bookmarkTransferStatus = MutableStateFlow<String?>(null)
    /** Aktarım ekranında kalıcı durum / hata metni. */
    val bookmarkTransferStatus: StateFlow<String?> = _bookmarkTransferStatus.asStateFlow()

    fun clearBookmarkTransferNeedFile() {
        _bookmarkTransferNeedFile.value = null
    }

    fun clearBookmarkTransferStatus() {
        _bookmarkTransferStatus.value = null
    }

    /**
     * Yer imi dosyasını içe aktarır (HTML / TXT / CSV / JSON — Samsung .txt dahil).
     * @param preserveFolders true: klasör yapısı korunur (HTML/JSON); false: hepsi [targetFolder]
     */
    fun importBookmarksFromUri(
        uri: Uri,
        preserveFolders: Boolean,
        targetFolder: String = "Genel"
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            _bookmarkTransferBusy.value = true
            _bookmarkTransferStatus.value = "Dosya okunuyor…"
            runCatching {
                val app = getApplication<Application>()
                val file = BookmarkFileReader.read(app.contentResolver, uri)
                val flat = targetFolder.trim().ifBlank { "Genel" }
                val items = BookmarkImportParser.parse(
                    file.text,
                    preserveFolders,
                    flat,
                    fileNameHint = file.displayName
                )
                if (items.isEmpty()) {
                    val preview = file.text.take(120).replace('\n', ' ')
                    error(
                        "«${file.displayName.ifBlank { "dosya" }}» içinde yer imi yok " +
                            "(${file.byteSize} bayt, ${file.encodingUsed}). " +
                            "Önizleme: $preview"
                    )
                }
                persistImported(items, flat)
                val msg = "${items.size} yer imi içe aktarıldı · ${file.displayName.ifBlank { file.encodingUsed }}"
                _bookmarkTransferStatus.value = msg
                snack(msg)
            }.onFailure {
                val msg = "İçe aktarma başarısız: ${it.message ?: "bilinmeyen hata"}"
                _bookmarkTransferStatus.value = msg
                snack(msg)
            }
            _bookmarkTransferBusy.value = false
        }
    }

    /**
     * Kurulu tarayıcıdan tek tıkla içe aktar (provider → İndirilenler HTML).
     * Bulunamazsa [bookmarkTransferNeedFile] ile dosya seçici istenir.
     */
    fun importBookmarksFromBrowser(
        packageName: String,
        browserLabel: String,
        preserveFolders: Boolean = true,
        targetFolder: String = "Genel"
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            _bookmarkTransferBusy.value = true
            val flat = targetFolder.trim().ifBlank { browserLabel.ifBlank { "Genel" } }
            val result = runCatching {
                BookmarkDirectImporter.importFromBrowser(
                    context = getApplication(),
                    packageName = packageName,
                    preserveFolders = preserveFolders,
                    flatFolder = flat
                )
            }.getOrNull()

            if (result != null && result.items.isNotEmpty()) {
                persistImported(result.items, flat)
                snack("${result.items.size} yer imi aktarıldı · ${result.source}")
            } else {
                _bookmarkTransferNeedFile.value = browserLabel
                snack("$browserLabel doğrudan okunamadı — dışa aktarım dosyasını seçin (.html / .txt)")
            }
            _bookmarkTransferBusy.value = false
        }
    }

    /** Dışa aktar: İndirilenler’e kaydet + paylaşım URI’si hazırla. */
    fun exportBookmarksOneTap(
        preserveFolders: Boolean = true,
        onReady: (shareUri: Uri?, downloadsSaved: Boolean) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            _bookmarkTransferBusy.value = true
            val current = if (_ui.value.secretMode) secretBookmarks.value else bookmarks.value
            if (current.isEmpty()) {
                snack("Dışa aktarılacak yer imi yok")
                _bookmarkTransferBusy.value = false
                withContext(Dispatchers.Main) { onReady(null, false) }
                return@launch
            }
            val app = getApplication<Application>()
            val html = BookmarkExporter.buildHtml(current, preserveFolders)
            val plain = BookmarkExporter.buildPlainText(current)
            val htmlDl = BookmarkExporter.saveToDownloads(
                app, html, "makay-bookmarks.html", "text/html"
            ) != null
            val txtDl = BookmarkExporter.saveToDownloads(
                app, plain, "makay-bookmarks.txt", "text/plain"
            ) != null
            val shareUri = runCatching { BookmarkExporter.writeShareUri(app, html) }.getOrNull()
            when {
                htmlDl || txtDl -> snack(
                    "İndirilenler’e kaydedildi" +
                        (if (htmlDl) " · makay-bookmarks.html" else "") +
                        (if (txtDl) " · makay-bookmarks.txt" else "")
                )
                shareUri == null -> snack("Dışa aktarma başarısız")
            }
            _bookmarkTransferBusy.value = false
            withContext(Dispatchers.Main) { onReady(shareUri, htmlDl || txtDl) }
        }
    }

    fun buildBookmarkExportHtml(preserveFolders: Boolean, onReady: (String?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = if (_ui.value.secretMode) secretBookmarks.value else bookmarks.value
            if (current.isEmpty()) {
                snack("Dışa aktarılacak yer imi yok")
                withContext(Dispatchers.Main) { onReady(null) }
                return@launch
            }
            val html = BookmarkExporter.buildHtml(current, preserveFolders)
            withContext(Dispatchers.Main) { onReady(html) }
        }
    }

    private suspend fun persistImported(items: List<ImportedBookmark>, flatFallback: String) {
        if (items.isEmpty()) {
            snack("Yer imi bulunamadı")
            _bookmarkTransferStatus.value = "Yer imi bulunamadı"
            return
        }
        val secret = _ui.value.secretMode
        var count = 0
        items.forEach { item ->
            val url = item.url.trim()
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return@forEach
            runCatching {
                val folder = item.folder.ifBlank { flatFallback }
                val pos = db.bookmarks().maxPosition(secret, folder) + 1
                db.bookmarks().upsert(
                    BookmarkEntity(
                        title = item.title.ifBlank { UrlUtils.displayHost(url) },
                        url = url,
                        folder = folder,
                        secretOnly = secret,
                        position = pos
                    )
                )
                count++
            }
        }
        if (count == 0) {
            snack("Kayıt edilecek geçerli yer imi yok")
            _bookmarkTransferStatus.value = "Kayıt edilecek geçerli yer imi yok"
            return
        }
        snack("$count yer imi içe aktarıldı")
        _bookmarkTransferStatus.value = "$count yer imi içe aktarıldı"
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            db.history().clearNormal()
            // WebView otomatik doldurma kayıtları (arama alanındaki eski aramalar) da silinsin
            BrowsingDataCleaner.clearSavedFormData(getApplication())
            // O17: "Geri" hâlâ eski sayfalara gidiyordu — havuz da temizlensin
            notifyWebHistoryCleared()
            snack("Geçmiş temizlendi")
        }
    }

    /** Tek geçmiş kaydını onay sormadan sil (Geçmiş sayfasındaki X). */
    fun deleteHistoryItem(item: HistoryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.history().deleteByIds(listOf(item.id))
        }
    }

    /** Adres çubuğu önerisindeki X: bu adresin tüm geçmiş kayıtlarını onay sormadan sil. */
    fun deleteHistorySuggestion(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            db.history().deleteByUrl(url)
        }
    }

    /** O23: Yalnız görünen (filtreli/aramalı) kayıtları sil — tüm geçmiş değil. */
    fun clearHistoryItems(items: List<HistoryEntity>) {
        val ids = items.map { it.id }
        if (ids.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            ids.chunked(400).forEach { db.history().deleteByIds(it) }
            snack("${ids.size} kayıt silindi")
        }
    }

    fun deleteHistoryYear(year: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val (from, to) = yearRangeMs(year)
            db.history().deleteRange(from, to)
            snack("$year yılı geçmişi silindi")
        }
    }

    fun deleteHistoryMonth(year: Int, month: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val (from, to) = monthRangeMs(year, month)
            db.history().deleteRange(from, to)
            snack("Ay geçmişi silindi")
        }
    }

    fun deleteHistoryDay(year: Int, month: Int, day: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val (from, to) = dayRangeMs(year, month, day)
            db.history().deleteRange(from, to)
            snack("Gün geçmişi silindi")
        }
    }

    private fun yearRangeMs(year: Int): Pair<Long, Long> {
        val c = java.util.Calendar.getInstance()
        c.clear()
        c.set(year, 0, 1, 0, 0, 0)
        val from = c.timeInMillis
        c.set(year + 1, 0, 1, 0, 0, 0)
        return from to (c.timeInMillis - 1)
    }

    private fun monthRangeMs(year: Int, month: Int): Pair<Long, Long> {
        val c = java.util.Calendar.getInstance()
        c.clear()
        c.set(year, month, 1, 0, 0, 0)
        val from = c.timeInMillis
        c.add(java.util.Calendar.MONTH, 1)
        return from to (c.timeInMillis - 1)
    }

    private fun dayRangeMs(year: Int, month: Int, day: Int): Pair<Long, Long> {
        val c = java.util.Calendar.getInstance()
        c.clear()
        c.set(year, month, day, 0, 0, 0)
        val from = c.timeInMillis
        c.add(java.util.Calendar.DAY_OF_MONTH, 1)
        return from to (c.timeInMillis - 1)
    }

    fun openHistoryItem(item: HistoryEntity) = loadUrl(item.url)
    fun openBookmark(item: BookmarkEntity) = loadUrl(item.url)
    fun openQuickAccess(item: QuickAccessEntity) = loadUrl(item.url)

    fun pinQuickAccess(item: QuickAccessEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val list = db.quickAccess().listAll().toMutableList()
            val current = list.find { it.id == item.id } ?: item
            list.removeAll { it.id == item.id }
            val updated = current.copy(pinned = !current.pinned)
            if (updated.pinned) list.add(0, updated) else list.add(updated)
            list.forEachIndexed { index, entry ->
                db.quickAccess().update(entry.copy(position = index))
            }
        }
    }

    fun setTheme(mode: ThemeMode) = themeRepo.setThemeMode(mode)
    fun setSearchEngine(engine: SearchEngine) = prefs.setSearchEngine(engine)
    fun setToolbar(pos: ToolbarPosition) = prefs.setToolbarPosition(pos)

    fun toggleDesktop() {
        val next = !prefs.desktopMode.value
        prefs.setDesktopMode(next)
        patchActive { it.copy(desktopMode = next) }
        // O4: webReloadToken tek başına sayfayı yenilemiyordu (yalnız UA değişiyor,
        // sayfa duruyordu) — mevcut adresi yeniden yükleyerek UA değişimi yansır.
        val current = activeTab()?.url?.takeIf { UrlUtils.isHttp(it) }
        _ui.update {
            it.copy(
                webReloadToken = System.currentTimeMillis(),
                pendingLoadUrl = current ?: it.pendingLoadUrl
            )
        }
        snack(if (next) "Masaüstü site" else "Mobil site")
    }

    fun enableReaderMode() {
        // O3: boş sekmede bekleyen script bir sonraki sayfaya sıçramasın
        if (activeTab()?.url?.let { UrlUtils.isHttp(it) } != true) {
            snack("Önce bir web sayfası açın")
            return
        }
        _ui.update { it.copy(pendingJs = ReaderModeScript.EXTRACT) }
    }

    fun applyReaderExtract(json: String) {
        viewModelScope.launch {
            val obj = runCatching { JSONObject(json) }.getOrNull() ?: return@launch
            val title = obj.optString("title")
            val text = obj.optString("text")
            val html = ReaderModeScript.wrapHtml(title, text)
            val dataUrl = "data:text/html;charset=utf-8," + Uri.encode(html)
            _ui.update { it.copy(pageTextCache = text, pendingLoadUrl = dataUrl) }
            patchActive { it.copy(readerMode = true, title = title) }
        }
    }

    fun findInPage(query: String) {
        _ui.update {
            it.copy(
                findQuery = query,
                pendingFind = query,
                findBarVisible = true,
                sheet = BrowserSheet.None,
                sheetStack = emptyList()
            )
        }
    }

    fun openFindBar() {
        _ui.update { it.copy(findBarVisible = true, sheet = BrowserSheet.None, sheetStack = emptyList()) }
    }

    fun closeFindBar() {
        _ui.update {
            it.copy(
                findBarVisible = false,
                findQuery = "",
                pendingFindNav = "clear",
                pendingFindNavToken = pendingCmdSeq.incrementAndGet()
            )
        }
    }

    fun findNext() = _ui.update {
        it.copy(pendingFindNav = "next", pendingFindNavToken = pendingCmdSeq.incrementAndGet())
    }
    fun findPrevious() = _ui.update {
        it.copy(pendingFindNav = "prev", pendingFindNavToken = pendingCmdSeq.incrementAndGet())
    }
    fun consumePendingFindNav() = _ui.update { it.copy(pendingFindNav = null) }

    fun showLinkContext(url: String, isImage: Boolean = false) {
        if (url.isBlank()) return
        _ui.update { it.copy(linkContext = LinkContext(url = url, isImage = isImage)) }
    }

    fun dismissLinkContext() = _ui.update { it.copy(linkContext = null) }

    fun copyText(text: String, label: String = "Bağlantı kopyalandı") {
        if (text.isBlank()) return
        val cm = getApplication<Application>()
            .getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("makay", text))
        snack(label)
    }

    fun copyCurrentLink() {
        val url = activeTab()?.url.orEmpty()
        if (url.isBlank()) {
            snack("Kopyalanacak adres yok")
            return
        }
        copyText(url)
    }

    fun selectAdjacentTab(delta: Int) {
        val tabs = _ui.value.tabs
        if (tabs.size < 2) return
        val idx = tabs.indexOfFirst { it.id == _ui.value.activeTabId }.takeIf { it >= 0 } ?: 0
        val next = (idx + delta).floorMod(tabs.size)
        selectTab(tabs[next].id)
    }

    private fun Int.floorMod(m: Int): Int = ((this % m) + m) % m

    fun focusOmnibox() {
        _ui.update { it.copy(focusOmniboxToken = System.currentTimeMillis(), sheet = BrowserSheet.None, sheetStack = emptyList()) }
    }

    fun sharePage(): Intent? {
        val tab = activeTab() ?: return null
        if (tab.url.isBlank()) return null
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "${tab.title}\n${tab.url}")
        }
    }

    fun shareUrl(url: String): Intent? {
        if (url.isBlank()) return null
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
    }

    fun translatePage() {
        val tab = activeTab() ?: return
        if (!UrlUtils.isHttp(tab.url)) return
        loadUrl(UrlUtils.translateUrl(tab.url))
    }

    fun speakPage() {
        val text = _ui.value.pageTextCache.ifBlank { activeTab()?.title.orEmpty() }
        if (text.isBlank()) {
            snack("Önce okuyucu modu veya sayfa metni gerekli")
            return
        }
        if (tts == null) {
            tts = TextToSpeech(getApplication()) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale("tr", "TR")
                    tts?.speak(text.take(3500), TextToSpeech.QUEUE_FLUSH, null, "makay")
                }
            }
        } else {
            tts?.speak(text.take(3500), TextToSpeech.QUEUE_FLUSH, null, "makay")
        }
    }

    fun askAssist(question: String) {
        if (activeTab()?.url?.let { UrlUtils.isHttp(it) } != true) {
            snack("Önce bir web sayfası açın")
            return
        }
        val cached = _ui.value.pageTextCache
        if (cached.isNotBlank()) {
            _ui.update { it.copy(assistAnswer = BrowsingAssist.answer(question, cached), sheet = BrowserSheet.Assist) }
            return
        }
        pendingAssistQuestion = question
        pendingAssistSummaryLength = 0
        awaitingAssistCapture = true
        _ui.update { it.copy(pendingJs = "JSON.stringify({title:document.title||'',text:document.body?document.body.innerText:''})") }
    }

    fun explainSelectedText() {
        if (activeTab()?.url?.let { UrlUtils.isHttp(it) } != true) {
            snack("Önce bir web sayfasında metin seçin")
            return
        }
        awaitingSelectedText = true
        _ui.update { it.copy(pendingJs = "JSON.stringify({selected:window.getSelection?window.getSelection().toString():'',text:document.body?document.body.innerText:''})") }
    }

    fun summarizePage(maxSentences: Int = 5) {
        if (activeTab()?.url?.let { UrlUtils.isHttp(it) } != true) {
            snack("Önce bir web sayfası açın")
            return
        }
        pendingAssistQuestion = ""
        pendingAssistSummaryLength = maxSentences.coerceIn(1, 8)
        awaitingAssistCapture = true
        _ui.update { it.copy(pendingJs = "JSON.stringify({title:document.title||'',text:document.body?document.body.innerText:''})") }
    }

    fun cachePageText(text: String) = _ui.update { it.copy(pageTextCache = text) }

    @Volatile private var awaitingHtmlSave = false
    @Volatile private var awaitingSelectedText = false
    @Volatile private var awaitingAssistCapture = false
    @Volatile private var pendingAssistQuestion = ""
    @Volatile private var pendingAssistSummaryLength = 0

    /** WebView'den alınan outerHTML ile çevrimdışı kayıt. */
    fun savePageOffline(html: String? = null) {
        val tab = activeTab() ?: return
        if (tab.url.isBlank()) return
        val body = html?.takeIf { it.isNotBlank() && it != "null" }
        if (body != null) {
            viewModelScope.launch(Dispatchers.IO) {
                persistSavedPage(tab.title, tab.url, body, _ui.value.secretMode)
            }
            return
        }
        awaitingHtmlSave = true
        _ui.update {
            it.copy(
                pendingJs = """
                    (function(){
                      try {
                        return document.documentElement
                          ? document.documentElement.outerHTML
                          : (document.body ? document.body.innerHTML : '');
                      } catch(e) { return ''; }
                    })();
                """.trimIndent()
            )
        }
    }

    fun onJsEvalResult(raw: String?) {
        if (awaitingSelectedText) {
            awaitingSelectedText = false
            val payload = runCatching {
                org.json.JSONObject(org.json.JSONArray("[${raw ?: "null"}]").optString(0))
            }.getOrNull()
            val text = payload?.optString("text").orEmpty()
            val selected = payload?.optString("selected").orEmpty()
            val answer = BrowsingAssist.explainSelection(selected, text.ifBlank { _ui.value.pageTextCache })
            _ui.update { it.copy(pageTextCache = text.ifBlank { it.pageTextCache }, assistAnswer = answer, sheet = BrowserSheet.Assist) }
            return
        }
        if (awaitingAssistCapture) {
            awaitingAssistCapture = false
            val payload = runCatching {
                org.json.JSONObject(org.json.JSONArray("[${raw ?: "null"}]").optString(0))
            }.getOrNull()
            val text = payload?.optString("text").orEmpty()
            val title = payload?.optString("title").orEmpty().ifBlank { activeTab()?.title.orEmpty() }
            val answer = if (pendingAssistSummaryLength > 0) {
                BrowsingAssist.summarize(title, text, pendingAssistSummaryLength)
            } else BrowsingAssist.answer(pendingAssistQuestion, text)
            _ui.update { it.copy(pageTextCache = text, assistAnswer = answer, sheet = BrowserSheet.Assist) }
            return
        }
        if (awaitingHtmlSave) {
            // Bayrağı ÖNCE temizle — null sonuçta takılı kalıp sonraki sonucu yutuyordu (O2)
            awaitingHtmlSave = false
            val content = decodeJsString(raw)?.takeIf { it.isNotBlank() && it != "null" }
                ?: return
            val tab = activeTab() ?: return
            viewModelScope.launch(Dispatchers.IO) {
                persistSavedPage(tab.title, tab.url, content, _ui.value.secretMode)
            }
            return
        }
        val cleaned = decodeJsString(raw) ?: return
        if (cleaned.isBlank() || cleaned == "null") return
        when {
            cleaned.startsWith("{") && cleaned.contains("\"src\"") && cleaned.contains("\"ok\"") ->
                handleVideoDetectResult(cleaned)
            cleaned.startsWith("{") && (cleaned.contains("innerText") || cleaned.contains("\"text\"")) ->
                applyReaderExtract(cleaned)
            cleaned.startsWith("{") -> applyReaderExtract(cleaned)
        }
    }

    /**
     * `evaluateJavascript` sonucu JSON-escape edilmiş string'tir; elle replace
     * `\u00e9`/`\t`/`\\` escape'lerini çözmediği için kaydedilen HTML'i bozuyordu (O7).
     * JSONObject üzerinden çözülür; string olmayan sonuçlar olduğu gibi geçer.
     */
    private fun decodeJsString(raw: String?): String? {
        if (raw == null) return null
        val t = raw.trim()
        if (t.isEmpty()) return null
        if (!t.startsWith("\"")) return t
        return runCatching {
            org.json.JSONObject("{\"v\":$t}").optString("v")
        }.getOrDefault(t.removeSurrounding("\""))
    }

    private suspend fun persistSavedPage(
        title: String,
        url: String,
        content: String,
        secret: Boolean
    ) {
        withContext(Dispatchers.IO) {
            val dir = File(getApplication<Application>().filesDir, "saved_pages").also { it.mkdirs() }
            val file = File(dir, "${UUID.randomUUID()}.html")
            val html = if (content.contains("<html", ignoreCase = true) ||
                content.contains("<!doctype", ignoreCase = true)
            ) {
                content
            } else {
                """<!DOCTYPE html><html><head><meta charset="utf-8"><title>${
                    title.replace("<", "&lt;")
                }</title><base href="${url.replace("\"", "&quot;")}"></head><body><pre>${
                    content.replace("<", "&lt;")
                }</pre></body></html>"""
            }
            file.writeText(html)
            db.savedPages().insert(
                SavedPageEntity(
                    title = title.ifBlank { UrlUtils.displayHost(url) },
                    url = url,
                    htmlPath = file.absolutePath,
                    secretOnly = secret
                )
            )
            snack("Sayfa kaydedildi")
        }
    }

    fun createTabGroup(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            db.tabGroups().insert(TabGroupEntity(name = name.ifBlank { "Grup" }))
            snack("Sekme grubu oluşturuldu")
        }
    }

    fun assignActiveToGroup(groupId: Long) {
        patchActive { it.copy(groupId = groupId) }
        snack("Sekme gruba eklendi")
    }

    /**
     * Yerleşik paket-yutan VpnService kullanılmaz.
     * Bağlantı yalnızca resmi WireGuard uygulaması üzerinden.
     */
    fun startVpn() {
        connectWireGuard()
    }

    @Volatile var _pendingVpnConsent: Intent? = null

    fun stopVpn() {
        prefs.setVpnEnabled(false)
        snack("VPN durdurma WireGuard uygulamasından yapılır")
    }

    fun exportBackup() {
        viewModelScope.launch {
            val file = accountRepo.exportLocalBackup()
            snack("Yedek: ${file.name}")
        }
    }

    fun exportHistoryHtml(onReady: (String?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = db.history().observeRecent(0, 5000).first()
            if (current.isEmpty()) {
                snack("Dışa aktarılacak geçmiş yok")
                withContext(Dispatchers.Main) { onReady(null) }
                return@launch
            }
            val html = BookmarkExporter.buildHistoryHtml(current)
            withContext(Dispatchers.Main) { onReady(html) }
        }
    }

    fun exportBackupTo(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = accountRepo.exportLocalBackupJson()
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
                    it.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Dosya oluşturulamadı")
            }.onSuccess { snack("Yedek dosyası oluşturuldu") }
                .onFailure { snack(it.message ?: "Yedek dışa aktarılamadı") }
        }
    }

    fun importBackupFrom(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val json = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: error("Dosya okunamadı")
                accountRepo.importLocalBackupJson(json)
            }.getOrDefault(false)
            snack(if (result) "Yer imleri ve Hızlı Erişim yedeğe eklendi" else "Yedek dosyası okunamadı")
        }
    }

    fun reload() = _ui.update { it.copy(webReloadToken = System.currentTimeMillis(), pendingLoadUrl = activeTab()?.url) }

    fun shouldBlockRequest(url: String, isMainFrame: Boolean = false, pageUrl: String? = null): Boolean =
        adBlock.shouldBlock(
            url, prefs.adBlock.value, prefs.trackingProtection.value, isMainFrame, pageUrl,
            prefs.customAdFilters.value
        )

    fun setCustomAdFilters(filters: Collection<String>) {
        prefs.setCustomAdFilters(filters)
        navReload()
    }

    fun setAdBlocking(enabled: Boolean) {
        if (prefs.adBlock.value == enabled) return
        prefs.setAdBlock(enabled)
        navReload()
    }

    fun setKidsMode(enabled: Boolean) {
        prefs.setKidsMode(enabled)
        navReload()
    }

    fun setTrackingProtection(level: TrackingProtection) {
        if (prefs.trackingProtection.value == level) return
        prefs.setTrackingProtection(level)
        navReload()
    }

    fun activeSiteAdBlockingDisabled(): Boolean {
        val host = runCatching { Uri.parse(activeTab()?.url.orEmpty()).host }.getOrNull().orEmpty()
        return host.isNotBlank() && adBlock.isSiteAllowed(host)
    }

    fun setActiveSiteAdBlockingDisabled(disabled: Boolean) {
        val host = runCatching { Uri.parse(activeTab()?.url.orEmpty()).host }.getOrNull().orEmpty()
        if (host.isBlank()) {
            snack("Geçerli bir web sitesi açık değil")
            return
        }
        adBlock.setSiteAllowed(host, disabled)
        snack(if (disabled) "$host için engelleme kapatıldı" else "$host için engelleme açıldı")
        navReload()
    }

    /** Popup / yeni pencere CTA'ları için: bahis–iddaa reklam adresi mi? */
    fun isGamblingAdUrl(url: String): Boolean =
        prefs.adBlock.value &&
            !activeSiteAdBlockingDisabled() && adBlock.isGamblingAdUrl(url)

    fun reportGamblingAdBlocked() = snack("Bahis / iddaa reklamı engellendi")

    private fun injectPageHelpers() {
        val delayMs = prefs.videoAutoplayDelaySec.value.coerceIn(0, 5) * 1000
        val scripts = buildString {
            if (prefs.trackingProtection.value != TrackingProtection.OFF) append(PrivacyGuardScript.ENABLE)
            append(VideoLazyPlayScript.enable(delayMs, prefs.videoSoundOn.value))
            append(VideoPlaybackScript.ENABLE)
            if (prefs.adBlock.value && !activeSiteAdBlockingDisabled()) {
                append(AdHideScript.withCustomFilters(prefs.customAdFilters.value))
            }
            if (prefs.videoAssistant.value) append(VideoAssistantScript.ENABLE)
            if (prefs.forceDark.value || extensions().any { it.id == "dark" && it.enabled }) {
                append(ForceDarkScript.ENABLE)
            }
        }
        if (scripts.isNotBlank()) {
            // O2: Ayrı slot — kullanıcı isteği (okuyucu/video/asistan) pendingJs'te
            // dururken helpers tarafından ezilmesin.
            _ui.update { it.copy(pendingHelperJs = scripts) }
        }
    }

    private fun patchActive(block: (BrowserTab) -> BrowserTab) {
        _ui.update { state ->
            state.copy(tabs = state.tabs.map { if (it.id == state.activeTabId) block(it) else it })
        }
    }

    private fun snack(msg: String) = _ui.update { it.copy(snackbar = msg) }

    private suspend fun bumpQuickAccess(title: String, url: String) {
        val existing = db.quickAccess().findByUrl(url)
        if (existing != null) {
            db.quickAccess().update(
                existing.copy(
                    title = title,
                    visitCount = existing.visitCount + 1,
                    lastVisit = System.currentTimeMillis()
                )
            )
            } else {
            val pos = db.quickAccess().maxPosition() + 1
            db.quickAccess().upsert(QuickAccessEntity(title = title, url = url, position = pos))
        }
    }

    private suspend fun ensureQuickAccessPositions() {
        val list = db.quickAccess().listAll()
        if (list.isEmpty()) return
        val unique = list.map { it.position }.distinct().size == list.size
        if (unique && list.first().position == 0) return
        list.forEachIndexed { index, item ->
            if (item.position != index) db.quickAccess().update(item.copy(position = index))
        }
    }

    private suspend fun seedQuickAccessIfEmpty() {
        val list = quickAccess.value
        if (list.isNotEmpty()) return
        // Flow may not be ready; check DB
        withContext(Dispatchers.IO) {
            val defaults = listOf(
                "Google" to "https://www.google.com",
                "YouTube" to "https://www.youtube.com",
                "Wikipedia" to "https://tr.wikipedia.org",
                "GitHub" to "https://github.com",
                "Makay" to "https://github.com/makaydestek"
            )
            defaults.forEachIndexed { index, (t, u) ->
                if (db.quickAccess().findByUrl(u) == null) {
                    db.quickAccess().upsert(
                        QuickAccessEntity(title = t, url = u, pinned = true, position = index)
                    )
                }
            }
        }
    }

    override fun onCleared() {
        persistSession()
        tts?.shutdown()
        super.onCleared()
    }

}

internal fun BrowserUiState.pushMenu(next: BrowserSheet): BrowserUiState = when {
    next == sheet -> this
    next == BrowserSheet.None || sheet == BrowserSheet.None -> copy(sheet = next, sheetStack = emptyList())
    else -> copy(sheet = next, sheetStack = sheetStack + sheet)
}

internal fun BrowserUiState.popMenu(): BrowserUiState = copy(
    sheet = sheetStack.lastOrNull() ?: BrowserSheet.None,
    sheetStack = sheetStack.dropLast(1)
)
