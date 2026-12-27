package com.makay.browser.ui

import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.webkit.ScriptHandler
import com.makay.browser.password.passwordOrigin

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.provider.Settings
import android.os.Build
import android.os.Message
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import java.io.ByteArrayInputStream
import java.io.InputStream
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.net.http.SslError
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.makay.browser.browser.BrowserOauthFlow
import com.makay.browser.browser.BrowserSheet
import com.makay.browser.browser.BrowserViewModel
import com.makay.browser.browser.AdHideScript
import com.makay.browser.browser.MakayJsBridge
import com.makay.browser.browser.PageBridgeScript
import com.makay.browser.browser.SafeBrowsing
import com.makay.browser.browser.UrlUtils
import com.makay.browser.browser.VideoFullscreenController
import com.makay.browser.browser.VideoLazyPlayScript
import com.makay.browser.browser.toSiteInfo
import com.makay.browser.data.TrackingProtection
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.concurrent.atomic.AtomicReference

/**
 * Ana çerçeve engellemesi için ara sayfa: boş gövde (beyaz sayfa) yerine
 * kullanıcının anlayabileceği + geri dönebileceği bir sayfa.
 */
private val MAIN_FRAME_BLOCKED_HTML = """
<!doctype html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Reklam engellendi</title></head>
<body style="margin:0;padding:32px 20px;background:#111;color:#e8eaed;font-family:system-ui,sans-serif;text-align:center">
<h2 style="font-size:19px;margin:48px 0 12px;font-weight:600">Reklam adresi engellendi</h2>
<p style="font-size:14px;line-height:1.6;color:#9aa0a6">Bu sayfa bir reklam veya bahis yönlendirmesi olduğu için açılmadı.</p>
<p style="margin-top:28px"><a href="#" onclick="history.back();return false" style="color:#8ab4f8;font-size:15px;text-decoration:none">&larr; Geri dön</a></p>
</body></html>
""".trimIndent()

/**
 * Sekme başına WebView havuzu: aktif sekme görünür, diğerleri bellekte GONE.
 * LRU ile en fazla [TabWebViewPool.MAX_LIVE] canlı WebView tutulur.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserWebView(
    modifier: Modifier = Modifier,
    viewModel: BrowserViewModel,
    tabId: String,
    openTabIds: Set<String>,
    url: String,
    desktopMode: Boolean,
    javascriptEnabled: Boolean,
    blockPopups: Boolean,
    reloadToken: Long,
    pendingLoadUrl: String?,
    pendingJs: String?,
    pendingHelperJs: String? = null,
    pendingFind: String?,
    pendingFindNav: String? = null,
    /** D3: Komut jetonları — aynı değerli tekrar efekti yeniden tetikler. */
    pendingFindNavToken: Long = 0L,
    pendingNav: String?,
    pendingNavToken: Long = 0L,
    pendingScroll: String? = null,
    textZoom: Int = 100,
    onConsumeLoad: () -> Unit,
    onConsumeJs: () -> Unit,
    onConsumeHelperJs: () -> Unit = {},
    onConsumeFind: () -> Unit,
    onConsumeFindNav: () -> Unit = {},
    onConsumeNav: () -> Unit,
    onConsumeScroll: () -> Unit = {},
    /** O14: Sekme kimliğiyle — BrowserApp yalnız aktif sekmenin WebView'ini referans alsın. */
    onWebViewReady: (String, WebView?) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val customAdFilters by viewModel.prefs.customAdFilters.collectAsState()
    val adBlockingEnabled by viewModel.prefs.adBlock.collectAsState()
    val holder = remember { WebViewChromeBridge() }
    val bridges = remember { mutableMapOf<String, MakayJsBridge>() }
    val adDocumentStartScripts = remember { mutableMapOf<WebView, ScriptHandler>() }
    // D4: Yeni WebView ilk loadUrl'i zaten attı — pendingLoadUrl efekti
    // aynı URL'yi ikinci kez yüklemesin (çift istek / çift geçmiş girdisi).
    val freshLoadUrls = remember { mutableMapOf<String, String>() }
    val defaultUa = remember { WebSettings.getDefaultUserAgent(context) }
    val pool = remember {
        TabWebViewPool(
            onSaveState = { id, bundle -> viewModel.saveWebViewState(id, bundle) },
            onDestroyed = { id -> viewModel.unmarkWebViewLive(id) }
        )
    }

    fun updateAdDocumentStartScript(webView: WebView) {
        adDocumentStartScripts.remove(webView)?.remove()
        if (!adBlockingEnabled || !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        val script = AdHideScript.withCustomFilters(customAdFilters, viewModel.adBlock.siteAllowlist())
        runCatching {
            adDocumentStartScripts[webView] = WebViewCompat.addDocumentStartJavaScript(
                webView,
                script,
                setOf("*")
            )
        }
    }
    val containerRef = remember { arrayOfNulls<FrameLayout>(1) }
    // O14: Bir önceki aktif sekme — çıkan sekmenin CSS kilidi bırakılsın
    val prevTabIdRef = remember { arrayOf(tabId) }

    DisposableEffect(activity) {
        if (activity == null) return@DisposableEffect onDispose { }
        val fileLauncher = activity.activityResultRegistry.register(
            "makay_file_pool",
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val cb = holder.filePathCallback
            holder.filePathCallback = null
            if (result.resultCode != Activity.RESULT_OK || result.data == null) {
                cb?.onReceiveValue(null)
                return@register
            }
            val data = result.data
            val uris = mutableListOf<Uri>()
            data?.data?.let { uris.add(it) }
            data?.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
            }
            cb?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        }
        val permLauncher = activity.activityResultRegistry.register(
            "makay_perm_pool",
            ActivityResultContracts.RequestMultiplePermissions()
        ) { granted ->
            val req = holder.pendingPermissionRequest
            holder.pendingPermissionRequest = null
            if (req != null) {
                // Yalnız Android izni gerçekten verilmiş kaynakları WebView'e aç.
                // Örneğin mikrofon izni varken kamera reddedilirse ses yine çalışabilir.
                val allowed = req.resources.filter { res ->
                    val permission = when (res) {
                        PermissionRequest.RESOURCE_VIDEO_CAPTURE -> Manifest.permission.CAMERA
                        PermissionRequest.RESOURCE_AUDIO_CAPTURE -> Manifest.permission.RECORD_AUDIO
                        else -> null
                    }
                    permission != null && ContextCompat.checkSelfPermission(
                        activity, permission
                    ) == PackageManager.PERMISSION_GRANTED
                }
                if (allowed.isNotEmpty()) {
                    req.grant(allowed.toTypedArray())
                } else {
                    req.deny()
                }
                val deniedMic = req.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE) &&
                    ContextCompat.checkSelfPermission(
                        activity, Manifest.permission.RECORD_AUDIO
                    ) != PackageManager.PERMISSION_GRANTED
                val deniedCamera = req.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE) &&
                    ContextCompat.checkSelfPermission(
                        activity, Manifest.permission.CAMERA
                    ) != PackageManager.PERMISSION_GRANTED
                if ((deniedMic || deniedCamera) && !activity.isFinishing) {
                    val permissionName = when {
                        deniedMic && deniedCamera -> "mikrofon ve kamera"
                        deniedMic -> "mikrofon"
                        else -> "kamera"
                    }
                    android.app.AlertDialog.Builder(activity)
                        .setTitle("Cihaz izni gerekli")
                        .setMessage(
                            "Sesli arama veya görüşme için Makay Browser'ın $permissionName " +
                                "iznini açın. İzni uygulama ayarlarından yönetebilirsiniz."
                        )
                        .setPositiveButton("Ayarları aç") { _, _ ->
                            runCatching {
                                activity.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${activity.packageName}")
                                    )
                                )
                            }
                        }
                        .setNegativeButton("Kapat", null)
                        .show()
                }
            }
            val geoCb = holder.geoCallback
            val geoOrigin = holder.geoOrigin
            if (geoCb != null) {
                holder.geoCallback = null
                holder.geoOrigin = null
                val fine = granted[Manifest.permission.ACCESS_FINE_LOCATION] == true
                val coarse = granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                if (fine || coarse) {
                    android.app.AlertDialog.Builder(activity)
                        .setTitle("Konum izni")
                        .setMessage(
                            "${geoOrigin ?: "Bu site"} konumunuzu kullanmak istiyor. " +
                                "İzin vermezseniz konum paylaşılmaz."
                        )
                        .setPositiveButton("İzin ver") { _, _ ->
                            geoCb.invoke(geoOrigin, true, false)
                        }
                        .setNegativeButton("Reddet") { _, _ ->
                            geoCb.invoke(geoOrigin, false, false)
                        }
                        .setOnCancelListener { geoCb.invoke(geoOrigin, false, false) }
                        .show()
                } else {
                    geoCb.invoke(geoOrigin, false, false)
                }
            }
        }
        holder.fileLauncher = fileLauncher
        holder.permLauncher = permLauncher
        onDispose {
            holder.fullscreenController?.hide()
            holder.fullscreenController = null
            viewModel.hideVideoFullscreen = null
            viewModel.setVideoFullscreen(false)
            viewModel.setVideoPlaying(false)
            holder.dismissOauthPopup()
            viewModel.setOauthOverlayVisible(false)
            // O9: destroy edilmiş WebView'e JS/geri tuşu gönderilmemesi için
            // referansı temizle (BrowserApp webRef'i null yapar).
            onWebViewReady(tabId, null)
            runCatching { fileLauncher.unregister() }
            runCatching { permLauncher.unregister() }
            pool.destroyAll()
            adDocumentStartScripts.values.forEach { runCatching { it.remove() } }
            adDocumentStartScripts.clear()
            bridges.clear()
            viewModel.clearLiveWebViews()
        }
    }

    fun ensureWebView(tab: String, initialUrl: String): WebView {
        pool.get(tab)?.let { return it }
        val bridge = bridges.getOrPut(tab) { MakayJsBridge(viewModel, tab) }
        val ctx = context
        // shouldInterceptRequest runs off the UI thread; never query WebView properties there.
        val currentPageUrl = AtomicReference(initialUrl)
        val web = WebView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.WHITE)
            // Samsung/Chromium gibi GPU katmanı — yazılım çizimi kaydırmayı dondurur
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isVerticalScrollBarEnabled = true
            overScrollMode = View.OVER_SCROLL_NEVER
            settings.javaScriptEnabled = javascriptEnabled
            settings.domStorageEnabled = true
            settings.databaseEnabled = false
            // Arama alanlarına yazılanlar otomatik doldurma kaydı olarak tutulmasın
            settings.saveFormData = false
            settings.loadsImagesAutomatically = !viewModel.prefs.dataSaver.value
            settings.mixedContentMode = mixedContentModeFor(viewModel)
            settings.setSupportMultipleWindows(true)
            // SSO (Google ile giriş) window.open gerektirir; spam onCreateWindow'da elenir.
            settings.javaScriptCanOpenWindowsAutomatically = true
            // Video sesli başlasın; aksi halde siteler sessiz otomatik oynatmaya düşüyor
            settings.mediaPlaybackRequiresUserGesture = false
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.setGeolocationEnabled(true)
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.textZoom = textZoom.coerceIn(50, 200)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Yerel SafeBrowsing listesi + sistem WebView koruması (Samsung tarzı katman)
                settings.safeBrowsingEnabled = viewModel.prefs.safeBrowsing.value
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, allowThirdPartyCookies(viewModel))
            addJavascriptInterface(bridge, "MakayBridge")
            val passwordMessagesSupported = WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)
            if (passwordMessagesSupported) {
                WebViewCompat.addWebMessageListener(this, "MakayPasswordBridge", setOf("*")) {
                    sender, message, sourceOrigin, isMainFrame, _ ->
                    if (isMainFrame && viewModel.ui.value.activeTabId == tab &&
                        viewModel.acceptsPasswordBridge()
                    ) {
                        val origin = passwordOrigin(sourceOrigin.toString())
                        if (origin != null && origin == passwordOrigin(sender.url.orEmpty()) &&
                            origin == passwordOrigin(viewModel.activeTab()?.url.orEmpty())
                        ) {
                            val data = runCatching { message.data }.getOrNull()
                            if (data == "focus") viewModel.onPasswordFieldFocused()
                            else if (!data.isNullOrBlank()) viewModel.onLoginCaptured(data, origin)
                        }
                    }
                }
            }
            applyUa(desktopMode, defaultUa)
            // FAB için native kaydırma — JS→Kotlin köprüsü YOK (Samsung yolu)
            setOnScrollChangeListener { _, _, scrollY, _, _ ->
                if (viewModel.ui.value.activeTabId == tab) {
                    viewModel.onScrollY(scrollY)
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (viewModel.ui.value.activeTabId != tab) return
                    viewModel.onProgress(newProgress)
                }
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view == null) {
                        callback?.onCustomViewHidden()
                        return
                    }
                    val act = activity ?: run {
                        callback?.onCustomViewHidden()
                        return
                    }
                    val ctrl = holder.fullscreenController ?: VideoFullscreenController(act) { active ->
                        viewModel.setVideoFullscreen(active)
                        if (active) viewModel.setVideoPlaying(true)
                    }.also {
                        holder.fullscreenController = it
                        viewModel.hideVideoFullscreen = { it.hide() }
                    }
                    // Dokunma/z-sırası çakışmasın diye aktif WebView'i geçici gizle
                    ctrl.show(view, callback, webView = this@apply)
                }

                override fun onHideCustomView() {
                    holder.fullscreenController?.hide()
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    holder.filePathCallback?.onReceiveValue(null)
                    holder.filePathCallback = filePathCallback
                    val intent = fileChooserParams?.createIntent()
                        ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                        }
                    return try {
                        holder.fileLauncher?.launch(intent)
                        true
                    } catch (_: Exception) {
                        holder.filePathCallback = null
                        false
                    }
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    if (request == null) return
                    // D29: Yalnız tanınan kaynaklar (kamera/mikrofon) değerlendirilir;
                    // bilinmeyen/tanınmayan türler onaysız GRANT edilmiyor.
                    val allowed = request.resources.filter { res ->
                        res == PermissionRequest.RESOURCE_VIDEO_CAPTURE ||
                            res == PermissionRequest.RESOURCE_AUDIO_CAPTURE
                    }
                    if (allowed.isEmpty()) {
                        request.deny()
                        return
                    }
                    val needed = mutableListOf<String>()
                    allowed.forEach { res ->
                        when (res) {
                            PermissionRequest.RESOURCE_VIDEO_CAPTURE ->
                                needed += Manifest.permission.CAMERA
                            PermissionRequest.RESOURCE_AUDIO_CAPTURE ->
                                needed += Manifest.permission.RECORD_AUDIO
                        }
                    }
                    val missing = needed.filter {
                        ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED
                    }
                    if (missing.isEmpty()) {
                        request.grant(allowed.toTypedArray())
                    } else {
                        holder.pendingPermissionRequest = request
                        holder.permLauncher?.launch(missing.toTypedArray())
                            ?: request.deny()
                    }
                }

                override fun onGeolocationPermissionsShowPrompt(
                    origin: String?,
                    callback: GeolocationPermissions.Callback?
                ) {
                    val act = activity
                    if (act == null) {
                        callback?.invoke(origin, false, false)
                        return
                    }
                    val fine = ContextCompat.checkSelfPermission(
                        ctx, Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val coarse = ContextCompat.checkSelfPermission(
                        ctx, Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    // KVKK: OS izni olsa bile site bazlı onay (Samsung Internet benzeri)
                    fun askSite() {
                        android.app.AlertDialog.Builder(act)
                            .setTitle("Konum izni")
                            .setMessage(
                                "${origin ?: "Bu site"} konumunuzu kullanmak istiyor. " +
                                    "İzin vermezseniz konum paylaşılmaz."
                            )
                            .setPositiveButton("İzin ver") { _, _ ->
                                callback?.invoke(origin, true, false)
                            }
                            .setNegativeButton("Reddet") { _, _ ->
                                callback?.invoke(origin, false, false)
                            }
                            .setOnCancelListener {
                                callback?.invoke(origin, false, false)
                            }
                            .show()
                    }
                    if (fine || coarse) {
                        askSite()
                    } else {
                        holder.geoCallback = callback
                        holder.geoOrigin = origin
                        holder.permLauncher?.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        ) ?: callback?.invoke(origin, false, false)
                    }
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?
                ): Boolean {
                    if (holder.blockPopups && !isUserGesture) return false
                    val parent = view ?: return false
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    val root = containerRef[0]
                        ?: (parent.parent as? FrameLayout)
                        ?: return false

                    // Samsung Internet modeli: site (opener) yerinde, Google alt pencerede,
                    // ortak CookieManager profili, bitince siteye dönüş.
                    holder.oauthReturnUrl = parent.url?.takeIf {
                        it.startsWith("http") && !BrowserOauthFlow.isAuthOrAccountUrl(it)
                    }
                    holder.dismissOauthPopup()
                    val host = holder.ensurePopupHost(root)

                    /**
                     * @param callbackUrl Popup siteye (code/token ile) döndüyse bu URL ana sekmede açılır.
                     * @param fromUserCancel Kullanıcı X ile kapattıysa true.
                     *
                     * Kritik: postMessage akışında parent.reload() YAPILMAZ — oturum JS’te kurulur;
                     * erken kapatma/yenileme “başarılı görünüp giriş olmaması”na yol açıyordu.
                     */
                    fun finishOauth(callbackUrl: String?, fromUserCancel: Boolean = false) {
                        parent.post {
                            CookieManager.getInstance().flush()
                            if (!callbackUrl.isNullOrBlank()) {
                                parent.loadUrl(callbackUrl)
                            } else if (!fromUserCancel) {
                                // Google opener.postMessage + close yaptı; yenileme OTURUMU SİLER
                                parent.evaluateJavascript(
                                    """
                                    try {
                                      window.dispatchEvent(new Event('focus'));
                                      window.postMessage({ type: 'makay-oauth-done' }, '*');
                                    } catch (e) {}
                                    """.trimIndent(),
                                    null
                                )
                            }
                            holder.dismissOauthPopup()
                            viewModel.setOauthOverlayVisible(false)
                            // Ana WebView tekrar dokunma alsın
                            parent.isFocusable = true
                            parent.isFocusableInTouchMode = true
                            parent.requestFocus()
                            containerRef[0]?.let { root ->
                                parent.bringToFront()
                                holder.keepPopupHostOnTop(root)
                            }
                        }
                    }

                    val popup = WebView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(Color.WHITE)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        // Ana WebView ile aynı güvenlik ayarları: form kaydı tutma,
                        // yerel dosya erişimi yok, sistem korumalı taraması açık.
                        settings.saveFormData = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.safeBrowsingEnabled = viewModel.prefs.safeBrowsing.value
                        settings.setSupportMultipleWindows(false)
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.userAgentString = chromeLikeUa(defaultUa, desktopMode)
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        isFocusable = true
                        isFocusableInTouchMode = true
                        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                        scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
                        isVerticalScrollBarEnabled = true
                        isHorizontalScrollBarEnabled = false
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webChromeClient = object : WebChromeClient() {
                            override fun onCloseWindow(window: WebView?) {
                                // postMessage zaten gönderilmiş olmalı — sadece kapat, yenileme
                                finishOauth(callbackUrl = null, fromUserCancel = false)
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            private var authStarted = false
                            private var sawLoginUi = false

                            private fun handleNav(u: String): Boolean {
                                if (u.isBlank()) return false
                                if (u.startsWith("about:", true) && !authStarted) return false
                                // Sponsor video / banner CTA'sı yeni pencere açıyorsa kes
                                if (viewModel.isGamblingAdUrl(u)) {
                                    viewModel.reportGamblingAdBlocked()
                                    // 1c: Engellenen navigasyonla baş başa beyaz popup
                                    // tuzağı oluşuyordu — popup kapatılsın, site yerinde kalsın.
                                    finishOauth(callbackUrl = null, fromUserCancel = true)
                                    return true
                                }
                                if (BrowserOauthFlow.isAuthOrAccountUrl(u)) {
                                    authStarted = true
                                    return false
                                }
                                // Bitiş sayfası (gsi/status, about:blank): JS'in postMessage
                                // çalışması için WebView'i yaşat — kapatma onCloseWindow'da
                                if (authStarted &&
                                    BrowserOauthFlow.isCompletionPage(u, authStarted = true)
                                ) {
                                    return false
                                }
                                if (handleNonHttpUrl(ctx, this@apply, u)) return true
                                val back = BrowserOauthFlow.resolveReturnToSite(
                                    openerUrl = holder.oauthReturnUrl ?: parent.url.orEmpty(),
                                    popupUrl = u
                                )
                                if (back != null) {
                                    finishOauth(callbackUrl = back)
                                    return true
                                }
                                return false
                            }

                            override fun shouldOverrideUrlLoading(
                                v: WebView?,
                                request: WebResourceRequest?
                            ): Boolean = handleNav(request?.url?.toString().orEmpty())

                            override fun onPageStarted(v: WebView?, pageUrl: String?, favicon: Bitmap?) {
                                val u = pageUrl.orEmpty()
                                if (u.isNotBlank()) handleNav(u)
                            }

                            override fun onPageFinished(v: WebView?, pageUrl: String?) {
                                val u = pageUrl.orEmpty()
                                CookieManager.getInstance().flush()
                                if (handleNav(u)) return
                                // Tamamlanma sayfasında Google'a postMessage + close için süre ver
                                if (authStarted && sawLoginUi &&
                                    BrowserOauthFlow.isCompletionPage(u, authStarted = true)
                                ) {
                                    v?.postDelayed({
                                        // Hâlâ açıksa (close gelmediyse) nazikçe kapat — yenilemeden
                                        if (holder.popupWebView === v) {
                                            finishOauth(callbackUrl = null)
                                        }
                                    }, 1500)
                                    return
                                }
                                if (!BrowserOauthFlow.isAuthOrAccountUrl(u)) return
                                v?.evaluateJavascript(LOGIN_UI_PROBE) { result ->
                                    if (result?.contains("ui") == true) sawLoginUi = true
                                }
                            }
                        }
                    }

                    holder.attachOauthPopup(host, popup, onClose = {
                        finishOauth(callbackUrl = null, fromUserCancel = true)
                    })
                    viewModel.setOauthOverlayVisible(true)
                    popup.requestFocus()
                    transport.webView = popup
                    resultMsg.sendToTarget()
                    return true
                }

                override fun onCloseWindow(window: WebView?) {
                    if (window != null && window === holder.popupWebView) {
                        holder.dismissOauthPopup()
                    } else {
                        destroyQuietly(window)
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                override fun onReceivedError(
                    view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?
                ) {
                    if (request?.isForMainFrame != true || viewModel.ui.value.activeTabId != tab) return
                    viewModel.reportPageLoadError(error?.description?.toString()?.takeIf { it.isNotBlank() }
                        ?: "Sayfa yüklenemedi. Bağlantınızı kontrol edip yeniden deneyin.")
                }

                override fun onReceivedHttpError(
                    view: WebView?, request: WebResourceRequest?, response: WebResourceResponse?
                ) {
                    if (request?.isForMainFrame != true || viewModel.ui.value.activeTabId != tab) return
                    val code = response?.statusCode ?: return
                    if (code >= 400) viewModel.reportPageLoadError("Site HTTP $code hatası döndürdü.")
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: android.webkit.RenderProcessGoneDetail?
                ): Boolean {
                    pool.discard(tab)
                    if (viewModel.ui.value.activeTabId == tab) {
                        viewModel.snackMessage("Sayfa motoru beklenmedik biçimde kapandı; sekme yenileniyor")
                        viewModel.navReload()
                    }
                    return true
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val raw = request?.url?.toString().orEmpty()
                    // Sayfa içindeki reklam yönlendirmeleri (özellikle video üstü
                    // sponsor katmanları) ana çerçeveye geçebilir; alt kaynak engeli
                    // bunları yakalayamaz. Adres çubuğundan açılan bilinçli gezinme
                    // bu callback'e düşmediğinden kullanıcı isteği etkilenmez.
                    if (request?.isForMainFrame == true && viewModel.isGamblingAdUrl(raw)) {
                        viewModel.reportGamblingAdBlocked()
                        return true
                    }
                    if (handleNonHttpUrl(ctx, view, raw)) return true
                    if (raw.startsWith("http", true) || raw.startsWith("about:", true) ||
                        raw.startsWith("data:", true) || raw.startsWith("blob:", true)
                    ) {
                        val u = if (
                            request?.isForMainFrame == true &&
                            viewModel.prefs.trackingProtection.value != TrackingProtection.OFF
                        ) UrlUtils.stripTrackingParams(raw) else raw
                        if (viewModel.prefs.safeBrowsing.value &&
                            SafeBrowsing.isDangerous(u) &&
                            !viewModel.isUnsafeAllowed(u)
                        ) {
                            viewModel.warnUnsafeUrl(u)
                            return true
                        }
                        if (u != raw && request?.isForMainFrame == true) {
                            view?.loadUrl(u, privacyHeaders(viewModel))
                            return true
                        }
                        return false
                    }
                    return runCatching {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(raw)))
                        true
                    }.getOrDefault(true)
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val u = request?.url?.toString() ?: return null
                    if (viewModel.shouldBlockRequest(u, request.isForMainFrame, currentPageUrl.get())) {
                        if (request.isForMainFrame) {
                            // Ana çerçeve engeli: boş 200 gövde beyaz sayfaya yol
                            // açıyordu — engelleme sayfası + log (tetikleyici tanınsın).
                            return WebResourceResponse(
                                "text/html",
                                "utf-8",
                                ByteArrayInputStream(MAIN_FRAME_BLOCKED_HTML.toByteArray(Charsets.UTF_8))
                            )
                        }
                        // Reklam isteğini başarılı 200 + boş gövde gibi gösterme.
                        // Bazı VAST/IMA oynatıcıları bu durumda yanıt bekleyip içerik
                        // videosuna geçemiyor; 403 reklam isteğinin başarısız olduğunu
                        // bildirerek oynatıcının hata/fallback yolunu çalıştırır.
                        return WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            403,
                            "Blocked by Makay Browser",
                            emptyMap(),
                            EmptyBodyStream()
                        )
                    }
                    return null
                }

                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?
                ) {
                    viewModel.warnSsl(error?.url.orEmpty())
                    handler?.cancel()
                }

                override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                    val u = pageUrl.orEmpty()
                    currentPageUrl.set(u)
                    // FedCM erken; lazy-video yalnızca sayfa bitince (kaydırma jank'ı olmasın)
                    view?.evaluateJavascript(PageBridgeScript.ssoAssist(), null)
                    if (viewModel.ui.value.activeTabId != tab) {
                        // O1: Arka planda başlayan sayfa — o sekmenin durumu güncellensin
                        viewModel.onPageStartedBackground(tab, u)
                        return
                    }
                    if (viewModel.prefs.safeBrowsing.value &&
                        SafeBrowsing.isDangerous(u) &&
                        !viewModel.isUnsafeAllowed(u)
                    ) {
                        view?.stopLoading()
                        viewModel.warnUnsafeUrl(u)
                        return
                    }
                    viewModel.onPageStarted(u)
                }

                override fun onPageCommitVisible(view: WebView?, url: String?) {
                    applySubscriptionFilters(view, url)
                }

                private fun applySubscriptionFilters(view: WebView?, url: String?) {
                    if (!viewModel.prefs.adBlock.value) return
                    val script = viewModel.adBlock.subscriptionCosmeticScript(url.orEmpty()) ?: return
                    view?.evaluateJavascript(script, null)
                }

                override fun onPageFinished(view: WebView?, pageUrl: String?) {
                    applySubscriptionFilters(view, pageUrl)
                    val finishedUrl = pageUrl.orEmpty()
                    if (isAuthOrAccountUrl(finishedUrl)) {
                        CookieManager.getInstance().flush()
                    }
                    // Aynı sekmede Google tamamlandıysa / beyaz sayfa → siteye dön
                    if (view != null && recoverMainFrameOauth(view, finishedUrl, holder)) {
                        return
                    }
                    if (view != null && isAuthOrAccountUrl(finishedUrl)) {
                        view.evaluateJavascript(BLANK_PAGE_PROBE) { result ->
                            if (result?.contains("empty") != true) return@evaluateJavascript
                            view.postDelayed({
                                if (view.url?.let { isAuthOrAccountUrl(it) } == true) {
                                    recoverMainFrameOauth(view, view.url.orEmpty(), holder)
                                }
                            }, 1200)
                        }
                    }
                    if (viewModel.ui.value.activeTabId != tab) {
                        // O1: Arka planda biten sayfa — `isLoading` kapatılmazsa
                        // geri dönülen sekmede ilerleme çubuğu sonsuza kadar donuyordu.
                        viewModel.onPageFinishedBackground(tab)
                        return
                    }
                    viewModel.onPageFinished(
                        url = finishedUrl,
                        title = view?.title.orEmpty(),
                        canBack = view?.canGoBack() == true,
                        canForward = view?.canGoForward() == true
                    )
                    viewModel.onSiteCertificate(view?.certificate.toSiteInfo())
                    val capture = passwordMessagesSupported && viewModel.acceptsPasswordBridge()
                    val delayMs = viewModel.prefs.videoAutoplayDelaySec.value.coerceIn(0, 5) * 1000
                    val adHide = viewModel.prefs.adBlock.value &&
                        !viewModel.activeSiteAdBlockingDisabled()
                    view?.evaluateJavascript(
                        PageBridgeScript.watchers(
                            capture, delayMs, adHide,
                            viewModel.prefs.trackingProtection.value != TrackingProtection.OFF,
                            viewModel.prefs.customAdFilters.value,
                            viewModel.prefs.videoSoundOn.value
                        ),
                        null
                    )
                }

                override fun doUpdateVisitedHistory(
                    view: WebView?,
                    pageUrl: String?,
                    isReload: Boolean
                ) {
                    val u = pageUrl.orEmpty()
                    if (u.startsWith("http") && !isAuthOrAccountUrl(u)) {
                        holder.oauthReturnUrl = u
                    }
                    if (viewModel.ui.value.activeTabId != tab) {
                        // O1: Arka planda gezinme — geri/ileri bayrağı o sekmede güncellensin
                        viewModel.onNavigationStateBackground(
                            tab,
                            view?.canGoBack() == true,
                            view?.canGoForward() == true
                        )
                        return
                    }
                    viewModel.onNavigationState(
                        canBack = view?.canGoBack() == true,
                        canForward = view?.canGoForward() == true
                    )
                }
            }

            setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
                if (!URLUtil.isNetworkUrl(downloadUrl)) {
                    viewModel.snackMessage("Bu indirme bağlantısı desteklenmiyor")
                    return@setDownloadListener
                }
                if (viewModel.prefs.safeBrowsing.value && SafeBrowsing.isDangerous(downloadUrl) &&
                    !viewModel.isUnsafeAllowed(downloadUrl)
                ) {
                    viewModel.warnUnsafeUrl(downloadUrl)
                    return@setDownloadListener
                }
                viewModel.downloadUrl(downloadUrl, userAgent, contentDisposition, mimeType, this.url)
            }

            setOnLongClickListener { v ->
                val hit = (v as? WebView)?.hitTestResult ?: return@setOnLongClickListener false
                when (hit.type) {
                    WebView.HitTestResult.SRC_ANCHOR_TYPE,
                    WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                        val extra = hit.extra.orEmpty()
                        if (extra.isNotBlank()) {
                            viewModel.showLinkContext(
                                url = extra,
                                isImage = hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                            )
                            true
                        } else false
                    }
                    WebView.HitTestResult.IMAGE_TYPE -> {
                        val extra = hit.extra.orEmpty()
                        if (extra.isNotBlank()) {
                            viewModel.showLinkContext(url = extra, isImage = true)
                            true
                        } else false
                    }
                    else -> false
                }
            }

            // Kuralların ana belge açıldıktan sonra değil, reklam iframe'leri de
            // dahil her çerçevede ilk script'ten önce hazır olması için.
            updateAdDocumentStartScript(this)

            val restored = viewModel.takeWebViewState(tab)
            if (restored != null && restoreState(restored) != null) {
                // Bundle / LRU evict sonrası geçmiş
            } else if (initialUrl.isNotBlank()) {
                loadUrl(initialUrl)
                freshLoadUrls[tab] = initialUrl
            }
        }
        pool.put(tab, web)
        viewModel.markWebViewLive(tab)
        return web
    }

    // Ayarlar yalnızca değişince uygulansın — her Compose geçişinde UA/cookie/showOnly jank yapar
    val applied = remember {
        object {
            var tabId: String? = null
            var js: Boolean? = null
            var dataSaver: Boolean? = null
            var zoom: Int? = null
            var desktop: Boolean? = null
            var blockPopups: Boolean? = null
            var thirdParty: Boolean? = null
            var mixed: Int? = null
            var readyWv: WebView? = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            FrameLayout(ctx).also { containerRef[0] = it }
        },
        update = { container ->
            containerRef[0] = container
            pool.destroyMissing(openTabIds)
            // D6: Kapatılan sekmelerin köprü nesneleri haritada kalmasın
            bridges.keys.retainAll(openTabIds)
            freshLoadUrls.keys.retainAll(openTabIds)
            val wv = ensureWebView(tabId, url)
            val dataSaverOn = viewModel.prefs.dataSaver.value
            val allow3p = allowThirdPartyCookies(viewModel)
            val mixedMode = mixedContentModeFor(viewModel)
            if (applied.js != javascriptEnabled) {
                wv.settings.javaScriptEnabled = javascriptEnabled
                applied.js = javascriptEnabled
            }
            wv.settings.javaScriptCanOpenWindowsAutomatically = true
            wv.settings.setSupportMultipleWindows(true)
            if (applied.mixed != mixedMode) {
                wv.settings.mixedContentMode = mixedMode
                applied.mixed = mixedMode
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                wv.settings.safeBrowsingEnabled = viewModel.prefs.safeBrowsing.value
            }
            if (applied.dataSaver != dataSaverOn) {
                wv.settings.loadsImagesAutomatically = !dataSaverOn
                applied.dataSaver = dataSaverOn
            }
            val zoom = textZoom.coerceIn(50, 200)
            if (applied.zoom != zoom) {
                wv.settings.textZoom = zoom
                applied.zoom = zoom
            }
            holder.blockPopups = blockPopups
            applied.blockPopups = blockPopups
            if (applied.thirdParty != allow3p) {
                CookieManager.getInstance().setAcceptThirdPartyCookies(wv, allow3p)
                applied.thirdParty = allow3p
            }
            if (applied.desktop != desktopMode) {
                wv.applyUa(desktopMode, defaultUa)
                applied.desktop = desktopMode
            }
            if (applied.tabId != tabId) {
                pool.showOnly(container, tabId)
                applied.tabId = tabId
            } else {
                // Aynı sekme: yalnızca görünürlük doğrula (ağır destroy/reparent yok)
                if (wv.parent !== container) {
                    pool.showOnly(container, tabId)
                }
            }
            holder.keepPopupHostOnTop(container)
            if (applied.readyWv !== wv) {
                applied.readyWv = wv
                onWebViewReady(tabId, wv)
            }
        }
    )

    // Sekmeler ekranı açılınca aktif sekmenin önizlemesini tazele
    LaunchedEffect(Unit) {
        viewModel.ui.map { it.sheet == BrowserSheet.Tabs }
            .distinctUntilChanged()
            .collect { open ->
                if (open) {
                    val active = viewModel.ui.value.activeTabId
                    captureTabThumbnail(viewModel, active, pool.get(active))
                }
            }
    }

    LaunchedEffect(openTabIds) {
        pool.destroyMissing(openTabIds)
        val liveViews = pool.all().toSet()
        adDocumentStartScripts.keys.filter { it !in liveViews }.toList().forEach { stale ->
            adDocumentStartScripts.remove(stale)?.let { runCatching { it.remove() } }
        }
        val staleLive = viewModel.liveWebViewIds() - openTabIds
        staleLive.forEach { viewModel.unmarkWebViewLive(it) }
    }

    LaunchedEffect(customAdFilters, adBlockingEnabled, reloadToken, tabId) {
        pool.all().forEach(::updateAdDocumentStartScript)
    }

    LaunchedEffect(tabId) {
        // O14: Sekme değişiminde çıkan sekmenin CSS tam ekran kilidini bırak
        // (html/body overflow + video konumu o belgede kilitli kalıyordu).
        val prevTab = prevTabIdRef[0]
        prevTabIdRef[0] = tabId
        if (prevTab != tabId) {
            captureTabThumbnail(viewModel, prevTab, pool.get(prevTab))
            pool.get(prevTab)?.let { old ->
                old.evaluateJavascript(VideoFullscreenController.EXIT_FULLSCREEN_JS, null)
                runCatching { old.invalidate(); old.requestLayout() }
            }
        }
        holder.dismissOauthPopup()
        viewModel.setOauthOverlayVisible(false)
        val container = containerRef[0] ?: return@LaunchedEffect
        val wv = ensureWebView(tabId, url)
        pool.showOnly(container, tabId)
        holder.keepPopupHostOnTop(container)
        onWebViewReady(tabId, wv)
    }

    LaunchedEffect(reloadToken, pendingLoadUrl, tabId) {
        val wv = pool.get(tabId) ?: return@LaunchedEffect
        val target = pendingLoadUrl
        if (!target.isNullOrBlank()) {
            // D4: WebView oluşturulurken aynı URL zaten yüklenmişti — tekrar atma
            val fresh = freshLoadUrls.remove(tabId)
            if (fresh != null && (fresh == target || fresh == UrlUtils.stripTrackingParams(target))) {
                onConsumeLoad()
                return@LaunchedEffect
            }
            if (viewModel.prefs.safeBrowsing.value &&
                SafeBrowsing.isDangerous(target) &&
                !viewModel.isUnsafeAllowed(target)
            ) {
                viewModel.warnUnsafeUrl(target)
                onConsumeLoad()
            } else {
                val cleaned = if (viewModel.prefs.trackingProtection.value != TrackingProtection.OFF) {
                    UrlUtils.stripTrackingParams(target)
                } else target
                wv.loadUrl(cleaned, privacyHeaders(viewModel))
                onConsumeLoad()
            }
        }
    }

    // O17: Geçmiş DB'si temizlenince canlı WebView'lerin geri/ileri listesi de
    // temizlenir — aksi halde "Geri" eski sayfalara gidiyordu.
    val clearHistoryToken by viewModel.webClearHistoryToken.collectAsState()
    LaunchedEffect(clearHistoryToken) {
        if (clearHistoryToken == 0L) return@LaunchedEffect
        pool.all().forEach { w -> runCatching { w.clearHistory() } }
    }

    // 1c: Geri tuşu açık popup'ı kapatsın — engellenen navigasyonda beyaz
    // popup tuzağı oluşuyordu; X düğmesiyle aynı finishOauth akışı çalışır.
    val oauthDismissToken by viewModel.oauthDismissToken.collectAsState()
    LaunchedEffect(oauthDismissToken) {
        if (oauthDismissToken == 0L) return@LaunchedEffect
        val onClose = holder.popupOnClose
        if (onClose != null) {
            onClose()
        } else if (holder.popupWebView != null) {
            holder.dismissOauthPopup()
            viewModel.setOauthOverlayVisible(false)
        }
    }

    LaunchedEffect(pendingNav, pendingNavToken, tabId) {
        val nav = pendingNav ?: return@LaunchedEffect
        val wv = pool.get(tabId) ?: return@LaunchedEffect
        when (nav) {
            "back" -> if (wv.canGoBack()) wv.goBack()
            "forward" -> if (wv.canGoForward()) wv.goForward()
            "reload" -> wv.reload()
        }
        onConsumeNav()
    }

    LaunchedEffect(pendingJs, tabId) {
        val js = pendingJs ?: return@LaunchedEffect
        val wv = pool.get(tabId) ?: return@LaunchedEffect
        wv.evaluateJavascript(js) { result ->
            viewModel.onJsEvalResult(result)
        }
        onConsumeJs()
    }

    // O2: Yardımcı script'ler ayrı kanaldan — kullanıcı isteği pendingJs'ini ezmez,
    // sonuçları da asistan/kayıt yönlendiricisine gitmez (callback yok).
    LaunchedEffect(pendingHelperJs, tabId) {
        val js = pendingHelperJs ?: return@LaunchedEffect
        val wv = pool.get(tabId) ?: return@LaunchedEffect
        wv.evaluateJavascript(js, null)
        onConsumeHelperJs()
    }

    LaunchedEffect(pendingFind, tabId) {
        val q = pendingFind ?: return@LaunchedEffect
        pool.get(tabId)?.findAllAsync(q)
        onConsumeFind()
    }

    LaunchedEffect(pendingFindNav, pendingFindNavToken, tabId) {
        val nav = pendingFindNav ?: return@LaunchedEffect
        val wv = pool.get(tabId) ?: return@LaunchedEffect
        when (nav) {
            "next" -> wv.findNext(true)
            "prev" -> wv.findNext(false)
            "clear" -> wv.clearMatches()
        }
        onConsumeFindNav()
    }

    LaunchedEffect(pendingScroll, tabId) {
        val dest = pendingScroll ?: return@LaunchedEffect
        val wv = pool.get(tabId) ?: return@LaunchedEffect
        when (dest) {
            "top" -> wv.evaluateJavascript("window.scrollTo({top:0,behavior:'smooth'})", null)
            "bottom" -> wv.evaluateJavascript(
                "window.scrollTo({top:document.body.scrollHeight,behavior:'smooth'})",
                null
            )
        }
        onConsumeScroll()
    }
}

private class WebViewChromeBridge {
    var filePathCallback: ValueCallback<Array<Uri>>? = null
    var pendingPermissionRequest: PermissionRequest? = null
    var fileLauncher: androidx.activity.result.ActivityResultLauncher<Intent>? = null
    var permLauncher: androidx.activity.result.ActivityResultLauncher<Array<String>>? = null
    var geoCallback: GeolocationPermissions.Callback? = null
    var geoOrigin: String? = null
    var popupHost: FrameLayout? = null
    var popupWebView: WebView? = null
    /** 1c: Geri tuşu popup'ı X düğmesi gibi kapatabilsin (finishOauth akışı). */
    var popupOnClose: (() -> Unit)? = null
    var fullscreenController: VideoFullscreenController? = null
    @Volatile var blockPopups: Boolean = true
    /** Google SSO öncesi site URL'si — tamamlanamazsa geri dönüş */
    @Volatile var oauthReturnUrl: String? = null

    fun ensurePopupHost(root: FrameLayout): FrameLayout {
        val existing = popupHost
        if (existing != null) {
            if (existing.parent !== root) {
                (existing.parent as? ViewGroup)?.removeView(existing)
                root.addView(
                    existing,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
            existing.visibility = View.VISIBLE
            existing.bringToFront()
            existing.elevation = 32f
            return existing
        }
        val host = FrameLayout(root.context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.WHITE)
            elevation = 32f
            tag = POPUP_HOST_TAG
        }
        root.addView(host)
        host.bringToFront()
        popupHost = host
        return host
    }

    fun keepPopupHostOnTop(root: FrameLayout) {
        val host = popupHost ?: return
        if (host.parent !== root) {
            (host.parent as? ViewGroup)?.removeView(host)
            root.addView(
                host,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        if (host.visibility == View.VISIBLE) {
            host.bringToFront()
            host.elevation = 32f
        }
    }

    fun attachOauthPopup(host: FrameLayout, popup: WebView, onClose: () -> Unit) {
        host.removeAllViews()
        host.isClickable = true
        host.isFocusable = true
        val bar = LinearLayout(host.context).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#F5F5F5"))
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(host, 8), dp(host, 4), dp(host, 4), dp(host, 4))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(host, 48)
            )
            val title = TextView(host.context).apply {
                text = "Google ile giriş"
                setTextColor(Color.parseColor("#202124"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val close = ImageButton(host.context).apply {
                setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
                setBackgroundColor(Color.TRANSPARENT)
                contentDescription = "Kapat"
                setOnClickListener { onClose() }
            }
            addView(title)
            addView(close)
        }
        // LinearLayout: üst çubuk + kaydırılabilir WebView (FrameLayout topMargin
        // bazı cihazlarda dokunma/scroll’u bozuyordu)
        val column = LinearLayout(host.context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(bar)
            addView(
                popup,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            )
        }
        host.addView(column)
        host.visibility = View.VISIBLE
        host.elevation = 32f
        host.bringToFront()
        popupWebView = popup
        popupOnClose = onClose
    }

    fun dismissOauthPopup() {
        val popup = popupWebView
        popupWebView = null
        popupOnClose = null
        runCatching {
            popup?.stopLoading()
            (popup?.parent as? ViewGroup)?.removeView(popup)
            popup?.destroy()
        }
        popupHost?.let { host ->
            host.removeAllViews()
            host.visibility = View.GONE
            host.isClickable = false
            host.isFocusable = false
            host.elevation = 0f
            // Dokunmayı yutmasın diye hiyerarşiden tamamen çıkar
            (host.parent as? ViewGroup)?.removeView(host)
        }
        popupHost = null
    }

    private fun dp(host: View, value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            host.resources.displayMetrics
        ).toInt()
}

private const val POPUP_HOST_TAG = "makay_oauth_popup_host"

/** Paylaşılan boş gövde — ByteArray(0) tahsisini önler */
private class EmptyBodyStream : InputStream() {
    override fun read(): Int = -1
    override fun read(b: ByteArray, off: Int, len: Int): Int = -1
    override fun available(): Int = 0
    override fun close() = Unit
}

/**
 * Google popup: 'ui' = mail/şifre formu var, 'empty' = boş bitiş, 'ok' = içerik var.
 * İlk yüklemede boşken kapatmamak için önce 'ui' beklenir.
 */
private val LOGIN_UI_PROBE = """
    (function(){
      try {
        var b = document.body;
        if (!b) return 'empty';
        var n = (b.querySelectorAll('input[type=email],input[type=password],input[name=identifier],input[name=password],form').length) | 0;
        if (n > 0) return 'ui';
        var t = (b.innerText || '').replace(/\s+/g, ' ').trim();
        if (t.length < 24 && (b.innerHTML || '').length < 400) return 'empty';
        return 'ok';
      } catch (e) { return 'ok'; }
    })();
""".trimIndent()

/** Ana sekme kurtarma için eski boş sayfa probe */
private val BLANK_PAGE_PROBE = LOGIN_UI_PROBE

/** Sekme kartı için sayfanın küçük görüntüsünü alır (Samsung sekme önizlemesi). */
private fun captureTabThumbnail(viewModel: BrowserViewModel, tabId: String, wv: WebView?) {
    if (wv == null || wv.width <= 0 || wv.height <= 0) return
    val targetW = 300
    val scale = targetW / wv.width.toFloat()
    val targetH = (wv.height * scale).toInt().coerceAtLeast(1)
    runCatching {
        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565)
        Canvas(bmp).apply {
            drawColor(Color.WHITE)
            scale(scale, scale)
            wv.draw(this)
        }
        viewModel.setTabThumbnail(tabId, bmp)
    }
}

private fun destroyQuietly(webView: WebView?) {
    if (webView == null) return
    runCatching {
        webView.stopLoading()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
    }
}

private fun isOauthCompletionPage(url: String): Boolean = BrowserOauthFlow.isCompletionPage(url)

private fun isAuthOrAccountUrl(url: String): Boolean = BrowserOauthFlow.isAuthOrAccountUrl(url)

private fun extractOAuthContinueTarget(url: String): String? = BrowserOauthFlow.extractContinueTarget(url)

/** Ana sekmede SSO beyaz sayfada kaldıysa siteye dön (Samsung: pencere kapanınca asıl sayfa) */
private fun recoverMainFrameOauth(
    view: WebView,
    pageUrl: String,
    holder: WebViewChromeBridge
): Boolean {
    val stuck = BrowserOauthFlow.isCompletionPage(pageUrl) ||
        (BrowserOauthFlow.isAuthOrAccountUrl(pageUrl) && (
            "/gsi/" in pageUrl.lowercase() || "oauth2/close" in pageUrl.lowercase()
            ))
    if (!stuck) return false

    BrowserOauthFlow.extractContinueTarget(pageUrl)
        ?.takeIf { !BrowserOauthFlow.isAuthOrAccountUrl(it) }
        ?.let { cont ->
            view.post { view.loadUrl(cont) }
            return true
        }
    val ret = holder.oauthReturnUrl?.takeIf {
        it.startsWith("http") && !BrowserOauthFlow.isAuthOrAccountUrl(it)
    }
    view.post {
        when {
            navigateBackToNonAuth(view) -> Unit
            ret != null -> view.loadUrl(ret)
            view.canGoBack() -> view.goBack()
        }
    }
    return true
}

private fun navigateBackToNonAuth(view: WebView): Boolean {
    val list = view.copyBackForwardList() ?: return false
    val cur = list.currentIndex
    if (cur <= 0) return false
    for (i in cur - 1 downTo 0) {
        val item = list.getItemAtIndex(i) ?: continue
        val u = item.url ?: continue
        if (u.startsWith("http") && !BrowserOauthFlow.isAuthOrAccountUrl(u)) {
            repeat(cur - i) { if (view.canGoBack()) view.goBack() }
            return true
        }
    }
    return false
}

private fun allowThirdPartyCookies(viewModel: BrowserViewModel): Boolean =
    when (viewModel.prefs.trackingProtection.value) {
        // Dengeli'de çerezler açık kalır; aksi halde Google/SSO boş beyaz sayfada kalır.
        // OAuth popup WebView'de ayrıca true zorlanır.
        TrackingProtection.STRICT -> false
        TrackingProtection.OFF, TrackingProtection.BALANCED -> true
    }

private fun mixedContentModeFor(viewModel: BrowserViewModel): Int =
    when (viewModel.prefs.trackingProtection.value) {
        TrackingProtection.STRICT -> WebSettings.MIXED_CONTENT_NEVER_ALLOW
        else -> WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    }

/** DNT / GPC — ana navigasyonda (WebView alt istek başlıklarına sınırlı etki). */
private fun privacyHeaders(viewModel: BrowserViewModel): Map<String, String> =
    if (viewModel.prefs.trackingProtection.value == TrackingProtection.OFF) emptyMap()
    else mapOf("DNT" to "1", "Sec-GPC" to "1")

private const val DESKTOP_CHROME_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

private const val MOBILE_CHROME_UA =
    "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

/**
 * Android WebView UA'sındaki "; wv)" işaretini kaldırır.
 * Google hesap girişi gömülü WebView'leri tespit edip oturumu boş sayfada bırakır.
 */
private fun chromeLikeUa(defaultUa: String, desktop: Boolean): String {
    if (desktop) return DESKTOP_CHROME_UA
    val cleaned = defaultUa
        .replace("; wv)", ")")
        .replace("; wv ", "; ")
        .replace(" Version/4.0", "")
    return if ("Chrome/" in cleaned) cleaned else MOBILE_CHROME_UA
}

private fun WebView.applyUa(desktop: Boolean, defaultUa: String) {
    settings.userAgentString = chromeLikeUa(defaultUa, desktop)
}

/**
 * intent:// ve özel şemalar. Google bazen intent ile uygulamaya yönlendirir;
 * yoksa browser_fallback_url ile WebView'de devam eder.
 */
private fun handleNonHttpUrl(ctx: android.content.Context, view: WebView?, url: String): Boolean {
    if (url.isBlank()) return false
    if (url.startsWith("http", true) || url.startsWith("about:", true) ||
        url.startsWith("data:", true) || url.startsWith("blob:", true)
    ) {
        return false
    }
    if (url.startsWith("intent:", true) || url.startsWith("android-app:", true)) {
        return runCatching {
            val intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
            val pm = ctx.packageManager
            if (intent.resolveActivity(pm) != null) {
                ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } else {
                val fallback = intent.getStringExtra("browser_fallback_url")
                    ?.takeIf { it.startsWith("http") }
                    ?: intent.getStringExtra("S.browser_fallback_url")
                        ?.takeIf { it.startsWith("http") }
                if (!fallback.isNullOrBlank()) {
                    view?.loadUrl(fallback)
                    true
                } else {
                    val pkg = intent.`package`
                    if (!pkg.isNullOrBlank()) {
                        runCatching {
                            ctx.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("market://details?id=$pkg")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                    true
                }
            }
        }.getOrDefault(true)
    }
    return runCatching {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    }.getOrDefault(true)
}
