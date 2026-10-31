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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tab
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.makay.browser.data.ToolbarPosition
import com.makay.browser.ui.theme.MakayPrimary
import com.makay.browser.ui.theme.ThemeMode
import com.makay.browser.update.AppUpdateViewModel
import com.makay.browser.update.findActivity

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowserApp(viewModel: BrowserViewModel) {
    val ui by viewModel.ui.collectAsState()
    val tab = ui.tabs.firstOrNull { it.id == ui.activeTabId } ?: ui.tabs.first()
    val toolbarPos by viewModel.prefs.toolbarPosition.collectAsState()
    val jsEnabled by viewModel.prefs.javascript.collectAsState()
    val blockPopups by viewModel.prefs.blockPopups.collectAsState()
    val desktop by viewModel.prefs.desktopMode.collectAsState()
    val quickAccess by viewModel.quickAccess.collectAsState()
    val bookmarks by viewModel.bookmarks.collectAsState()
    val history by viewModel.history.collectAsState()
    val downloads by viewModel.downloads.collectAsState()
    val themeMode by viewModel.themeRepo.themeMode.collectAsState()
    val adBlock by viewModel.prefs.adBlock.collectAsState()
    val trackerBlock by viewModel.prefs.trackerBlock.collectAsState()
    val safeBrowsing by viewModel.prefs.safeBrowsing.collectAsState()
    val vpnEnabled by viewModel.prefs.vpnEnabled.collectAsState()
    val vpnEndpoint by viewModel.prefs.vpnEndpoint.collectAsState()
    val accountEmail by viewModel.prefs.accountEmail.collectAsState()
    val searchEngine by viewModel.prefs.searchEngine.collectAsState()
    val videoAssist by viewModel.prefs.videoAssistant.collectAsState()
    val forceDark by viewModel.prefs.forceDark.collectAsState()
    val dataSaver by viewModel.prefs.dataSaver.collectAsState()
    val tabGroups by viewModel.tabGroups.collectAsState()
    val secretStay by viewModel.prefs.secretStay.collectAsState()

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
    var vpnInput by remember { mutableStateOf(vpnEndpoint) }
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

    BackHandler {
        when {
            ui.sheet != BrowserSheet.None -> viewModel.closeSheet()
            webRef?.canGoBack() == true -> viewModel.navBack()
            else -> (context as? android.app.Activity)?.moveTaskToBack(true)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(Modifier.fillMaxSize()) {
            if (toolbarPos == ToolbarPosition.TOP) {
                BrowserChrome(
                    uiAddress = ui.addressText,
                    secret = ui.secretMode,
                    tabCount = ui.tabs.size,
                    canBack = tab.canGoBack,
                    canForward = tab.canGoForward,
                    loading = tab.isLoading,
                    progress = tab.progress,
                    onAddress = viewModel::updateAddress,
                    onSubmit = viewModel::submitAddress,
                    onBack = viewModel::navBack,
                    onForward = viewModel::navForward,
                    onReload = viewModel::navReload,
                    onHome = { viewModel.newTab("") },
                    onTabs = { viewModel.openSheet(BrowserSheet.Tabs) },
                    onMenu = { viewModel.openSheet(BrowserSheet.Menu) }
                )
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (tab.url.isBlank()) {
                    QuickAccessHome(
                        items = quickAccess,
                        secret = ui.secretMode,
                        ads = ui.adsBlocked,
                        trackers = ui.trackersBlocked,
                        onOpen = viewModel::openQuickAccess,
                        onSearch = viewModel::submitAddress
                    )
                } else {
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
                        pendingNav = ui.pendingNav,
                        onConsumeLoad = viewModel::consumePendingLoad,
                        onConsumeJs = viewModel::consumePendingJs,
                        onConsumeFind = viewModel::consumePendingFind,
                        onConsumeNav = viewModel::consumePendingNav,
                        onWebViewReady = { webRef = it }
                    )
                }

                SnackbarHost(
                    hostState = snackbar,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
                )
            }

            if (toolbarPos == ToolbarPosition.BOTTOM) {
                BrowserChrome(
                    uiAddress = ui.addressText,
                    secret = ui.secretMode,
                    tabCount = ui.tabs.size,
                    canBack = tab.canGoBack,
                    canForward = tab.canGoForward,
                    loading = tab.isLoading,
                    progress = tab.progress,
                    onAddress = viewModel::updateAddress,
                    onSubmit = viewModel::submitAddress,
                    onBack = viewModel::navBack,
                    onForward = viewModel::navForward,
                    onReload = viewModel::navReload,
                    onHome = { viewModel.newTab("") },
                    onTabs = { viewModel.openSheet(BrowserSheet.Tabs) },
                    onMenu = { viewModel.openSheet(BrowserSheet.Menu) }
                )
            }
        }

        if (ui.sheet != BrowserSheet.None) {
            ModalBottomSheet(
                onDismissRequest = viewModel::closeSheet,
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                when (ui.sheet) {
                    BrowserSheet.Tabs -> TabsSheet(viewModel, ui.tabs, ui.activeTabId, ui.secretMode)
                    BrowserSheet.Menu -> MenuSheet(viewModel) {
                        when (it) {
                            "bookmarks" -> viewModel.openSheet(BrowserSheet.Bookmarks)
                            "history" -> viewModel.openSheet(BrowserSheet.History)
                            "downloads" -> viewModel.openSheet(BrowserSheet.Downloads)
                            "extensions" -> viewModel.openSheet(BrowserSheet.Extensions)
                            "settings" -> viewModel.openSheet(BrowserSheet.Settings)
                            "assist" -> viewModel.openSheet(BrowserSheet.Assist)
                            "find" -> viewModel.openSheet(BrowserSheet.Find)
                            "saved" -> viewModel.openSheet(BrowserSheet.SavedPages)
                            "groups" -> viewModel.openSheet(BrowserSheet.TabGroups)
                            "account" -> viewModel.openSheet(BrowserSheet.Account)
                            "privacy" -> viewModel.openSheet(BrowserSheet.Privacy)
                            "share" -> viewModel.sharePage()?.let { i -> context.startActivity(Intent.createChooser(i, "Paylaş")) }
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
                    BrowserSheet.Bookmarks -> ListSheet("Yer imleri", bookmarks.map { it.title to it.url }) {
                        val b = bookmarks[it]; viewModel.openBookmark(b)
                    }
                    BrowserSheet.History -> Column(Modifier.padding(16.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Geçmiş", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            TextButton(onClick = viewModel::clearHistory) { Text("Temizle") }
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
                                        Text(d.status, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { viewModel.cancelDownload(d) }) { Text("İptal") }
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                    BrowserSheet.Settings -> SettingsSheet(
                        themeMode, searchEngine, toolbarPos, adBlock, trackerBlock, safeBrowsing,
                        videoAssist, forceDark, dataSaver, vpnEnabled, vpnInput, accountEmail,
                        updateChecking = updateState?.checking == true,
                        updateDownloading = updateState?.downloading == true,
                        updateMessage = updateState?.statusMessage ?: updateState?.error,
                        updateError = updateState?.error != null,
                        isDefaultBrowser = isDefault,
                        onTheme = viewModel::setTheme,
                        onEngine = viewModel::setSearchEngine,
                        onToolbar = viewModel::setToolbar,
                        onAd = { viewModel.prefs.setAdBlock(it) },
                        onTracker = { viewModel.prefs.setTrackerBlock(it) },
                        onSafe = { viewModel.prefs.setSafeBrowsing(it) },
                        onVideo = { viewModel.prefs.setVideoAssistant(it) },
                        onDark = { viewModel.prefs.setForceDark(it) },
                        onData = { viewModel.prefs.setDataSaver(it) },
                        onVpnEndpoint = {
                            vpnInput = it
                            viewModel.prefs.setVpnEndpoint(it)
                        },
                        onVpnToggle = { on -> if (on) viewModel.startVpn() else viewModel.stopVpn() },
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
                        SwitchRow("Reklam engelleme", adBlock) { viewModel.prefs.setAdBlock(it) }
                        SwitchRow("İzleme engelleme", trackerBlock) { viewModel.prefs.setTrackerBlock(it) }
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
    }
}

@Composable
private fun BrowserChrome(
    uiAddress: String,
    secret: Boolean,
    tabCount: Int,
    canBack: Boolean,
    canForward: Boolean,
    loading: Boolean,
    progress: Int,
    onAddress: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onHome: () -> Unit,
    onTabs: () -> Unit,
    onMenu: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (secret) Color(0xFF2C1A3A) else MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        if (loading) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = MakayPrimary
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = canBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
            }
            IconButton(onClick = onForward, enabled = canForward) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
            }
            OutlinedTextField(
                value = uiAddress,
                onValueChange = onAddress,
                modifier = Modifier.weight(1f).height(52.dp),
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                placeholder = { Text("Ara veya adres") },
                leadingIcon = {
                    Icon(
                        if (secret) Icons.Default.Shield else Icons.Default.Search,
                        null,
                        tint = if (secret) Color(0xFFBF5AF2) else MakayPrimary
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onSubmit(uiAddress) }),
                textStyle = MaterialTheme.typography.bodyMedium
            )
            IconButton(onClick = onReload) { Icon(Icons.Default.Refresh, null) }
            IconButton(onClick = onHome) { Icon(Icons.Default.Home, null) }
            Box(Modifier.clickable(onClick = onTabs).padding(8.dp)) {
                Icon(Icons.Default.Tab, null)
                Text(
                    "$tabCount",
                    Modifier.align(Alignment.Center),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onMenu) { Icon(Icons.Default.MoreVert, null) }
        }
    }
}

@Composable
private fun QuickAccessHome(
    items: List<com.makay.browser.data.db.QuickAccessEntity>,
    secret: Boolean,
    ads: Long,
    trackers: Long,
    onOpen: (com.makay.browser.data.db.QuickAccessEntity) -> Unit,
    onSearch: (String) -> Unit
) {
    var q by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(36.dp))
        AppBrandLogo(size = 88.dp, corner = 20.dp)
        Spacer(Modifier.height(14.dp))
        Text(
            "Makay Browser",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            if (secret) "Gizli mod" else "Hızlı, güvenli web tarama",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = q,
            onValueChange = { q = it },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            placeholder = { Text("Web’de ara") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch(q) }),
            singleLine = true
        )
        Spacer(Modifier.height(12.dp))
        Text("Gizlilik: $ads reklam · $trackers izleyici engellendi", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(8.dp)
        ) {
            items(items, key = { it.id }) { item ->
                Column(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpen(item) }
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MakayPrimary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(item.title.take(1).uppercase(), fontWeight = FontWeight.Bold, color = MakayPrimary)
                    }
                    Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun TabsSheet(
    vm: BrowserViewModel,
    tabs: List<com.makay.browser.browser.BrowserTab>,
    activeId: String,
    secret: Boolean
) {
    Column(Modifier.padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (secret) "Gizli sekmeler" else "Sekmeler", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Row {
                IconButton(onClick = { vm.newTab() }) { Icon(Icons.Default.Add, null) }
                TextButton(onClick = vm::closeAllTabs) { Text("Tümünü kapat") }
            }
        }
        LazyColumn {
            items(tabs, key = { it.id }) { t ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (t.id == activeId) MakayPrimary.copy(0.15f) else Color.Transparent)
                        .clickable { vm.selectTab(t.id) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                        Text(UrlUtils.displayHost(t.url).ifBlank { "Yeni sekme" }, maxLines = 1, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { vm.closeTab(t.id) }) { Icon(Icons.Default.Close, null) }
                }
            }
        }
        TextButton(onClick = {
            if (secret) vm.toggleSecretMode(false) else vm.toggleSecretMode(true)
        }) { Text(if (secret) "Gizli modu kapat" else "Gizli moda geç") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuSheet(vm: BrowserViewModel, onAction: (String) -> Unit) {
    val order = vm.prefs.menuOrder.collectAsState().value.split(',')
    val labels = mapOf(
        "bookmarks" to "Yer imleri",
        "history" to "Geçmiş",
        "downloads" to "İndirmeler",
        "extensions" to "Eklentiler",
        "reader" to "Okuyucu",
        "find" to "Sayfada ara",
        "share" to "Paylaş",
        "desktop" to "Masaüstü site",
        "secret" to "Gizli mod",
        "settings" to "Ayarlar",
        "assist" to "Asistan",
        "translate" to "Çevir",
        "speak" to "Sesli oku",
        "save" to "Sayfayı kaydet",
        "groups" to "Sekme grupları",
        "account" to "Hesap",
        "privacy" to "Gizlilik",
        "qr" to "QR",
        "bookmark" to "Yer imi ekle",
        "video" to "Video PiP",
        "passwords" to "Şifreler",
        "vpn" to "WireGuard VPN",
        "privacy_policy" to "Gizlilik politikası"
    )
    Column(Modifier.padding(16.dp)) {
        Text("Araçlar", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (order + listOf(
                "bookmark", "translate", "speak", "save", "groups", "account", "privacy",
                "qr", "video", "passwords", "vpn", "privacy_policy"
            ))
                .distinct()
                .forEach { key ->
                    FilterChip(
                        selected = false,
                        onClick = { onAction(key) },
                        label = { Text(labels[key] ?: key) }
                    )
                }
        }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsSheet(
    themeMode: ThemeMode,
    searchEngine: SearchEngine,
    toolbarPos: ToolbarPosition,
    adBlock: Boolean,
    trackerBlock: Boolean,
    safeBrowsing: Boolean,
    videoAssist: Boolean,
    forceDark: Boolean,
    dataSaver: Boolean,
    vpnEnabled: Boolean,
    vpnInput: String,
    accountEmail: String,
    updateChecking: Boolean,
    updateDownloading: Boolean,
    updateMessage: String?,
    updateError: Boolean,
    isDefaultBrowser: Boolean,
    onTheme: (ThemeMode) -> Unit,
    onEngine: (SearchEngine) -> Unit,
    onToolbar: (ToolbarPosition) -> Unit,
    onAd: (Boolean) -> Unit,
    onTracker: (Boolean) -> Unit,
    onSafe: (Boolean) -> Unit,
    onVideo: (Boolean) -> Unit,
    onDark: (Boolean) -> Unit,
    onData: (Boolean) -> Unit,
    onVpnEndpoint: (String) -> Unit,
    onVpnToggle: (Boolean) -> Unit,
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
    LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item { Text("Ayarlar", fontWeight = FontWeight.Bold, fontSize = 22.sp) }
        item { Text("Görünüm", fontWeight = FontWeight.SemiBold, color = MakayPrimary) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { m ->
                    FilterChip(selected = themeMode == m, onClick = { onTheme(m) }, label = { Text(m.name) })
                }
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolbarPosition.entries.forEach { p ->
                    FilterChip(selected = toolbarPos == p, onClick = { onToolbar(p) }, label = { Text(if (p == ToolbarPosition.BOTTOM) "Alt çubuk" else "Üst çubuk") })
                }
            }
        }
        item { Text("Arama motoru", fontWeight = FontWeight.SemiBold, color = MakayPrimary) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchEngine.entries.forEach { e ->
                    FilterChip(selected = searchEngine == e, onClick = { onEngine(e) }, label = { Text(e.label) })
                }
            }
        }
        item { Text("Gizlilik & güvenlik", fontWeight = FontWeight.SemiBold, color = MakayPrimary) }
        item { SwitchRow("Reklam engelleme", adBlock, onAd) }
        item { SwitchRow("İzleme engelleme", trackerBlock, onTracker) }
        item { SwitchRow("Korumalı tarama", safeBrowsing, onSafe) }
        item { TextButton(onClick = onOpenPrivacy) { Text("Gizlilik panosu") } }
        item { TextButton(onClick = onClearData) { Text("Tarama verilerini temizle") } }
        item { TextButton(onClick = onSetSecretPin) { Text("Gizli mod PIN ayarla") } }
        item {
            Button(
                onClick = onSetDefaultBrowser,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isDefaultBrowser
            ) {
                Text(if (isDefaultBrowser) "Varsayılan tarayıcı ✓" else "Varsayılan tarayıcı yap")
            }
        }
        item { TextButton(onClick = onScanQr) { Text("QR kod tara") } }
        item { TextButton(onClick = onOpenPasswords) { Text("Şifre yöneticisi (yalnızca cihaz)") } }
        item { TextButton(onClick = onOpenVpn) { Text("WireGuard VPN") } }
        item { TextButton(onClick = onOpenPrivacyPolicy) { Text("Gizlilik politikası") } }
        item { TextButton(onClick = onOpenVideoPip) { Text("Video PiP aç") } }
        item { Text("Medya & içerik", fontWeight = FontWeight.SemiBold, color = MakayPrimary) }
        item { SwitchRow("Video asistanı", videoAssist, onVideo) }
        item { SwitchRow("Koyu tema zorla", forceDark, onDark) }
        item { SwitchRow("Veri tasarrufu", dataSaver, onData) }
        item { Text("VPN", fontWeight = FontWeight.SemiBold, color = MakayPrimary) }
        item {
            OutlinedTextField(
                value = vpnInput,
                onValueChange = onVpnEndpoint,
                label = { Text("Uç nokta / yapılandırma") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item { SwitchRow("VPN açık", vpnEnabled, onVpnToggle) }
        item { Text("Makay ekosistem", fontWeight = FontWeight.SemiBold, color = MakayPrimary) }
        item { TextButton(onClick = onOpenAccount) { Text(if (accountEmail.isBlank()) "Hesap bağla" else "Hesap: $accountEmail") } }
        item { TextButton(onClick = onOpenExt) { Text("Eklentiler") } }

        item { Text("Güncelleme", fontWeight = FontWeight.SemiBold, color = MakayPrimary) }
        item {
            Text(
                "Kaynak: ${BuildConfig.UPDATE_GITHUB_URL}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
        item { TextButton(onClick = onOpenReleases) { Text("GitHub Releases") } }
        item { TextButton(onClick = onOpenGithub) { Text("Depo: makaydestek/makay-browser") } }

        item {
            Text(
                "ℹ️ Hakkında",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppBrandLogo(size = 72.dp, corner = 16.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Makay Browser",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Sürüm: ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Geliştirici",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Bu uygulamanın tasarımı ve geliştirmesi Murat AKAY tarafından yapılmıştır.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "© 2026 Tüm hakları saklıdır. Sideload / yerel dağıtım için hazırlanmıştır.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = BuildConfig.UPDATE_GITHUB_URL,
                        style = MaterialTheme.typography.bodySmall,
                        color = MakayPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenGithub)
                    )
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
