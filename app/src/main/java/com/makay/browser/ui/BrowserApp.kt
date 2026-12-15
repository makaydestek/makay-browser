package com.makay.browser.ui

import android.app.Application
import android.content.Intent
import android.content.res.Configuration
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import android.view.WindowManager
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.makay.browser.browser.VideoFullscreenController
import com.makay.browser.data.SearchEngine
import com.makay.browser.data.db.BookmarkEntity
import com.makay.browser.data.db.QuickAccessEntity
import com.makay.browser.data.TrackingProtection
import com.makay.browser.ui.theme.MakayPrimary
import com.makay.browser.ui.theme.ThemeMode
import com.makay.browser.update.AppUpdateViewModel
import com.makay.browser.update.findActivity
import com.makay.browser.util.isLeanbackTv
import com.makay.browser.util.InstalledWebApp
import com.makay.browser.util.InstalledWebAppResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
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
    // O22: Adres çubuğu önerileri — geçmiş arama sorgusundan bağımsız akış
    val omniboxHistory by viewModel.omniboxHistory.collectAsState()
    val menuOrder by viewModel.prefs.menuOrder.collectAsState()
    val quickAccessHome by viewModel.prefs.quickAccessHome.collectAsState()
    val showBookmarkBar by viewModel.prefs.bookmarkBar.collectAsState()
    val downloads by viewModel.downloads.collectAsState()
    val permission by viewModel.pendingDownloadPermission.collectAsState()
    val storageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.resumeDownload(it)
    }
    LaunchedEffect(permission) {
        if (permission != null) storageLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }
    var notice by remember { mutableStateOf<com.makay.browser.data.db.DownloadEntity?>(null) }
    LaunchedEffect(notice) {
        if (notice == null) notice = viewModel.nextDownloadNotice()
    }
    notice?.let { item ->
        val success = item.status.startsWith("completed:")
        val apk = item.fileName.endsWith(".apk", ignoreCase = true)
        AlertDialog(
            onDismissRequest = { notice = null },
            title = { Text(if (success) "İndirme tamamlandı" else "İndirme tamamlanamadı") },
            text = {
                Text(if (success) item.fileName else item.fileName + "\n" +
                    com.makay.browser.browser.DownloadPolicy.label(item.status))
            },
            confirmButton = {
                TextButton(onClick = {
                    notice = null
                    if (success) viewModel.openDownload(item)
                }) { Text(if (!success) "Tamam" else if (apk) "Yükle" else "Dosyayı aç") }
            },
            dismissButton = {
                TextButton(onClick = {
                    notice = null
                    if (success) viewModel.openDownloadsFolder()
                    else viewModel.openSheet(BrowserSheet.Downloads)
                }) { Text(if (success) "Klasörü aç" else "İndirmeler") }
            }
        )
    }
    val themeMode by viewModel.themeRepo.themeMode.collectAsState()
    val trackingProtection by viewModel.prefs.trackingProtection.collectAsState()
    val adBlocking by viewModel.prefs.adBlock.collectAsState()
    val customAdFilters by viewModel.prefs.customAdFilters.collectAsState()
    val safeBrowsing by viewModel.prefs.safeBrowsing.collectAsState()
    val vpnEnabled by viewModel.prefs.vpnEnabled.collectAsState()
    val searchEngine by viewModel.prefs.searchEngine.collectAsState()
    val homePage by viewModel.prefs.homePage.collectAsState()
    val videoAssist by viewModel.prefs.videoAssistant.collectAsState()
    val videoAutoplayDelaySec by viewModel.prefs.videoAutoplayDelaySec.collectAsState()
    val forceDark by viewModel.prefs.forceDark.collectAsState()
    val dataSaver by viewModel.prefs.dataSaver.collectAsState()
    val textZoom by viewModel.prefs.textZoom.collectAsState()
    val tabGroups by viewModel.tabGroups.collectAsState()
    val secretStay by viewModel.prefs.secretStay.collectAsState()
    val secretScreenshots by viewModel.prefs.secretScreenshots.collectAsState()
    val savePasswords by viewModel.prefs.savePasswords.collectAsState()
    val restoreSessionPref by viewModel.prefs.restoreSession.collectAsState()
    val isBookmarked = bookmarks.any { it.url.equals(tab.url, ignoreCase = true) }
    val omniboxFocus = remember { FocusRequester() }
    val pageContentFocus = remember { FocusRequester() }
    val homeNavFocus = remember { FocusRequester() }
    var historyQuery by remember { mutableStateOf("") }
    var omniboxEditing by remember { mutableStateOf(false) }

    // O22: Geçmiş araması kapatınca temizlensin — bir sonraki açılışta
    // ve (eski akış kullanılsa bile) önerilerde filtre kalmasın.
    LaunchedEffect(ui.sheet) {
        if (ui.sheet != BrowserSheet.History && historyQuery.isNotEmpty()) {
            historyQuery = ""
            viewModel.setHistoryQuery("")
        }
    }

    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val isTv = remember(context) { context.isLeanbackTv() }
    var installedWebApps by remember { mutableStateOf(emptyList<InstalledWebApp>()) }
    LaunchedEffect(tab.url) {
        installedWebApps = emptyList()
        installedWebApps = withContext(Dispatchers.IO) {
            InstalledWebAppResolver.find(context, tab.url)
        }
    }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val imeVisible = WindowInsets.isImeVisible

    // D30: Kenar geri jesti bayat `imeVisible`/`omniboxEditing` yakalıyordu —
    // jest ve BackHandler lambda'ları eski composition'un değerini seesin diye
    // her zaman güncel State'ten okunur (klavye açıkken doğrudan sayfa geri
    // gitmiyor).
    val imeVisibleNow by rememberUpdatedState(imeVisible)
    val omniboxEditingNow by rememberUpdatedState(omniboxEditing)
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
    // O14: webRef'in hangi sekmeye ait olduğu — yanlış WebView'e JS/geri tuşu gitmesin
    var webRefTabId by remember { mutableStateOf("") }
    /** Yalnız aktif sekmeye ait WebView (sekme değişiminde bayat referans kullanılmasın). */
    fun activeWebRef(): WebView? = webRef?.takeIf { webRefTabId == ui.activeTabId }
    val showScrollFabs by viewModel.showScrollFabs.collectAsState()
    val scrollButtonsEnabled by viewModel.prefs.scrollButtons.collectAsState()
    val videoPlaying by viewModel.videoPlaying.collectAsState()
    val videoFullscreen by viewModel.videoFullscreen.collectAsState()
    val configuration = LocalConfiguration.current
    var lastLandscapeFsAt by remember { mutableLongStateOf(0L) }
    // Native FS gelene kadar geçici: chrome gizle (letterbox hissini azaltır)
    val landscapeVideoImmersive = !isTv &&
        videoPlaying &&
        !videoFullscreen &&
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val hideBrowserChrome = videoFullscreen || landscapeVideoImmersive

    // TV kumandası açıldığında ilk odak adres alanında olsun; kullanıcı doğrudan
    // arama/URL girebilsin ve odak rastgele alt çubuk öğelerine düşmesin.
    LaunchedEffect(isTv, hideBrowserChrome) {
        if (isTv && !hideBrowserChrome) {
            kotlinx.coroutines.delay(120)
            runCatching { omniboxFocus.requestFocus() }
        }
    }

    LaunchedEffect(scrollButtonsEnabled) {
        if (!scrollButtonsEnabled) viewModel.onScrollY(0)
    }
    var secretPin by remember { mutableStateOf("") }
    var secretPinError by remember { mutableStateOf<String?>(null) }
    var showSecretPin by remember { mutableStateOf(false) }
    var setSecretPinMode by remember { mutableStateOf(false) }
    var findText by remember { mutableStateOf("") }
    var assistQ by remember { mutableStateOf("") }
    var groupName by remember { mutableStateOf("") }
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
    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(viewModel::exportBackupTo) }
    val backupImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::importBackupFrom) }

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

    LaunchedEffect(ui.secretMode, secretScreenshots) {
        val window = activity?.window ?: return@LaunchedEffect
        if (ui.secretMode && !secretScreenshots) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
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

    LaunchedEffect(Unit) {
        if (isTv) {
            delay(120)
            runCatching { homeNavFocus.requestFocus() }
        }
    }

    LaunchedEffect(ui.focusOmniboxToken) {
        if (ui.focusOmniboxToken != 0L && !isTv) {
            runCatching { omniboxFocus.requestFocus() }
        }
    }

    // Samsung: yatay → oynayan video tam ekran; dikey → tam ekrandan çık
    var cssVideoFullscreen by remember { mutableStateOf(false) }
    var landscapeFsHandled by remember { mutableStateOf(false) }
    var prevVideoFullscreen by remember { mutableStateOf(videoFullscreen) }

    // O14: Sekme değişiminde tam ekran bayrakları sıfırlansın — yeni sekme kendi
    // durumunu baştan değerlendirsin (çıkan sekmenin CSS kilidi BrowserWebView bırakır).
    // Bu efekt ana efektten ÖNCE tanımlanmalı ki bayraklar sıfırlanmış olsun.
    LaunchedEffect(ui.activeTabId) {
        cssVideoFullscreen = false
        landscapeFsHandled = false
        lastLandscapeFsAt = 0L
    }

    LaunchedEffect(configuration.orientation, videoPlaying, videoFullscreen, isTv, ui.activeTabId, webRef) {
        if (isTv) return@LaunchedEffect
        // O10: Native tam ekran çıkışında CSS tam ekran yeniden uygulanabilsin —
        // aksi halde landscapeFsHandled takılı kalıp video ekrana yayılmıyordu.
        if (prevVideoFullscreen && !videoFullscreen) landscapeFsHandled = false
        prevVideoFullscreen = videoFullscreen
        when (configuration.orientation) {
            Configuration.ORIENTATION_PORTRAIT -> {
                delay(120)
                landscapeFsHandled = false
                // O12: throttle portrede sıfırlanmıyordu — bir sonraki yatay geçişte
                // 1600ms penceresi dolmadığı için video hiç tam ekran olmuyordu.
                lastLandscapeFsAt = 0L
                if (videoFullscreen) viewModel.exitVideoFullscreen()
                activeWebRef()?.let { el ->
                    el.evaluateJavascript(VideoFullscreenController.EXIT_FULLSCREEN_JS, null)
                    runCatching { el.invalidate(); el.requestLayout() }
                }
                cssVideoFullscreen = false
            }
            Configuration.ORIENTATION_LANDSCAPE -> {
                if (!videoPlaying || videoFullscreen) return@LaunchedEffect
                if (landscapeFsHandled) return@LaunchedEffect
                // O12: Erken çıkmak yerine throttle dolana kadar bekle —
                // dönüş efekti bir daha tetiklenmediği için video takılı kalıyordu.
                val wait = 1600L - (System.currentTimeMillis() - lastLandscapeFsAt)
                if (wait > 0) delay(wait)
                if (!videoPlaying || videoFullscreen || landscapeFsHandled) return@LaunchedEffect
                lastLandscapeFsAt = System.currentTimeMillis()
                landscapeFsHandled = true
                delay(180)
                // CSS ile viewport'a yay: oynatıcı kontrolleri WebView içinde
                // kaldığı için dokunmaya cevap verir (native yüzey siyah kalıyordu).
                // O14: Yalnız aktif sekmeye ait WebView'e gönder.
                val el = activeWebRef() ?: return@LaunchedEffect
                el.evaluateJavascript(VideoFullscreenController.REQUEST_FULLSCREEN_JS) { res ->
                    val r = res.orEmpty()
                    cssVideoFullscreen = r.contains("css") || r.contains("already")
                    // Video katmanını tazele: dönüş sonrası yüzey yeniden çizilsin
                    runCatching { el.invalidate(); el.requestLayout() }
                }
            }
        }
    }

    // O11: JS failRestore (güvenlik ağı) bildirdiğinde bayrak gerçeğe uysun
    val fsRestoreToken by viewModel.videoFsRestoreToken.collectAsState()
    LaunchedEffect(fsRestoreToken) {
        if (fsRestoreToken == 0L) return@LaunchedEffect
        cssVideoFullscreen = false
        landscapeFsHandled = true
        activeWebRef()?.let { el -> runCatching { el.invalidate(); el.requestLayout() } }
    }

    // Video durunca veya immersif moddan çıkınca CSS tam ekranı geri al
    LaunchedEffect(landscapeVideoImmersive, videoPlaying, videoFullscreen, ui.activeTabId) {
        // O18: Native tam ekran açılınca `landscapeVideoImmersive` false oluyor ve
        // bu efekt `document.exitFullscreen()` göndererek sitenin tam ekranını
        // açılışta anında kapatıyordu — native FS süresince çıkış JS'i gönderilmez.
        if (cssVideoFullscreen && !landscapeVideoImmersive && !videoFullscreen) {
            activeWebRef()?.let { el ->
                el.evaluateJavascript(VideoFullscreenController.EXIT_FULLSCREEN_JS, null)
                runCatching { el.invalidate(); el.requestLayout() }
            }
            cssVideoFullscreen = false
        }
        // Duraklatınca bir sonraki oynatmada yeniden tam ekran uygulanabilsin
        if (!videoPlaying) landscapeFsHandled = false
    }

    // Samsung: yatay video / native FS süresince tek immersive oturumu.
    // landscape → native FS geçişinde exitImmersive ÇAĞRILMAZ (status bar flicker kök nedeni buydu).
    LaunchedEffect(hideBrowserChrome) {
        val act = activity ?: return@LaunchedEffect
        if (hideBrowserChrome) {
            VideoFullscreenController.enterImmersive(act)
        } else {
            VideoFullscreenController.exitImmersive(act)
        }
    }

    fun handleBackLikeSamsung() {
        when {
            // 1c: Popup (yeni pencere) açıkken geri — önce popup kapansın
            // (engellenen navigasyonda beyaz popup tuzağı oluşuyordu)
            ui.oauthOverlayVisible -> viewModel.requestOauthPopupDismiss()
            videoFullscreen -> viewModel.exitVideoFullscreen()
            // D30: Güncel değerler (bayat yakalama klavye açıkken sayfayı geri götürüyordu)
            imeVisibleNow || omniboxEditingNow -> {
                keyboardController?.hide()
                focusManager.clearFocus(force = true)
                omniboxEditing = false
            }
            ui.sheet != BrowserSheet.None -> viewModel.closeSheet()
            ui.findBarVisible -> viewModel.closeFindBar()
            // O14: Yalnız aktif sekmeye ait WebView'e geri gönderilir
            activeWebRef()?.canGoBack() == true || tab.canGoBack -> viewModel.navBack()
            else -> (context as? android.app.Activity)?.moveTaskToBack(true)
        }
    }

    BackHandler { handleBackLikeSamsung() }

    // K2: WebView mount değilken (hızlı erişim ana sayfası) yazılan geri/ileri talebi
    // askıda kalıp bir sonraki sayfada anında uygulanıyordu — boş sekmede tüket/sıfırla.
    LaunchedEffect(tab.url.isBlank()) {
        if (tab.url.isBlank() && ui.pendingNav != null) viewModel.consumePendingNav()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(
                if (hideBrowserChrome) Modifier
                else Modifier.statusBarsPadding().navigationBarsPadding()
            )
            // Edge-to-edge pencerede IME insetini tüketip WebView görüntü alanını klavyenin
            // üstünde bırak. Android WebView odaklanan giriş alanını bu küçülen alanda kaydırır.
            // 2: Adres çubuğu yazılırken WebView boyut değiştirmesin — klavye animasyonu
            // boyunca her karede sayfa yeniden akışa giriyordu (jank). Sayfa içi giriş
            // alanlarında görünür kalmak için imePadding korunur.
            .then(
                if (!isTv && !hideBrowserChrome && !omniboxEditingNow) Modifier.imePadding()
                else Modifier
            )
    ) {
        Column(Modifier.fillMaxSize()) {
            if (!hideBrowserChrome) {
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
                // O22: Öneriler geçmiş arama sorgusundan bağımsız akar
                history = omniboxHistory,
                focusRequester = omniboxFocus,
                pageContentFocusRequester = pageContentFocus,
                installedWebApp = installedWebApps.firstOrNull(),
                forceEditToken = if (isTv) ui.focusOmniboxToken else 0L,
                onEditingChange = { omniboxEditing = it },
                onAddress = viewModel::updateAddress,
                onSubmit = viewModel::submitAddress,
                onReload = viewModel::navReload,
                onToggleBookmark = viewModel::toggleBookmark,
                onOpenPrivacy = { viewModel.openSheet(BrowserSheet.Privacy) },
                onOpenSiteInfo = { viewModel.openSheet(BrowserSheet.SiteInfo) },
                onOpenInstalledWebApp = { app ->
                    InstalledWebAppResolver.open(context, app, tab.url)
                }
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
            } // !hideBrowserChrome chrome

            Box(Modifier.weight(1f).fillMaxWidth()) {
                // WebView dikey kaydırması Compose pointerInput ile SARILMASIN
                // (Samsung: kaydırma tamamen tarayıcı compositor'da)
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
                    BrowserWebView(
                        modifier = Modifier.fillMaxSize().focusRequester(pageContentFocus),
                        viewModel = viewModel,
                        tabId = tab.id,
                        openTabIds = ui.tabs.map { it.id }.toSet(),
                        url = tab.url,
                        desktopMode = desktop || tab.desktopMode,
                        javascriptEnabled = jsEnabled,
                        blockPopups = blockPopups,
                        reloadToken = ui.webReloadToken,
                        pendingLoadUrl = ui.pendingLoadUrl,
                        pendingJs = ui.pendingJs,
                        pendingHelperJs = ui.pendingHelperJs,
                        pendingFind = ui.pendingFind,
                        pendingFindNav = ui.pendingFindNav,
                        pendingFindNavToken = ui.pendingFindNavToken,
                        pendingNav = ui.pendingNav,
                        pendingNavToken = ui.pendingNavToken,
                        pendingScroll = ui.pendingScroll,
                        textZoom = textZoom,
                        onConsumeLoad = viewModel::consumePendingLoad,
                        onConsumeJs = viewModel::consumePendingJs,
                        onConsumeHelperJs = viewModel::consumePendingHelperJs,
                        onConsumeFind = viewModel::consumePendingFind,
                        onConsumeFindNav = viewModel::consumePendingFindNav,
                        onConsumeNav = viewModel::consumePendingNav,
                        onConsumeScroll = viewModel::consumePendingScroll,
                        onWebViewReady = { tid, w ->
                            if (w == null) {
                                if (webRefTabId == tid) {
                                    webRef = null
                                    webRefTabId = ""
                                }
                            } else {
                                webRef = w
                                webRefTabId = tid
                            }
                        }
                    )
                }

                ui.pageLoadError?.let { error ->
                    Card(
                        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Sayfa açılamadı", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text(error, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
                            Row {
                                TextButton(onClick = { viewModel.clearPageLoadError(); viewModel.navReload() }) { Text("Yeniden dene") }
                                TextButton(onClick = viewModel::openCurrentPageExternally) { Text("Harici tarayıcıda aç") }
                            }
                        }
                    }
                }

                // Kenar geri jesti: video immersifte kapalı (kontrolleri engellemesin)
                if (!hideBrowserChrome) {
                val edgeMod = Modifier
                    .fillMaxHeight()
                    .width(20.dp)
                    .align(Alignment.CenterStart)
                    .pointerInput(tab.canGoBack, ui.sheet) {
                        var drag = 0f
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, dx -> drag += dx },
                            onDragEnd = {
                                if (drag > 72f) handleBackLikeSamsung()
                                drag = 0f
                            },
                            onDragCancel = { drag = 0f }
                        )
                    }
                Box(edgeMod)
                Box(
                    Modifier
                        .fillMaxHeight()
                        .width(20.dp)
                        .align(Alignment.CenterEnd)
                        .pointerInput(tab.canGoBack, ui.sheet) {
                            var drag = 0f
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { _, dx -> drag += dx },
                                onDragEnd = {
                                    if (drag < -72f) handleBackLikeSamsung()
                                    drag = 0f
                                },
                                onDragCancel = { drag = 0f }
                            )
                        }
                )
                }

                // Samsung: kaydırırken üste/alta git
                if (!hideBrowserChrome && tab.url.isNotBlank() && scrollButtonsEnabled && showScrollFabs) {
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

            if (!hideBrowserChrome) {
            // Samsung Internet: alt gezinme çubuğu
            BottomNavBar(
                secret = ui.secretMode,
                tabCount = ui.tabs.size,
                canBack = tab.canGoBack,
                canForward = tab.canGoForward,
                homeFocusRequester = homeNavFocus,
                onBack = viewModel::navBack,
                onForward = viewModel::navForward,
                onHome = viewModel::goHome,
                onHomeLong = viewModel::focusOmnibox,
                onBookmarks = { viewModel.openSheet(BrowserSheet.Bookmarks) },
                onTabs = { viewModel.openSheet(BrowserSheet.Tabs) },
                onTabsLong = { viewModel.newHomeTab() },
                onMenu = { viewModel.openSheet(BrowserSheet.Menu) },
                onMenuLong = { viewModel.openSheet(BrowserSheet.Settings) },
                onSettings = { viewModel.openSheet(BrowserSheet.Settings) },
                onSwipeTabs = viewModel::selectAdjacentTab
            )
            }
        }

        // Sekmeler ve Yer imleri Samsung Browser gibi tam ekran açılır.
        if (ui.sheet == BrowserSheet.Tabs || ui.sheet == BrowserSheet.Bookmarks) {
            Dialog(
                onDismissRequest = viewModel::closeSheet,
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    if (ui.sheet == BrowserSheet.Tabs) {
                        TabsSheet(
                            viewModel, ui.tabs, ui.activeTabId, ui.secretMode,
                            onEnterSecret = {
                                when {
                                    ui.secretMode -> viewModel.toggleSecretMode(false)
                                    viewModel.prefs.hasSecretPassword() -> unlockSecretWithBiometric()
                                    else -> {
                                        setSecretPinMode = true
                                        showSecretPin = true
                                    }
                                }
                            }
                        )
                    } else {
                        BookmarksSheet(viewModel, bookmarks)
                    }
                }
            }
        }

        // Her sayfa seviyesi kendi sheet durumunu alır. Alt sayfa kaydırılarak kapatılınca
        // önceki sayfaya dönülür; eski "Hidden" durum kalırsa Compose boş tam ekran pencere
        // bırakır ve tüm dokunmaları yutar.
        if (ui.sheet != BrowserSheet.None && ui.sheet != BrowserSheet.Tabs && ui.sheet != BrowserSheet.Bookmarks) {
            ModalBottomSheet(
                onDismissRequest = viewModel::closeSheet,
                sheetState = key(ui.sheet) { rememberModalBottomSheetState(skipPartiallyExpanded = true) }
            ) {
                when (ui.sheet) {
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
                    BrowserSheet.BookmarkTransfer -> BookmarkTransferSheet(viewModel)
                    BrowserSheet.History -> HistoryBrowserSheet(
                        viewModel = viewModel,
                        history = history,
                        historyQuery = historyQuery,
                        onQueryChange = {
                            historyQuery = it
                            viewModel.setHistoryQuery(it)
                        }
                    )
                    BrowserSheet.Downloads -> DownloadsBrowserSheet(
                        viewModel = viewModel,
                        downloads = downloads
                    )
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
                        adBlocking = adBlocking,
                        customAdFilters = customAdFilters,
                        safeBrowsing = safeBrowsing,
                        videoAssist = videoAssist,
                        videoAutoplayDelaySec = videoAutoplayDelaySec,
                        forceDark = forceDark,
                        dataSaver = dataSaver,
                        scrollButtons = scrollButtonsEnabled,
                        textZoom = textZoom,
                        blockPopups = blockPopups,
                        vpnEnabled = vpnEnabled,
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
                        onTracking = viewModel::setTrackingProtection,
                        onAdBlocking = viewModel::setAdBlocking,
                        onCustomAdFilters = viewModel::setCustomAdFilters,
                        onSafe = { viewModel.prefs.setSafeBrowsing(it) },
                        onVideo = { viewModel.prefs.setVideoAssistant(it) },
                        onVideoAutoplayDelay = { viewModel.prefs.setVideoAutoplayDelaySec(it) },
                        onDark = { viewModel.prefs.setForceDark(it) },
                        onData = { viewModel.prefs.setDataSaver(it) },
                        onScrollButtons = { viewModel.prefs.setScrollButtons(it) },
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
                        FlowRow {
                            TextButton(onClick = { viewModel.summarizePage(3) }) { Text("Kısa özet") }
                            TextButton(onClick = { viewModel.summarizePage(5) }) { Text("Özet") }
                            TextButton(onClick = { viewModel.summarizePage(8) }) { Text("Detaylı") }
                            TextButton(onClick = { viewModel.askAssist(assistQ.ifBlank { "anahtar kelimeler" }) }) { Text("Anahtar") }
                            TextButton(onClick = viewModel::speakPage) { Text("Sesli oku") }
                        }
                        TextButton(onClick = viewModel::explainSelectedText) { Text("Seçili metni açıkla") }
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
                    BrowserSheet.Vpn -> BrowserVpnSheet(viewModel)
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
                        Text("Bulut hesabı ve cihazlar arası senkron henüz bağlı değil. Yedek dosyası yer imlerini ve Hızlı Erişim bağlantılarını içerir.")
                        Row {
                            TextButton(onClick = { backupExportLauncher.launch("MakayBrowser_Yedek.json") }) { Text("Dosyaya yedekle") }
                            TextButton(onClick = { backupImportLauncher.launch(arrayOf("application/json", "text/*")) }) { Text("Yedekten içe aktar") }
                        }
                        Text("İçe aktarma mevcut verileri silmez; yedekteki öğeleri ekler.", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    BrowserSheet.Privacy -> Column(Modifier.padding(16.dp)) {
                        Text("Gizlilik panosu", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text("Engellenen reklam: ${ui.adsBlocked}")
                        Text("Engellenen izleyici: ${ui.trackersBlocked}")
                        SwitchRow("Reklam engelleme", adBlocking, viewModel::setAdBlocking)
                        val blockedHosts = viewModel.adBlock.recentBlockedHosts()
                        if (blockedHosts.isNotEmpty()) {
                            Text("Bu oturumdaki son engellenen alan adları", fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 8.dp))
                            blockedHosts.take(8).forEach { Text("• $it", fontSize = 12.sp) }
                        }
                        val activeHost = UrlUtils.displayHost(viewModel.activeTab()?.url.orEmpty())
                        if (activeHost.isNotBlank()) {
                            Text("Açık site: $activeHost", modifier = Modifier.padding(top = 8.dp))
                            SwitchRow(
                                "Bu sitede reklam engellemeyi kapat",
                                viewModel.activeSiteAdBlockingDisabled()
                            ) { viewModel.setActiveSiteAdBlockingDisabled(it) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Reklam engelleme açıkken genel ve Türkçe filtre listeleri otomatik güncellenir. Site istisnaları bu cihazda saklanır.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("Akıllı izleme engelleme", fontWeight = FontWeight.SemiBold)
                        TrackingLevelPicker(trackingProtection, viewModel::setTrackingProtection)
                        SwitchRow("Korumalı tarama", safeBrowsing) { viewModel.prefs.setSafeBrowsing(it) }
                        SwitchRow("Gizli modda ekran görüntüsü", secretScreenshots) {
                            viewModel.prefs.setSecretScreenshots(it)
                        }
                        SwitchRow("Şifre kaydet / öner", savePasswords) {
                            viewModel.prefs.setSavePasswords(it)
                        }
                        SwitchRow("Sekmeleri geri yükle", restoreSessionPref) {
                            viewModel.prefs.setRestoreSession(it)
                        }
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
                    secretPinError = null
                },
                title = { Text(if (setSecretPinMode) "Gizli mod PIN belirle" else "Gizli mod PIN") },
                text = {
                    OutlinedTextField(
                        value = secretPin,
                        onValueChange = {
                            // D18: 32 karakter sınırı — SecretPinStore 4..32 dışında fırlatır
                            secretPin = if (it.length > 32) it.take(32) else it
                            secretPinError = null
                        },
                        label = { Text("PIN") },
                        isError = secretPinError != null,
                        supportingText = secretPinError?.let { msg -> { Text(msg) } },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        // D18: trim + aralık doğrulaması — 4+ boşluk veya 33+ karakter
                        // IllegalArgumentException fırlatıp uygulamayı çökertiyordu
                        val normalized = secretPin.trim()
                        if (setSecretPinMode) {
                            if (normalized.length in 4..32) {
                                viewModel.prefs.setSecretPassword(normalized)
                                viewModel.toggleSecretMode(true)
                                showSecretPin = false
                                setSecretPinMode = false
                                secretPin = ""
                                secretPinError = null
                            } else {
                                secretPinError = "PIN 4–32 karakter olmalı"
                            }
                        } else if (normalized.isEmpty()) {
                            secretPinError = "PIN girin"
                        } else if (viewModel.prefs.secretPinLockMessage() != null) {
                            // D19: Kilitliyken deneme bile yapılmaz, kalan süre gösterilir
                            secretPinError = viewModel.prefs.secretPinLockMessage()
                        } else if (viewModel.prefs.checkSecretPassword(normalized)) {
                            viewModel.toggleSecretMode(true)
                            showSecretPin = false
                            secretPin = ""
                            secretPinError = null
                        } else {
                            // D19: Hatalı deneme sayılır; eşik dolunca kilit mesajı
                            secretPinError = viewModel.prefs.secretPinLockMessage() ?: "PIN hatalı"
                        }
                    }) { Text(if (setSecretPinMode) "Kaydet ve aç" else "Aç") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showSecretPin = false
                        setSecretPinMode = false
                        secretPin = ""
                        secretPinError = null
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
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Makay, bu site için şifrenizi cihazda güvenle saklayabilir.",
                            fontSize = 14.sp
                        )
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(12.dp)
                        ) {
                            Text(offer.host, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Text(
                                offer.username.ifBlank { "Kullanıcı adı yok" },
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "••••••••",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        Text(
                            "Yalnızca bu cihazda · Android Keystore ile şifreli · senkron yok",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = viewModel::confirmPasswordSave) { Text("Kaydet") }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissPasswordSave) { Text("Şimdi değil") }
                }
            )
        }

        ui.passwordOffer?.let { offer ->
            AlertDialog(
                onDismissRequest = viewModel::dismissPasswordOffer,
                title = { Text("Kayıtlı şifre kullanılsın mı?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Bu site için kayıtlı hesap bulundu.",
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        offer.credentials.forEach { c ->
                            TextButton(
                                onClick = { viewModel.fillPassword(c) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(
                                        c.username.ifBlank { c.host },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        c.host,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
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
                                viewModel.downloadUrl(ctx.url, activeWebRef()?.settings?.userAgentString, page = activeWebRef()?.url)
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
