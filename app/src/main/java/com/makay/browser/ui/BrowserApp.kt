package com.makay.browser.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import kotlin.math.abs
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.makay.browser.BuildConfig
import com.makay.browser.browser.BrowserSheet
import com.makay.browser.browser.BrowserViewModel
import com.makay.browser.browser.DefaultBrowserHelper
import com.makay.browser.browser.UrlUtils
import com.makay.browser.data.SearchEngine
import com.makay.browser.data.db.BookmarkEntity
import com.makay.browser.data.db.QuickAccessEntity
import com.makay.browser.data.TrackingProtection
import com.makay.browser.ui.theme.MakayPrimary
import com.makay.browser.ui.theme.ThemeMode
import com.makay.browser.update.AppUpdateViewModel
import com.makay.browser.update.findActivity

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BrowserApp(viewModel: BrowserViewModel) {
    val ui by viewModel.ui.collectAsState()
    val tab = ui.tabs.firstOrNull { it.id == ui.activeTabId } ?: ui.tabs.first()
    val jsEnabled by viewModel.prefs.javascript.collectAsState()
    val blockPopups by viewModel.prefs.blockPopups.collectAsState()
    val desktop by viewModel.prefs.desktopMode.collectAsState()
    val quickAccess by viewModel.quickAccess.collectAsState()
    val normalBookmarks by viewModel.bookmarks.collectAsState()
    val secretBookmarks by viewModel.secretBookmarks.collectAsState()
    val bookmarks = if (ui.secretMode) secretBookmarks else normalBookmarks
    val history by viewModel.history.collectAsState()
    val menuOrder by viewModel.prefs.menuOrder.collectAsState()
    val quickAccessHome by viewModel.prefs.quickAccessHome.collectAsState()
    val showBookmarkBar by viewModel.prefs.bookmarkBar.collectAsState()
    val downloads by viewModel.downloads.collectAsState()
    val themeMode by viewModel.themeRepo.themeMode.collectAsState()
    val trackingProtection by viewModel.prefs.trackingProtection.collectAsState()
    val safeBrowsing by viewModel.prefs.safeBrowsing.collectAsState()
    val vpnEnabled by viewModel.prefs.vpnEnabled.collectAsState()
    val accountEmail by viewModel.prefs.accountEmail.collectAsState()
    val searchEngine by viewModel.prefs.searchEngine.collectAsState()
    val homePage by viewModel.prefs.homePage.collectAsState()
    val videoAssist by viewModel.prefs.videoAssistant.collectAsState()
    val forceDark by viewModel.prefs.forceDark.collectAsState()
    val dataSaver by viewModel.prefs.dataSaver.collectAsState()
    val textZoom by viewModel.prefs.textZoom.collectAsState()
    val tabGroups by viewModel.tabGroups.collectAsState()
    val secretStay by viewModel.prefs.secretStay.collectAsState()
    val isBookmarked = bookmarks.any { it.url.equals(tab.url, ignoreCase = true) }
    val omniboxFocus = remember { FocusRequester() }
    var historyQuery by remember { mutableStateOf("") }

    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val activity = context.findActivity() as? FragmentActivity
    val updateVm: AppUpdateViewModel? = if (activity != null) {
        viewModel(viewModelStoreOwner = activity, factory = AppUpdateViewModel.Factory(app))
    } else null
    val updateState = updateVm?.state?.collectAsState()?.value
    val unsafeUrl by viewModel.unsafePrompt.collectAsState()
    val sslUrl by viewModel.sslPrompt.collectAsState()
    val isDefault by viewModel.isDefaultBrowser.collectAsState()
    var webRef by remember { mutableStateOf<WebView?>(null) }
    var secretPin by remember { mutableStateOf("") }
    var showSecretPin by remember { mutableStateOf(false) }
    var setSecretPinMode by remember { mutableStateOf(false) }
    var findText by remember { mutableStateOf("") }
    var assistQ by remember { mutableStateOf("") }
    var groupName by remember { mutableStateOf("") }
    var accountInput by remember { mutableStateOf(accountEmail) }
    var clearCookies by remember { mutableStateOf(true) }
    var clearCache by remember { mutableStateOf(true) }
    var clearHistory by remember { mutableStateOf(false) }
    var clearDownloads by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { viewModel.refreshDefaultBrowserFlag() }

    val qrLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val value = result.data?.getStringExtra(QrScanActivity.EXTRA_QR)
        if (!value.isNullOrBlank()) viewModel.submitAddress(value)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDefaultBrowserFlag()
                viewModel.persistSession()
            }
            if (event == Lifecycle.Event.ON_PAUSE) viewModel.persistSession()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    fun unlockSecretWithBiometric() {
        val act = activity ?: run {
            showSecretPin = true
            return
        }
        val can = BiometricManager.from(context)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        if (can != BiometricManager.BIOMETRIC_SUCCESS) {
            showSecretPin = true
            return
        }
        val prompt = BiometricPrompt(
            act,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.toggleSecretMode(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    showSecretPin = true
                }
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Gizli mod")
                .setSubtitle("Kimlik doğrulama")
                .setNegativeButtonText("PIN kullan")
                .build()
        )
    }

    LaunchedEffect(ui.snackbar) {
        ui.snackbar?.let {
            snackbar.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(ui.sheet) {
        if (ui.sheet == BrowserSheet.Downloads) viewModel.refreshDownloadStatuses()
    }

    LaunchedEffect(ui.focusOmniboxToken) {
        if (ui.focusOmniboxToken != 0L) {
            runCatching { omniboxFocus.requestFocus() }
        }
    }

    fun handleBackLikeSamsung() {
        when {
            ui.sheet != BrowserSheet.None -> viewModel.closeSheet()
            ui.findBarVisible -> viewModel.closeFindBar()
            webRef?.canGoBack() == true || tab.canGoBack -> viewModel.navBack()
            else -> (context as? android.app.Activity)?.moveTaskToBack(true)
        }
    }

    BackHandler { handleBackLikeSamsung() }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(Modifier.fillMaxSize()) {
            // Samsung Internet: üst adres çubuğu
            TopAddressBar(
                pageUrl = tab.url,
                uiAddress = ui.addressText,
                secret = ui.secretMode,
                loading = tab.isLoading,
                progress = tab.progress,
                isSecure = tab.url.startsWith("https://", true),
                isBookmarked = isBookmarked,
                adsBlocked = ui.adsBlocked,
                trackersBlocked = ui.trackersBlocked,
                focusRequester = omniboxFocus,
                onAddress = viewModel::updateAddress,
                onSubmit = viewModel::submitAddress,
                onReload = viewModel::navReload,
                onToggleBookmark = viewModel::toggleBookmark,
                onOpenPrivacy = { viewModel.openSheet(BrowserSheet.Privacy) },
                onOpenSiteInfo = { viewModel.openSheet(BrowserSheet.SiteInfo) }
            )

            if (showBookmarkBar && bookmarks.isNotEmpty()) {
                BookmarkStrip(bookmarks) { viewModel.openBookmark(it) }
            }

            if (ui.findBarVisible) {
                FindBar(
                    query = findText.ifBlank { ui.findQuery },
                    onQuery = {
                        findText = it
                        viewModel.findInPage(it)
                    },
                    onNext = viewModel::findNext,
                    onPrev = viewModel::findPrevious,
                    onClose = {
                        findText = ""
                        viewModel.closeFindBar()
                    }
                )
            }

            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                // Samsung: sol/sağ kenardan çek-bırak = Geri (geçmiş yoksa uygulamayı arka plana al)
                val edgePx = with(LocalDensity.current) { 28.dp.toPx() }
                var edgeDrag by remember { mutableFloatStateOf(0f) }
                var fromLeft by remember { mutableStateOf(false) }
                var fromRight by remember { mutableStateOf(false) }
                val contentWidth = constraints.maxWidth.toFloat()

                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(contentWidth, tab.canGoBack, ui.sheet, ui.findBarVisible) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    fromLeft = offset.x <= edgePx
                                    fromRight = offset.x >= contentWidth - edgePx
                                    edgeDrag = 0f
                                },
                                onHorizontalDrag = { _, amount ->
                                    if (fromLeft || fromRight) edgeDrag += amount
                                },
                                onDragEnd = {
                                    val enough = abs(edgeDrag) > 72f
                                    val backGesture =
                                        (fromLeft && edgeDrag > 72f) ||
                                            (fromRight && edgeDrag < -72f) ||
                                            ((fromLeft || fromRight) && enough)
                                    if (backGesture) handleBackLikeSamsung()
                                    fromLeft = false
                                    fromRight = false
                                    edgeDrag = 0f
                                },
                                onDragCancel = {
                                    fromLeft = false
                                    fromRight = false
                                    edgeDrag = 0f
                                }
                            )
                        }
                ) {
                    if (tab.url.isBlank()) {
                        QuickAccessHome(
                            items = quickAccess,
                            secret = ui.secretMode,
                            ads = ui.adsBlocked,
                            trackers = ui.trackersBlocked,
                            onOpen = viewModel::openQuickAccess,
                            onSearch = viewModel::submitAddress,
                            onPin = viewModel::pinQuickAccess,
                            onDelete = viewModel::deleteQuickAccess,
                            onAdd = viewModel::addQuickAccess,
                            onUpdate = viewModel::updateQuickAccess,
                            onMove = viewModel::moveQuickAccess
                        )
                    } else {
                        PullToRefreshBox(
                            isRefreshing = tab.isLoading,
                            onRefresh = viewModel::navReload,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            BrowserWebView(
                                modifier = Modifier.fillMaxSize(),
                                viewModel = viewModel,
                                tabId = tab.id,
                                url = tab.url,
                                desktopMode = desktop || tab.desktopMode,
                                javascriptEnabled = jsEnabled,
                                blockPopups = blockPopups,
                                reloadToken = ui.webReloadToken,
                                pendingLoadUrl = ui.pendingLoadUrl,
                                pendingJs = ui.pendingJs,
                                pendingFind = ui.pendingFind,
                                pendingFindNav = ui.pendingFindNav,
                                pendingNav = ui.pendingNav,
                                pendingScroll = ui.pendingScroll,
                                textZoom = textZoom,
                                onConsumeLoad = viewModel::consumePendingLoad,
                                onConsumeJs = viewModel::consumePendingJs,
                                onConsumeFind = viewModel::consumePendingFind,
                                onConsumeFindNav = viewModel::consumePendingFindNav,
                                onConsumeNav = viewModel::consumePendingNav,
                                onConsumeScroll = viewModel::consumePendingScroll,
                                onWebViewReady = { webRef = it }
                            )
                        }
                    }
                }

                // Samsung: kaydırırken üste/alta git
                if (tab.url.isNotBlank() && ui.scrollY > 360) {
                    Column(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmallFloatingActionButton(
                            onClick = viewModel::scrollToTop,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MakayPrimary
                        ) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Yukarı")
                        }
                        SmallFloatingActionButton(
                            onClick = viewModel::scrollToBottom,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MakayPrimary
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Aşağı")
                        }
                    }
                }

                SnackbarHost(
                    hostState = snackbar,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
                )
            }

            // Samsung Internet: alt gezinme çubuğu
            BottomNavBar(
                secret = ui.secretMode,
                tabCount = ui.tabs.size,
                canBack = tab.canGoBack,
                canForward = tab.canGoForward,
                onBack = viewModel::navBack,
                onForward = viewModel::navForward,
                onHome = viewModel::goHome,
                onHomeLong = viewModel::focusOmnibox,
                onBookmarks = { viewModel.openSheet(BrowserSheet.Bookmarks) },
                onTabs = { viewModel.openSheet(BrowserSheet.Tabs) },
                onTabsLong = { viewModel.newHomeTab() },
                onMenu = { viewModel.openSheet(BrowserSheet.Menu) },
                onMenuLong = { viewModel.openSheet(BrowserSheet.Settings) },
                onSwipeTabs = viewModel::selectAdjacentTab
            )
        }

        if (ui.sheet != BrowserSheet.None) {
            ModalBottomSheet(
                onDismissRequest = viewModel::closeSheet,
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                when (ui.sheet) {
                    BrowserSheet.Tabs -> TabsSheet(viewModel, ui.tabs, ui.activeTabId, ui.secretMode)
                    BrowserSheet.Menu -> MenuSheet(
                        tools = orderedMenu(menuOrder),
                        onCustomize = { viewModel.openSheet(BrowserSheet.MenuCustomize) }
                    ) {
                        when (it) {
                            "bookmarks" -> viewModel.openSheet(BrowserSheet.Bookmarks)
                            "history" -> viewModel.openSheet(BrowserSheet.History)
                            "downloads" -> viewModel.openSheet(BrowserSheet.Downloads)
                            "extensions" -> viewModel.openSheet(BrowserSheet.Extensions)
                            "settings" -> viewModel.openSheet(BrowserSheet.Settings)
                            "assist" -> viewModel.openSheet(BrowserSheet.Assist)
                            "find" -> {
                                findText = ui.findQuery
                                viewModel.openFindBar()
                            }
                            "saved" -> viewModel.openSheet(BrowserSheet.SavedPages)
                            "groups" -> viewModel.openSheet(BrowserSheet.TabGroups)
                            "account" -> viewModel.openSheet(BrowserSheet.Account)
                            "privacy" -> viewModel.openSheet(BrowserSheet.Privacy)
                            "share" -> viewModel.sharePage()?.let { i -> context.startActivity(Intent.createChooser(i, "Paylaş")) }
                            "copy" -> viewModel.copyCurrentLink()
                            "quick" -> viewModel.addQuickAccessCurrent()
                            "bookmark" -> viewModel.toggleBookmark()
                            "reader" -> viewModel.enableReaderMode()
                            "translate" -> viewModel.translatePage()
                            "desktop" -> viewModel.toggleDesktop()
                            "secret" -> {
                                if (ui.secretMode) viewModel.toggleSecretMode(false)
                                else if (viewModel.prefs.hasSecretPassword()) unlockSecretWithBiometric()
                                else {
                                    setSecretPinMode = true
                                    showSecretPin = true
                                }
                            }
                            "speak" -> viewModel.speakPage()
                            "save" -> viewModel.savePageOffline()
                            "qr" -> qrLauncher.launch(Intent(context, QrScanActivity::class.java))
                            "video" -> viewModel.openVideoPip()
                            "passwords" -> viewModel.openSheet(BrowserSheet.Passwords)
                            "vpn" -> viewModel.openSheet(BrowserSheet.Vpn)
                            "privacy_policy" -> viewModel.openSheet(BrowserSheet.PrivacyPolicy)
                        }
                    }
                    BrowserSheet.Bookmarks -> BookmarksSheet(viewModel, bookmarks)
                    BrowserSheet.BookmarkTransfer -> BookmarkTransferSheet(viewModel)
                    BrowserSheet.History -> Column(Modifier.padding(16.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Geçmiş", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            TextButton(onClick = viewModel::clearHistory) { Text("Temizle") }
                        }
                        OutlinedTextField(
                            value = historyQuery,
                            onValueChange = {
                                historyQuery = it
                                viewModel.setHistoryQuery(it)
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            singleLine = true,
                            placeholder = { Text("Geçmişte ara") },
                            leadingIcon = { Icon(Icons.Default.Search, null) }
                        )
                        if (history.isEmpty()) {
                            Text(
                                if (historyQuery.isBlank()) "Geçmiş boş" else "Sonuç yok",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LazyColumn {
                            items(history, key = { it.id }) { h ->
                                ListRow(h.title, h.url) { viewModel.openHistoryItem(h) }
                            }
                        }
                    }
                    BrowserSheet.Downloads -> Column(Modifier.padding(16.dp)) {
                        Text("İndirmeler", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        if (downloads.isEmpty()) {
                            Text("Henüz indirme yok", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        LazyColumn {
                            items(downloads, key = { it.id }) { d ->
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f).clickable { viewModel.openDownload(d) }) {
                                        Text(d.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                        Text(
                                            d.status.substringBefore(':').replaceFirstChar { it.uppercase() },
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = {
                                        val send = viewModel.shareDownload(d)
                                        if (send != null) {
                                            context.startActivity(Intent.createChooser(send, "Paylaş"))
                                        } else {
                                            viewModel.snackMessage("Dosya henüz paylaşılamıyor")
                                        }
                                    }) {
                                        Icon(Icons.Default.Share, contentDescription = "Paylaş")
                                    }
                                    TextButton(onClick = { viewModel.cancelDownload(d) }) { Text("İptal") }
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                    BrowserSheet.SiteInfo -> Column(Modifier.padding(16.dp)) {
                        Text("Site bilgisi", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Spacer(Modifier.height(12.dp))
                        Text(UrlUtils.displayHost(tab.url).ifBlank { "—" }, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                        Text(tab.url, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (tab.url.startsWith("https://", true)) "Bağlantı güvenli (HTTPS)"
                            else if (tab.url.startsWith("http://", true)) "Bağlantı şifresiz (HTTP)"
                            else "Yerel / özel sayfa",
                            color = if (tab.url.startsWith("https://", true)) MakayPrimary else MaterialTheme.colorScheme.error
                        )
                        ui.siteCertificate?.let { cert ->
                            Spacer(Modifier.height(12.dp))
                            Text("Sertifika", fontWeight = FontWeight.SemiBold)
                            Text("Konu: ${cert.subject}", fontSize = 13.sp)
                            Text("Veren: ${cert.issuer}", fontSize = 13.sp)
                            Text("Geçerlilik: ${cert.validFrom} – ${cert.validUntil}", fontSize = 13.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("${ui.adsBlocked} reklam · ${ui.trackersBlocked} izleyici engellendi", fontSize = 13.sp)
                        Spacer(Modifier.height(16.dp))
                        TextButton(onClick = { viewModel.openSheet(BrowserSheet.Privacy) }) { Text("Gizlilik panosu") }
                        TextButton(onClick = {
                            viewModel.copyCurrentLink()
                            viewModel.closeSheet()
                        }) { Text("Adresi kopyala") }
                        TextButton(onClick = {
                            viewModel.addQuickAccessCurrent()
                            viewModel.closeSheet()
                        }) { Text("Hızlı erişime ekle") }
                    }
                    BrowserSheet.Settings -> SettingsSheet(
                        themeMode = themeMode,
                        searchEngine = searchEngine,
                        homePage = homePage,
                        quickAccessHome = quickAccessHome,
                        bookmarkBar = showBookmarkBar,
                        trackingProtection = trackingProtection,
                        safeBrowsing = safeBrowsing,
                        videoAssist = videoAssist,
                        forceDark = forceDark,
                        dataSaver = dataSaver,
                        textZoom = textZoom,
                        blockPopups = blockPopups,
                        vpnEnabled = vpnEnabled,
                        accountEmail = accountEmail,
                        updateChecking = updateState?.checking == true,
                        updateDownloading = updateState?.downloading == true,
                        updateMessage = updateState?.statusMessage ?: updateState?.error,
                        updateError = updateState?.error != null,
                        isDefaultBrowser = isDefault,
                        onTheme = viewModel::setTheme,
                        onEngine = viewModel::setSearchEngine,
                        onHomePage = viewModel::setHomePage,
                        onGoHome = {
                            viewModel.goHome()
                            viewModel.closeSheet()
                        },
                        onQuickAccessHome = { viewModel.prefs.setQuickAccessHome(it) },
                        onBookmarkBar = { viewModel.prefs.setBookmarkBar(it) },
                        onEditMenu = { viewModel.openSheet(BrowserSheet.MenuCustomize) },
                        onTracking = { viewModel.prefs.setTrackingProtection(it) },
                        onSafe = { viewModel.prefs.setSafeBrowsing(it) },
                        onVideo = { viewModel.prefs.setVideoAssistant(it) },
                        onDark = { viewModel.prefs.setForceDark(it) },
                        onData = { viewModel.prefs.setDataSaver(it) },
                        onTextZoom = { viewModel.prefs.setTextZoom(it) },
                        onBlockPopups = { viewModel.prefs.setBlockPopups(it) },
                        onOpenAccount = { viewModel.openSheet(BrowserSheet.Account) },
                        onOpenExt = { viewModel.openSheet(BrowserSheet.Extensions) },
                        onOpenPrivacy = { viewModel.openSheet(BrowserSheet.Privacy) },
                        onCheckUpdate = { updateVm?.checkManual() },
                        onOpenGithub = {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.UPDATE_GITHUB_URL))
                            )
                        },
                        onOpenReleases = {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.UPDATE_RELEASES_URL))
                            )
                        },
                        onSetDefaultBrowser = {
                            DefaultBrowserHelper.requestDefaultBrowser(context, roleLauncher)
                            viewModel.refreshDefaultBrowserFlag()
                        },
                        onClearData = { showClearDialog = true },
                        onSetSecretPin = {
                            setSecretPinMode = true
                            showSecretPin = true
                        },
                        onScanQr = { qrLauncher.launch(Intent(context, QrScanActivity::class.java)) },
                        onOpenPasswords = { viewModel.openSheet(BrowserSheet.Passwords) },
                        onOpenVpn = { viewModel.openSheet(BrowserSheet.Vpn) },
                        onOpenPrivacyPolicy = { viewModel.openSheet(BrowserSheet.PrivacyPolicy) },
                        onOpenVideoPip = { viewModel.openVideoPip() }
                    )
                    BrowserSheet.MenuCustomize -> MenuCustomizeSheet(menuOrder) {
                        viewModel.prefs.setMenuOrder(it)
                    }
                    BrowserSheet.Extensions -> ExtensionsSheet(viewModel)
                    BrowserSheet.Assist -> Column(Modifier.padding(16.dp)) {
                        Text("Makay Asistan", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = assistQ,
                            onValueChange = { assistQ = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Sor veya «özetle»") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { viewModel.askAssist(assistQ) })
                        )
                        Row {
                            TextButton(onClick = { viewModel.summarizePage() }) { Text("Özetle") }
                            TextButton(onClick = { viewModel.askAssist(assistQ.ifBlank { "anahtar kelimeler" }) }) { Text("Anahtar") }
                            TextButton(onClick = viewModel::speakPage) { Text("Sesli oku") }
                        }
                        Text(ui.assistAnswer.ifBlank { "Sayfa bağlamında soru sorun." }, Modifier.padding(top = 8.dp))
                    }
                    BrowserSheet.Find -> Column(Modifier.padding(16.dp)) {
                        Text("Sayfada ara", fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = findText,
                            onValueChange = { findText = it },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardActions = KeyboardActions(onSearch = { viewModel.findInPage(findText) }),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
                        )
                        TextButton(onClick = { viewModel.findInPage(findText) }) { Text("Bul") }
                    }
                    BrowserSheet.QrInfo -> Column(Modifier.padding(16.dp)) {
                        Text("QR Kod", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text("Kamerayı QR koda doğrultun; bağlantı otomatik açılır.")
                        Button(onClick = {
                            qrLauncher.launch(Intent(context, QrScanActivity::class.java))
                        }, modifier = Modifier.fillMaxWidth()) { Text("QR tara") }
                    }
                    BrowserSheet.Passwords -> PasswordsSheet(viewModel)
                    BrowserSheet.Vpn -> VpnSheet(viewModel)
                    BrowserSheet.PrivacyPolicy -> Column(Modifier.padding(16.dp)) {
                        Text("Gizlilik politikası", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(viewModel.privacyPolicyText(), fontSize = 13.sp)
                    }
                    BrowserSheet.SavedPages -> {
                        val pages by viewModel.savedPages.collectAsState()
                        ListSheet("Kayıtlı sayfalar", pages.map { it.title to it.url }) {
                            viewModel.loadUrl(pages[it].url)
                        }
                    }
                    BrowserSheet.TabGroups -> Column(Modifier.padding(16.dp)) {
                        Text("Sekme grupları", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        OutlinedTextField(value = groupName, onValueChange = { groupName = it }, label = { Text("Yeni grup") })
                        TextButton(onClick = { viewModel.createTabGroup(groupName); groupName = "" }) { Text("Oluştur") }
                        tabGroups.forEach { g ->
                            ListRow(g.name, "ID ${g.id}") { viewModel.assignActiveToGroup(g.id) }
                        }
                    }
                    BrowserSheet.Account -> Column(Modifier.padding(16.dp)) {
                        Text("Makay Hesap", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text("Ekosistem senkronu (yer imleri / Quick Access yedek).")
                        OutlinedTextField(
                            value = accountInput,
                            onValueChange = { accountInput = it },
                            label = { Text("E-posta") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row {
                            TextButton(onClick = { viewModel.signIn(accountInput) }) { Text("Giriş") }
                            TextButton(onClick = viewModel::signOut) { Text("Çıkış") }
                            TextButton(onClick = viewModel::exportBackup) { Text("Yedekle") }
                        }
                        if (accountEmail.isNotBlank()) Text("Bağlı: $accountEmail")
                    }
                    BrowserSheet.Privacy -> Column(Modifier.padding(16.dp)) {
                        Text("Gizlilik panosu", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text("Engellenen reklam: ${ui.adsBlocked}")
                        Text("Engellenen izleyici: ${ui.trackersBlocked}")
                        Spacer(Modifier.height(8.dp))
                        TrackingLevelPicker(trackingProtection) { viewModel.prefs.setTrackingProtection(it) }
                        SwitchRow("Korumalı tarama", safeBrowsing) { viewModel.prefs.setSafeBrowsing(it) }
                        SwitchRow("Gizli modda kal", secretStay) {
                            viewModel.prefs.setSecretStay(it)
                        }
                    }
                    else -> {}
                }
                Spacer(Modifier.height(32.dp))
            }
        }

        if (showSecretPin) {
            AlertDialog(
                onDismissRequest = {
                    showSecretPin = false
                    setSecretPinMode = false
                    secretPin = ""
                },
                title = { Text(if (setSecretPinMode) "Gizli mod PIN belirle" else "Gizli mod PIN") },
                text = {
                    OutlinedTextField(
                        value = secretPin,
                        onValueChange = { secretPin = it },
                        label = { Text("PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (setSecretPinMode) {
                            if (secretPin.length >= 4) {
                                viewModel.prefs.setSecretPassword(secretPin)
                                viewModel.toggleSecretMode(true)
                                showSecretPin = false
                                setSecretPinMode = false
                                secretPin = ""
                            }
                        } else if (viewModel.prefs.checkSecretPassword(secretPin)) {
                            viewModel.toggleSecretMode(true)
                            showSecretPin = false
                            secretPin = ""
                        }
                    }) { Text(if (setSecretPinMode) "Kaydet ve aç" else "Aç") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showSecretPin = false
                        setSecretPinMode = false
                        secretPin = ""
                    }) { Text("İptal") }
                }
            )
        }

        if (showClearDialog) {
            AlertDialog(
                onDismissRequest = { showClearDialog = false },
                title = { Text("Tarama verilerini temizle") },
                text = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = clearCookies, onCheckedChange = { clearCookies = it })
                            Text("Çerezler")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = clearCache, onCheckedChange = { clearCache = it })
                            Text("Önbellek")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = clearHistory, onCheckedChange = { clearHistory = it })
                            Text("Geçmiş")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = clearDownloads, onCheckedChange = { clearDownloads = it })
                            Text("İndirme kayıtları")
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.clearBrowsingData(clearCookies, clearCache, clearHistory, clearDownloads)
                        showClearDialog = false
                    }) { Text("Temizle") }
                },
                dismissButton = { TextButton(onClick = { showClearDialog = false }) { Text("İptal") } }
            )
        }

        unsafeUrl?.let { bad ->
            AlertDialog(
                onDismissRequest = viewModel::dismissUnsafe,
                title = { Text("Güvensiz site") },
                text = { Text("Bu adres zararlı veya kimlik avı olarak işaretlendi:\n$bad") },
                confirmButton = {
                    TextButton(onClick = { viewModel.proceedUnsafe(bad) }) { Text("Yine de aç") }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissUnsafe) { Text("Engelle") }
                }
            )
        }

        sslUrl?.let { u ->
            AlertDialog(
                onDismissRequest = viewModel::dismissSsl,
                title = { Text("SSL hatası") },
                text = { Text("Sertifika doğrulanamadı. Bağlantı iptal edildi.\n$u") },
                confirmButton = {
                    TextButton(onClick = viewModel::dismissSsl) { Text("Tamam") }
                }
            )
        }

        ui.passwordSave?.let { offer ->
            AlertDialog(
                onDismissRequest = viewModel::dismissPasswordSave,
                title = { Text("Şifre kaydedilsin mi?") },
                text = {
                    Text(
                        "${offer.host}\n${offer.username.ifBlank { "Kullanıcı adı yok" }}\nYalnızca bu cihazda şifreli saklanır."
                    )
                },
                confirmButton = {
                    TextButton(onClick = viewModel::confirmPasswordSave) { Text("Kaydet") }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissPasswordSave) { Text("Hayır") }
                }
            )
        }

        ui.passwordOffer?.let { offer ->
            AlertDialog(
                onDismissRequest = viewModel::dismissPasswordOffer,
                title = { Text("Kayıtlı şifre") },
                text = {
                    Column {
                        Text("Bu site için kayıtlı hesap bulundu. Doldurulsun mu?")
                        Spacer(Modifier.height(8.dp))
                        offer.credentials.forEach { c ->
                            TextButton(
                                onClick = { viewModel.fillPassword(c) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(c.username.ifBlank { c.host }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = viewModel::dismissPasswordOffer) { Text("Hayır") }
                }
            )
        }

        ui.linkContext?.let { ctx ->
            AlertDialog(
                onDismissRequest = viewModel::dismissLinkContext,
                title = { Text(if (ctx.isImage) "Görsel / bağlantı" else "Bağlantı") },
                text = {
                    Text(
                        ctx.url,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 13.sp
                    )
                },
                confirmButton = {},
                dismissButton = {
                    Column {
                        TextButton(onClick = {
                            viewModel.loadUrl(ctx.url)
                            viewModel.dismissLinkContext()
                        }) { Text("Aç") }
                        TextButton(onClick = {
                            viewModel.newTab(ctx.url)
                            viewModel.dismissLinkContext()
                        }) { Text("Yeni sekmede aç") }
                        TextButton(onClick = {
                            viewModel.copyText(ctx.url)
                            viewModel.dismissLinkContext()
                        }) { Text("Bağlantıyı kopyala") }
                        TextButton(onClick = {
                            viewModel.shareUrl(ctx.url)?.let {
                                context.startActivity(Intent.createChooser(it, "Paylaş"))
                            }
                            viewModel.dismissLinkContext()
                        }) { Text("Paylaş") }
                        if (ctx.isImage || ctx.url.contains('.', ignoreCase = true)) {
                            TextButton(onClick = {
                                viewModel.downloadUrl(ctx.url)
                                viewModel.dismissLinkContext()
                            }) { Text("İndir") }
                        }
                        TextButton(onClick = viewModel::dismissLinkContext) { Text("İptal") }
                    }
                }
            )
        }
    }
}

@Composable
private fun FindBar(
    query: String,
    onQuery: (String) -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.weight(1f),
            singleLine = true,
            placeholder = { Text("Sayfada ara") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onQuery(query) })
        )
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Önceki")
        }
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Sonraki")
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = "Kapat")
        }
    }
}

@Composable
private fun TopAddressBar(
    pageUrl: String,
    uiAddress: String,
    secret: Boolean,
    loading: Boolean,
    progress: Int,
    isSecure: Boolean,
    isBookmarked: Boolean,
    adsBlocked: Long,
    trackersBlocked: Long,
    focusRequester: FocusRequester,
    onAddress: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onReload: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenSiteInfo: () -> Unit
) {
    // Samsung: ★ 🔒 google.com  ↻ + koruma rozeti
    var editing by remember { mutableStateOf(false) }
    val displayValue = when {
        editing -> uiAddress
        pageUrl.isBlank() -> uiAddress
        else -> UrlUtils.displayForOmnibox(pageUrl).ifBlank { uiAddress }
    }
    val barBg = if (secret) Color(0xFF2C1A3A) else MaterialTheme.colorScheme.surface
    val accent = if (secret) Color(0xFFBF5AF2) else MakayPrimary

    Column(
        Modifier
            .fillMaxWidth()
            .background(barBg)
    ) {
        if (loading) {
            LinearProgressIndicator(
                progress = { (progress.coerceIn(0, 100)) / 100f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = accent,
                trackColor = Color.Transparent
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            OutlinedTextField(
                value = displayValue,
                onValueChange = {
                    editing = true
                    onAddress(it)
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 46.dp)
                    .focusRequester(focusRequester)
                    .onFocusChanged { focus ->
                        if (focus.isFocused) {
                            if (!editing) {
                                editing = true
                                onAddress(pageUrl.ifBlank { uiAddress })
                            }
                        } else {
                            editing = false
                        }
                    },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                placeholder = {
                    Text(if (secret) "Gizli — ara veya URL" else "Ara veya URL gir")
                },
                leadingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 2.dp)
                    ) {
                        IconButton(
                            onClick = onToggleBookmark,
                            enabled = pageUrl.isNotBlank(),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                if (isBookmarked) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "Yer imi",
                                tint = if (isBookmarked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenSiteInfo,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                when {
                                    secret -> Icons.Default.Shield
                                    isSecure -> Icons.Default.Lock
                                    else -> Icons.Default.Search
                                },
                                contentDescription = "Site bilgisi",
                                tint = if (isSecure) MakayPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (adsBlocked + trackersBlocked > 0 && !editing) {
                            IconButton(onClick = onOpenPrivacy, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    Icons.Default.Shield,
                                    contentDescription = "Gizlilik: ${adsBlocked + trackersBlocked}",
                                    tint = MakayPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(onClick = {
                            if (editing) onAddress("") else onReload()
                        }) {
                            Icon(
                                if (editing) Icons.Default.Close else Icons.Default.Refresh,
                                contentDescription = if (editing) "Temizle" else "Yenile",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(
                    onGo = {
                        onSubmit(if (editing) uiAddress else displayValue)
                        editing = false
                    },
                    onSearch = {
                        onSubmit(if (editing) uiAddress else displayValue)
                        editing = false
                    },
                    onDone = {
                        onSubmit(if (editing) uiAddress else displayValue)
                        editing = false
                    }
                ),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                )
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomNavBar(
    secret: Boolean,
    tabCount: Int,
    canBack: Boolean,
    canForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onHomeLong: () -> Unit,
    onBookmarks: () -> Unit,
    onTabs: () -> Unit,
    onTabsLong: () -> Unit,
    onMenu: () -> Unit,
    onMenuLong: () -> Unit,
    onSwipeTabs: (Int) -> Unit
) {
    // Samsung pratik kısayollar: uzun basma + yatay kaydırma ile sekme geçişi
    val accent = if (secret) Color(0xFFBF5AF2) else MaterialTheme.colorScheme.onSurface
    val barBg = if (secret) Color(0xFF2C1A3A) else MaterialTheme.colorScheme.surface
    var dragAcc by remember { mutableFloatStateOf(0f) }
    Row(
        Modifier
            .fillMaxWidth()
            .background(barBg)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        when {
                            dragAcc > 80f -> onSwipeTabs(-1)
                            dragAcc < -80f -> onSwipeTabs(1)
                        }
                        dragAcc = 0f
                    },
                    onHorizontalDrag = { _, amount -> dragAcc += amount }
                )
            }
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, enabled = canBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Geri",
                tint = if (canBack) accent else accent.copy(alpha = 0.35f)
            )
        }
        IconButton(onClick = onForward, enabled = canForward) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "İleri",
                tint = if (canForward) accent else accent.copy(alpha = 0.35f)
            )
        }
        Box(
            Modifier
                .size(48.dp)
                .combinedClickable(onClick = onHome, onLongClick = onHomeLong),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Home, contentDescription = "Ana sayfa (uzun bas: ara)", tint = accent)
        }
        IconButton(onClick = onBookmarks) {
            Icon(Icons.Default.Bookmarks, contentDescription = "Yer imleri", tint = accent)
        }
        Box(
            Modifier
                .size(48.dp)
                .combinedClickable(onClick = onTabs, onLongClick = onTabsLong),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (tabCount > 99) "99+" else "$tabCount",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
        }
        Box(
            Modifier
                .size(48.dp)
                .combinedClickable(onClick = onMenu, onLongClick = onMenuLong),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.MoreVert, contentDescription = "Menü (uzun bas: ayarlar)", tint = accent)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickAccessHome(
    items: List<com.makay.browser.data.db.QuickAccessEntity>,
    secret: Boolean,
    ads: Long,
    trackers: Long,
    onOpen: (QuickAccessEntity) -> Unit,
    onSearch: (String) -> Unit,
    onPin: (QuickAccessEntity) -> Unit = {},
    onDelete: (QuickAccessEntity) -> Unit = {},
    onAdd: (String, String) -> Unit = { _, _ -> },
    onUpdate: (QuickAccessEntity, String, String) -> Unit = { _, _, _ -> },
    onMove: (QuickAccessEntity, Int) -> Unit = { _, _ -> }
) {
    var q by remember { mutableStateOf("") }
    var actionsFor by remember { mutableStateOf<QuickAccessEntity?>(null) }
    var editor by remember { mutableStateOf<QuickAccessEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var draftTitle by remember { mutableStateOf("") }
    var draftUrl by remember { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(28.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppBrandLogo(size = 40.dp, corner = 10.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    if (secret) "Gizli mod" else "Makay Browser",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    "Adres yazın veya arayın",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = q,
            onValueChange = { q = it },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            placeholder = { Text("Adres veya ara (ör. google.com)") },
            leadingIcon = { Icon(Icons.Default.Language, null, tint = MakayPrimary) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(
                onGo = { if (q.isNotBlank()) onSearch(q) },
                onSearch = { if (q.isNotBlank()) onSearch(q) },
                onDone = { if (q.isNotBlank()) onSearch(q) }
            ),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )
        Spacer(Modifier.height(16.dp))
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            )
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("Gizlilik raporu", fontWeight = FontWeight.SemiBold)
                Text(
                    "$ads reklam · $trackers izleyici engellendi",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Hızlı erişim", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            TextButton(onClick = {
                draftTitle = ""
                draftUrl = ""
                adding = true
            }) { Text("Ekle") }
        }
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(items, key = { it.id }) { item ->
                Column(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = { onOpen(item) },
                            onLongClick = { actionsFor = item }
                        )
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MakayPrimary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            UrlUtils.faviconLetter(item.title, item.url),
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MakayPrimary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (item.pinned) "📌 ${item.title}" else item.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 11.sp
                    )
                }
            }
        }
        Text(
            "Uzun bas: sabitle, sırala, düzenle veya kaldır",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }

    actionsFor?.let { item ->
        AlertDialog(
            onDismissRequest = { actionsFor = null },
            title = { Text(item.title) },
            text = { Text(item.url, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            confirmButton = {},
            dismissButton = {
                Column {
                    TextButton(onClick = { onPin(item); actionsFor = null }) {
                        Text(if (item.pinned) "Sabitlemeyi kaldır" else "Sabitle")
                    }
                    TextButton(onClick = { onMove(item, -1); actionsFor = null }) { Text("Yukarı") }
                    TextButton(onClick = { onMove(item, 1); actionsFor = null }) { Text("Aşağı") }
                    TextButton(onClick = {
                        draftTitle = item.title
                        draftUrl = item.url
                        editor = item
                        actionsFor = null
                    }) { Text("Düzenle") }
                    TextButton(onClick = { onDelete(item); actionsFor = null }) { Text("Kaldır") }
                    TextButton(onClick = { actionsFor = null }) { Text("Kapat") }
                }
            }
        )
    }

    if (adding || editor != null) {
        AlertDialog(
            onDismissRequest = { adding = false; editor = null },
            title = { Text(if (editor != null) "Hızlı erişimi düzenle" else "Hızlı erişim ekle") },
            text = {
                Column {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        label = { Text("Ad") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftUrl,
                        onValueChange = { draftUrl = it },
                        label = { Text("Adres") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val editing = editor
                    if (editing != null) onUpdate(editing, draftTitle, draftUrl)
                    else onAdd(draftTitle, draftUrl)
                    adding = false
                    editor = null
                }) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = { adding = false; editor = null }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun TabsSheet(
    vm: BrowserViewModel,
    tabs: List<com.makay.browser.browser.BrowserTab>,
    activeId: String,
    secret: Boolean
) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (secret) "Gizli sekmeler" else "Sekmeler",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = vm::closeAllTabs) { Text("Tümünü kapat") }
                IconButton(onClick = { vm.newTab() }) {
                    Icon(Icons.Default.Add, contentDescription = "Yeni sekme")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        // Samsung tarzı 2 sütun ızgara
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
        ) {
            items(tabs, key = { it.id }) { t ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clickable { vm.selectTab(t.id) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (t.id == activeId) {
                            MakayPrimary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        }
                    )
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                UrlUtils.faviconLetter(t.title, t.url),
                                fontWeight = FontWeight.Bold,
                                color = MakayPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Kapat",
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { vm.closeTab(t.id) }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            t.title.ifBlank { "Yeni sekme" },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        Text(
                            UrlUtils.displayHost(t.url).ifBlank { "boş sayfa" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = {
            if (secret) vm.toggleSecretMode(false) else {
                // PIN/biyometrik BrowserApp MenuSheet üzerinden; burada doğrudan açmayı dene
                vm.toggleSecretMode(true)
            }
        }) { Text(if (secret) "Gizli modu kapat" else "Gizli moda geç") }
    }
}

@Composable
private fun MenuSheet(
    tools: List<MenuTool>,
    onCustomize: () -> Unit,
    onAction: (String) -> Unit
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Araçlar", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            TextButton(onClick = onCustomize) { Text("Düzenle") }
        }
        Spacer(Modifier.height(12.dp))
        if (tools.isEmpty()) {
            Text("Görünen araç yok. Düzenle ile ekleyin.")
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
        ) {
            items(tools, key = { it.id }) { tool ->
                Column(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onAction(tool.id) }
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(tool.icon, contentDescription = tool.label, tint = MakayPrimary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(tool.label, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Diğer seçenekler Ayarlar içinde",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ListSheet(title: String, rows: List<Pair<String, String>>, onClick: (Int) -> Unit) {
    Column(Modifier.padding(16.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        LazyColumn {
            items(rows.size) { i ->
                ListRow(rows[i].first, rows[i].second) { onClick(i) }
            }
        }
    }
}

@Composable
private fun ListRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
        Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ExtensionsSheet(vm: BrowserViewModel) {
    Column(Modifier.padding(16.dp)) {
        Text("Eklentiler", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text("Makay eklenti uyumu — içerik engelleyici, çeviri, tema.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        vm.extensions().forEach { ext ->
            SwitchRow(ext.name, ext.enabled) { vm.setExtensionEnabled(ext.id, it) }
        }
    }
}

@Composable
private fun PasswordsSheet(vm: BrowserViewModel) {
    val list by vm.passwords.collectAsState()
    var host by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        vm.refreshPasswords()
        val pageHost = UrlUtils.displayHost(vm.activeTab()?.url.orEmpty())
        if (host.isBlank()) host = pageHost
    }
    Column(Modifier.padding(16.dp)) {
        Text("Şifre yöneticisi", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(
            "Yalnızca bu cihazda, Android Keystore ile şifreli saklanır. Senkron yok.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Site (host)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Kullanıcı") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = pass,
            onValueChange = { pass = it },
            label = { Text("Şifre") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                vm.savePassword(host, user, pass)
                pass = ""
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Kaydet") }
        Spacer(Modifier.height(12.dp))
        LazyColumn {
            items(list, key = { it.id }) { c ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(c.host, fontWeight = FontWeight.Medium)
                        Text("${c.username}  •  ••••••••", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { vm.deletePassword(c.id) }) { Text("Sil") }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun VpnSheet(vm: BrowserViewModel) {
    var conf by remember { mutableStateOf(vm.wireGuard.loadConfig()?.raw.orEmpty()) }
    var kill by remember { mutableStateOf(vm.wireGuard.isKillSwitchEnabled()) }
    Column(Modifier.padding(16.dp)) {
        Text("WireGuard VPN", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(
            "Android’de en yaygın yöntem WireGuard’tır. GoodbyeDPI yalnızca Windows içindir; bu uygulamada kullanılmaz.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = conf,
            onValueChange = { conf = it },
            label = { Text("WireGuard .conf") },
            modifier = Modifier.fillMaxWidth().height(180.dp)
        )
        SwitchRow("Kill-switch tercihi (uygulama)", kill) {
            kill = it
            vm.wireGuard.setKillSwitch(it)
        }
        Button(
            onClick = { vm.saveWireGuardConfig(conf) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Yapılandırmayı kaydet") }
        Button(
            onClick = { vm.connectWireGuard() },
            modifier = Modifier.fillMaxWidth()
        ) { Text("WireGuard ile bağlan") }
        TextButton(onClick = { vm.clearWireGuard(); conf = "" }) { Text("Yapılandırmayı sil") }
        Text(
            if (vm.wireGuard.isWireGuardInstalled()) "WireGuard yüklü ✓"
            else "WireGuard uygulaması önerilir (Play Store / F-Droid)",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    Text(
        text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        color = MakayPrimary,
        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp)
    ) {
        Text(title, fontWeight = FontWeight.Medium, fontSize = 16.sp)
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}

@Composable
private fun SettingsSheet(
    themeMode: ThemeMode,
    searchEngine: SearchEngine,
    homePage: String,
    quickAccessHome: Boolean,
    bookmarkBar: Boolean,
    trackingProtection: TrackingProtection,
    safeBrowsing: Boolean,
    videoAssist: Boolean,
    forceDark: Boolean,
    dataSaver: Boolean,
    textZoom: Int,
    blockPopups: Boolean,
    vpnEnabled: Boolean,
    accountEmail: String,
    updateChecking: Boolean,
    updateDownloading: Boolean,
    updateMessage: String?,
    updateError: Boolean,
    isDefaultBrowser: Boolean,
    onTheme: (ThemeMode) -> Unit,
    onEngine: (SearchEngine) -> Unit,
    onHomePage: (String) -> Unit,
    onGoHome: () -> Unit,
    onQuickAccessHome: (Boolean) -> Unit,
    onBookmarkBar: (Boolean) -> Unit,
    onEditMenu: () -> Unit,
    onTracking: (TrackingProtection) -> Unit,
    onSafe: (Boolean) -> Unit,
    onVideo: (Boolean) -> Unit,
    onDark: (Boolean) -> Unit,
    onData: (Boolean) -> Unit,
    onTextZoom: (Int) -> Unit,
    onBlockPopups: (Boolean) -> Unit,
    onOpenAccount: () -> Unit,
    onOpenExt: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenGithub: () -> Unit,
    onOpenReleases: () -> Unit,
    onSetDefaultBrowser: () -> Unit,
    onClearData: () -> Unit,
    onSetSecretPin: () -> Unit,
    onScanQr: () -> Unit,
    onOpenPasswords: () -> Unit,
    onOpenVpn: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenVideoPip: () -> Unit
) {
    var homeDraft by remember(homePage) { mutableStateOf(homePage) }
    var showHomeEditor by remember { mutableStateOf(false) }

    if (showHomeEditor) {
        AlertDialog(
            onDismissRequest = { showHomeEditor = false },
            title = { Text("Başlangıç sayfası") },
            text = {
                OutlinedTextField(
                    value = homeDraft,
                    onValueChange = { homeDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("URL") },
                    placeholder = { Text("https://www.google.com/") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onHomePage(homeDraft)
                    showHomeEditor = false
                }) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = {
                    homeDraft = "https://www.google.com/"
                    onHomePage(homeDraft)
                    showHomeEditor = false
                }) { Text("Google") }
            }
        )
    }

    // Samsung Internet tarzı: bölümlü liste
    LazyColumn(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            Text("Ayarlar", fontWeight = FontWeight.Bold, fontSize = 24.sp)
        }

        item { SettingsSectionTitle("Ana sayfa") }
        item {
            SettingsNavRow(
                "Ana sayfa adresi",
                homePage
            ) { showHomeEditor = true }
        }
        item {
            SettingsNavRow(
                "Ana sayfaya git",
                "Ev (⌂) düğmesi de aynı adresi açar"
            ) { onGoHome() }
        }
        item {
            SwitchRow("Hızlı erişim ana sayfası", quickAccessHome, onQuickAccessHome)
        }
        item {
            Text(
                if (quickAccessHome) {
                    "Ev düğmesi boş hızlı erişim ızgarasını açar. Kayıtlı adres durur; anahtarı kapatınca yeniden yüklenir."
                } else {
                    "Ev düğmesi kayıtlı adresi açar. Uygulama kapanınca sekmeler temizlenir."
                },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
        item { SwitchRow("Yer imi çubuğu", bookmarkBar, onBookmarkBar) }

        item { SettingsSectionTitle("Temel") }
        item {
            SettingsNavRow(
                "Arama motoru",
                searchEngine.label
            ) {
                val next = SearchEngine.entries.let { e ->
                    e[(e.indexOf(searchEngine) + 1) % e.size]
                }
                onEngine(next)
            }
        }
        item {
            SettingsNavRow(
                "Tema",
                when (themeMode) {
                    ThemeMode.SYSTEM -> "Sistem"
                    ThemeMode.LIGHT -> "Açık"
                    ThemeMode.DARK -> "Koyu"
                }
            ) {
                val next = ThemeMode.entries.let { e ->
                    e[(e.indexOf(themeMode) + 1) % e.size]
                }
                onTheme(next)
            }
        }
        item {
            SettingsNavRow(
                "Varsayılan tarayıcı",
                if (isDefaultBrowser) "Makay Browser" else "Ayarla"
            ) { onSetDefaultBrowser() }
        }

        item { SettingsSectionTitle("Gizlilik ve güvenlik") }
        item {
            Text("Akıllı izleme engelleme", fontWeight = FontWeight.Medium)
            TrackingLevelPicker(trackingProtection, onTracking)
        }
        item { SwitchRow("Korumalı tarama", safeBrowsing, onSafe) }
        item { SwitchRow("Açılır pencereleri engelle", blockPopups, onBlockPopups) }
        item { SettingsNavRow("Gizlilik panosu", "Engellenenler") { onOpenPrivacy() } }
        item { SettingsNavRow("Tarama verilerini temizle") { onClearData() } }
        item { SettingsNavRow("Şifreler", "Yalnızca bu cihaz · otomatik öner") { onOpenPasswords() } }
        item { SettingsNavRow("Gizli mod PIN") { onSetSecretPin() } }
        item {
            SettingsNavRow(
                "WireGuard VPN",
                if (vpnEnabled) "Açık" else "Kapalı / yapılandır"
            ) { onOpenVpn() }
        }

        item { SettingsSectionTitle("Kullanışlı özellikler") }
        item { SettingsNavRow("Araçları düzenle", "Sıra ve görünürlük") { onEditMenu() } }
        item {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text("Metin boyutu %$textZoom", fontWeight = FontWeight.Medium)
                Slider(
                    value = textZoom.toFloat(),
                    onValueChange = { onTextZoom(it.toInt()) },
                    valueRange = 50f..200f,
                    steps = 14
                )
            }
        }
        item {
            SwitchRow(
                "Video asistanı",
                videoAssist,
                onVideo
            )
        }
        item {
            Text(
                "Açıkken yalnızca sayfada video varsa ▶ düğmesi görünür.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        item { SwitchRow("Koyu tema zorla", forceDark, onDark) }
        item { SwitchRow("Veri tasarrufu", dataSaver, onData) }
        item { SettingsNavRow("QR kod tara") { onScanQr() } }
        item { SettingsNavRow("Eklentiler") { onOpenExt() } }

        item { SettingsSectionTitle("Laboratuvar / hesap") }
        item {
            SettingsNavRow(
                "Makay hesap",
                accountEmail.ifBlank { "Beklemede — yerel yedek" }
            ) { onOpenAccount() }
        }

        item { SettingsSectionTitle("Hakkında") }
        item {
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppBrandLogo(size = 64.dp, corner = 14.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("Makay Browser", fontWeight = FontWeight.Bold)
                    Text(
                        "Sürüm ${BuildConfig.VERSION_NAME}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Tasarım ve geliştirme: Murat AKAY",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            Button(
                onClick = onCheckUpdate,
                enabled = !updateChecking && !updateDownloading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    when {
                        updateChecking -> "Kontrol ediliyor…"
                        updateDownloading -> "İndiriliyor…"
                        else -> "Güncelleme kontrol et"
                    }
                )
            }
        }
        item {
            if (!updateMessage.isNullOrBlank()) {
                Text(
                    updateMessage,
                    fontSize = 12.sp,
                    color = if (updateError) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item { SettingsNavRow("Gizlilik politikası") { onOpenPrivacyPolicy() } }
        item { SettingsNavRow("GitHub Releases") { onOpenReleases() } }
        item { SettingsNavRow("Kaynak depo", BuildConfig.UPDATE_GITHUB_URL) { onOpenGithub() } }
        item { Spacer(Modifier.height(28.dp)) }
    }
}

private data class MenuTool(val id: String, val label: String, val icon: ImageVector)

private val MenuCatalog = listOf(
    MenuTool("bookmarks", "Yer imleri", Icons.Default.Bookmark),
    MenuTool("history", "Geçmiş", Icons.Default.History),
    MenuTool("downloads", "İndirmeler", Icons.Default.Download),
    MenuTool("secret", "Gizli mod", Icons.Default.VisibilityOff),
    MenuTool("bookmark", "Yer imi ekle", Icons.Default.Add),
    MenuTool("share", "Paylaş", Icons.Default.Share),
    MenuTool("copy", "Kopyala", Icons.Default.ContentCopy),
    MenuTool("quick", "Hızlı erişim+", Icons.Default.Star),
    MenuTool("desktop", "Masaüstü site", Icons.Default.Computer),
    MenuTool("reader", "Okuyucu", Icons.AutoMirrored.Filled.MenuBook),
    MenuTool("find", "Sayfada ara", Icons.Default.Search),
    MenuTool("translate", "Çevir", Icons.Default.Translate),
    MenuTool("video", "Video PiP", Icons.Default.PlayCircle),
    MenuTool("qr", "QR kod", Icons.Default.QrCodeScanner),
    MenuTool("passwords", "Şifreler", Icons.Default.Lock),
    MenuTool("extensions", "Eklentiler", Icons.Default.Language),
    MenuTool("settings", "Ayarlar", Icons.Default.Settings)
)

private const val LEGACY_MENU =
    "bookmarks,history,downloads,extensions,reader,find,share,desktop,secret,settings,assist"

private fun parseMenuIds(csv: String): List<String> {
    if (csv.isBlank() || csv == LEGACY_MENU) return MenuCatalog.map { it.id }
    val known = MenuCatalog.map { it.id }.toSet()
    return csv.split(',').map { it.trim() }.filter { it in known }.distinct()
}

private fun orderedMenu(csv: String): List<MenuTool> {
    val byId = MenuCatalog.associateBy { it.id }
    return parseMenuIds(csv).mapNotNull { byId[it] }
}

@Composable
private fun BookmarkStrip(items: List<BookmarkEntity>, onOpen: (BookmarkEntity) -> Unit) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(items.take(24), key = { it.id }) { bookmark ->
            TextButton(onClick = { onOpen(bookmark) }) {
                Text(
                    bookmark.title.ifBlank { UrlUtils.displayHost(bookmark.url) },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun BookmarksSheet(vm: BrowserViewModel, bookmarks: List<BookmarkEntity>) {
    var folderName by remember { mutableStateOf("Genel") }
    var moving by remember { mutableStateOf<BookmarkEntity?>(null) }
    var moveTarget by remember { mutableStateOf("") }
    val groups = bookmarks.groupBy { it.folder.ifBlank { "Genel" } }.toSortedMap()
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Yer imleri", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            TextButton(onClick = { vm.openSheet(BrowserSheet.BookmarkTransfer) }) {
                Text("İçe / Dışa Aktar")
            }
        }
        OutlinedTextField(
            value = folderName,
            onValueChange = { folderName = it },
            label = { Text("Klasör") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = { vm.saveBookmarkToFolder(folderName) }) {
            Text("Bu sayfayı klasöre kaydet")
        }
        if (bookmarks.isEmpty()) {
            Text("Henüz yer imi yok", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(Modifier.heightIn(max = 420.dp)) {
            groups.forEach { (folder, rows) ->
                item(key = "folder-$folder") {
                    Text(
                        folder,
                        fontWeight = FontWeight.SemiBold,
                        color = MakayPrimary,
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                    )
                }
                items(rows, key = { it.id }) { bookmark ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier
                                .weight(1f)
                                .clickable { vm.openBookmark(bookmark) }
                        ) {
                            Text(bookmark.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text(
                                bookmark.url,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = {
                            moving = bookmark
                            moveTarget = bookmark.folder.ifBlank { "Genel" }
                        }) { Text("Taşı") }
                        TextButton(onClick = { vm.deleteBookmark(bookmark) }) { Text("Sil") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
    moving?.let { item ->
        AlertDialog(
            onDismissRequest = { moving = null },
            title = { Text("Klasöre taşı") },
            text = {
                Column {
                    OutlinedTextField(
                        value = moveTarget,
                        onValueChange = { moveTarget = it },
                        label = { Text("Klasör adı") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    groups.keys.forEach { name ->
                        TextButton(onClick = { moveTarget = name }) { Text(name) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.moveBookmark(item, moveTarget)
                    moving = null
                }) { Text("Taşı") }
            },
            dismissButton = {
                TextButton(onClick = { moving = null }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun MenuCustomizeSheet(order: String, onChange: (String) -> Unit) {
    var ids by remember(order) { mutableStateOf(parseMenuIds(order)) }
    val idsState = rememberUpdatedState(ids)
    fun commit(next: List<String>) {
        val cleaned = next.distinct()
        ids = cleaned
        onChange(cleaned.joinToString(","))
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("Araçları düzenle", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(
            "Uzun basıp sürükleyin veya oklarla sıralayın. İşareti kaldırınca menüden gizlenir.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = { commit(MenuCatalog.map { it.id }) }) { Text("Varsayılana dön") }
        LazyColumn(Modifier.heightIn(max = 460.dp)) {
            items(MenuCatalog, key = { it.id }) { tool ->
                val index = ids.indexOf(tool.id)
                val accum = remember(tool.id) { floatArrayOf(0f) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .pointerInput(tool.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { accum[0] = 0f },
                                onDragEnd = { accum[0] = 0f },
                                onDragCancel = { accum[0] = 0f },
                                onDrag = { change, amount ->
                                    change.consume()
                                    val current = idsState.value
                                    val from = current.indexOf(tool.id)
                                    if (from < 0) return@detectDragGesturesAfterLongPress
                                    accum[0] += amount.y
                                    val step = 52.dp.toPx()
                                    val next = current.toMutableList()
                                    when {
                                        accum[0] > step && from < next.lastIndex -> {
                                            accum[0] = 0f
                                            val tmp = next[from]
                                            next[from] = next[from + 1]
                                            next[from + 1] = tmp
                                            commit(next)
                                        }
                                        accum[0] < -step && from > 0 -> {
                                            accum[0] = 0f
                                            val tmp = next[from]
                                            next[from] = next[from - 1]
                                            next[from - 1] = tmp
                                            commit(next)
                                        }
                                    }
                                }
                            )
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = index >= 0,
                        onCheckedChange = { checked ->
                            val next = ids.toMutableList()
                            if (checked) {
                                if (tool.id !in next) next.add(tool.id)
                            } else {
                                next.remove(tool.id)
                            }
                            commit(next)
                        }
                    )
                    Icon(tool.icon, contentDescription = null, tint = MakayPrimary, modifier = Modifier.size(20.dp))
                    Text(tool.label, modifier = Modifier.weight(1f).padding(start = 8.dp), maxLines = 1)
                    if (index > 0) {
                        IconButton(onClick = {
                            val next = ids.toMutableList()
                            val tmp = next[index]
                            next[index] = next[index - 1]
                            next[index - 1] = tmp
                            commit(next)
                        }) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Yukarı") }
                    }
                    if (index >= 0 && index < ids.lastIndex) {
                        IconButton(onClick = {
                            val next = ids.toMutableList()
                            val tmp = next[index]
                            next[index] = next[index + 1]
                            next[index + 1] = tmp
                            commit(next)
                        }) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Aşağı") }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackingLevelPicker(
    level: TrackingProtection,
    onSelect: (TrackingProtection) -> Unit
) {
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TrackingProtection.entries.forEach { item ->
            FilterChip(
                selected = level == item,
                onClick = { onSelect(item) },
                label = { Text(item.label) }
            )
        }
    }
    Text(
        level.summary,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}
