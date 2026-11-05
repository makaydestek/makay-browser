package com.makay.browser.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Message
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.makay.browser.browser.BrowserViewModel
import com.makay.browser.browser.DownloadHelper
import com.makay.browser.browser.MakayJsBridge
import com.makay.browser.browser.PageBridgeScript
import com.makay.browser.browser.SafeBrowsing
import com.makay.browser.browser.toSiteInfo
import com.makay.browser.data.TrackingProtection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream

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
    pendingFind: String?,
    pendingFindNav: String? = null,
    pendingNav: String?,
    pendingScroll: String? = null,
    textZoom: Int = 100,
    onConsumeLoad: () -> Unit,
    onConsumeJs: () -> Unit,
    onConsumeFind: () -> Unit,
    onConsumeFindNav: () -> Unit = {},
    onConsumeNav: () -> Unit,
    onConsumeScroll: () -> Unit = {},
    onWebViewReady: (WebView) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val holder = remember { WebViewChromeBridge() }
    val bridges = remember { mutableMapOf<String, MakayJsBridge>() }
    val defaultUa = remember { WebSettings.getDefaultUserAgent(context) }
    val pool = remember {
        TabWebViewPool(
            onSaveState = { id, bundle -> viewModel.saveWebViewState(id, bundle) },
            onDestroyed = { id -> viewModel.unmarkWebViewLive(id) }
        )
    }
    val containerRef = remember { arrayOfNulls<FrameLayout>(1) }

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
                val ok = granted.values.any { it }
                if (ok) req.grant(req.resources) else req.deny()
            }
            val geoCb = holder.geoCallback
            val geoOrigin = holder.geoOrigin
            if (geoCb != null) {
                holder.geoCallback = null
                holder.geoOrigin = null
                val fine = granted[Manifest.permission.ACCESS_FINE_LOCATION] == true
                val coarse = granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                geoCb.invoke(geoOrigin, fine || coarse, false)
            }
        }
        holder.fileLauncher = fileLauncher
        holder.permLauncher = permLauncher
        onDispose {
            holder.dismissOauthPopup()
            runCatching { fileLauncher.unregister() }
            runCatching { permLauncher.unregister() }
            pool.destroyAll()
            bridges.clear()
            viewModel.clearLiveWebViews()
        }
    }

    fun ensureWebView(tab: String, initialUrl: String): WebView {
        pool.get(tab)?.let { return it }
        val bridge = bridges.getOrPut(tab) { MakayJsBridge(viewModel) }
        val ctx = context
        val web = WebView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.WHITE)
            settings.javaScriptEnabled = javascriptEnabled
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.loadsImagesAutomatically = !viewModel.prefs.dataSaver.value
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.setSupportMultipleWindows(true)
            // SSO (Google ile giriş) window.open gerektirir; spam onCreateWindow'da elenir.
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.mediaPlaybackRequiresUserGesture = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.setGeolocationEnabled(true)
            settings.allowFileAccess = false
            settings.allowContentAccess = true
            settings.textZoom = textZoom.coerceIn(50, 200)
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, allowThirdPartyCookies(viewModel))
            addJavascriptInterface(bridge, "MakayBridge")
            applyUa(desktopMode, defaultUa)

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (viewModel.ui.value.activeTabId != tab) return
                    viewModel.onProgress(newProgress)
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
                    val needed = mutableListOf<String>()
                    request.resources.forEach { res ->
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
                        request.grant(request.resources)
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
                    val fine = ContextCompat.checkSelfPermission(
                        ctx, Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val coarse = ContextCompat.checkSelfPermission(
                        ctx, Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (fine || coarse) {
                        callback?.invoke(origin, true, false)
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
                    val parent = view ?: return false
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    val root = containerRef[0]
                        ?: (parent.parent as? FrameLayout)
                        ?: return false

                    // Google GIS bazen isUserGesture=false ile window.open çağırır.
                    // Engellemek yerine aç; auth değilse (ve popup engeli açıksa) kapat.
                    val requireAuthUrl = holder.blockPopups && !isUserGesture
                    // holder.blockPopups Compose update ile güncel tutulur (havuzdaki WebView için kritik)

                    holder.dismissOauthPopup()
                    val host = holder.ensurePopupHost(root)
                    var firstUrlSeen = false
                    val popup = WebView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(Color.WHITE)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.setSupportMultipleWindows(false)
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        applyUa(desktopMode, defaultUa)
                        webChromeClient = object : WebChromeClient() {
                            override fun onCloseWindow(window: WebView?) {
                                holder.dismissOauthPopup()
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            private fun onPopupUrl(u: String): Boolean {
                                if (u.isBlank() || u.startsWith("about:", true)) return false
                                if (!firstUrlSeen) {
                                    firstUrlSeen = true
                                    if (requireAuthUrl && !isAuthOrAccountUrl(u)) {
                                        holder.dismissOauthPopup()
                                        return true
                                    }
                                }
                                if (handleNonHttpUrl(ctx, this@apply, u)) return true
                                if (finishOauthIfReturnedToSite(parent, u) {
                                        holder.dismissOauthPopup()
                                    }
                                ) {
                                    return true
                                }
                                return false
                            }

                            override fun shouldOverrideUrlLoading(
                                v: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val u = request?.url?.toString().orEmpty()
                                return onPopupUrl(u)
                            }

                            override fun onPageStarted(v: WebView?, pageUrl: String?, favicon: Bitmap?) {
                                onPopupUrl(pageUrl.orEmpty())
                            }

                            override fun onPageFinished(v: WebView?, pageUrl: String?) {
                                val u = pageUrl.orEmpty()
                                CookieManager.getInstance().flush()
                                if (finishOauthIfReturnedToSite(parent, u) {
                                        holder.dismissOauthPopup()
                                    }
                                ) {
                                    return
                                }
                                if (isOauthTerminalPage(u)) {
                                    v?.postDelayed({
                                        if (holder.popupWebView === v) holder.dismissOauthPopup()
                                    }, 500)
                                }
                            }
                        }
                    }
                    // Önce transport bağla, sonra görünüme ekle (opener ilişkisi için)
                    transport.webView = popup
                    resultMsg.sendToTarget()
                    holder.attachOauthPopup(host, popup, onClose = { holder.dismissOauthPopup() })
                    return true
                }

                override fun onCloseWindow(window: WebView?) {
                    if (window != null && window === holder.popupWebView) {
                        holder.dismissOauthPopup()
                    } else {
                        window?.destroy()
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val u = request?.url?.toString().orEmpty()
                    if (handleNonHttpUrl(ctx, view, u)) return true
                    if (u.startsWith("http", true) || u.startsWith("about:", true) ||
                        u.startsWith("data:", true) || u.startsWith("blob:", true)
                    ) {
                        if (viewModel.prefs.safeBrowsing.value &&
                            SafeBrowsing.isDangerous(u) &&
                            !viewModel.isUnsafeAllowed(u)
                        ) {
                            viewModel.warnUnsafeUrl(u)
                            return true
                        }
                        return false
                    }
                    return runCatching {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
                        true
                    }.getOrDefault(true)
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val u = request?.url?.toString() ?: return null
                    if (viewModel.shouldBlockRequest(u)) {
                        return WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            ByteArrayInputStream(ByteArray(0))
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
                    bridge.pageOrigin = u
                    // FedCM / window.open yamaları tıklamadan önce hazır olsun
                    view?.evaluateJavascript(PageBridgeScript.ssoAssist(), null)
                    if (viewModel.ui.value.activeTabId != tab) return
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

                override fun onPageFinished(view: WebView?, pageUrl: String?) {
                    bridge.pageOrigin = pageUrl.orEmpty()
                    val finishedUrl = pageUrl.orEmpty()
                    // SSO sonrası çerezlerin kalıcı yazılması (Google oturumu)
                    if (isAuthOrAccountUrl(finishedUrl) || isOauthTerminalPage(finishedUrl)) {
                        CookieManager.getInstance().flush()
                    }
                    // Aynı sekmede OAuth terminal sayfasında kaldıysa geri dön
                    if (isOauthTerminalPage(finishedUrl) && view?.canGoBack() == true) {
                        view.postDelayed({
                            if (view.url?.let { isOauthTerminalPage(it) } == true && view.canGoBack()) {
                                view.goBack()
                            }
                        }, 700)
                    }
                    if (viewModel.ui.value.activeTabId != tab) return
                    viewModel.onPageFinished(
                        url = finishedUrl,
                        title = view?.title.orEmpty(),
                        canBack = view?.canGoBack() == true,
                        canForward = view?.canGoForward() == true
                    )
                    viewModel.onSiteCertificate(view?.certificate.toSiteInfo())
                    val capture = viewModel.acceptsPasswordBridge()
                    view?.evaluateJavascript(PageBridgeScript.watchers(capture), null)
                }

                override fun doUpdateVisitedHistory(
                    view: WebView?,
                    pageUrl: String?,
                    isReload: Boolean
                ) {
                    if (viewModel.ui.value.activeTabId != tab) return
                    viewModel.onNavigationState(
                        canBack = view?.canGoBack() == true,
                        canForward = view?.canGoForward() == true
                    )
                }
            }

            setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
                if (!URLUtil.isNetworkUrl(downloadUrl)) return@setDownloadListener
                CoroutineScope(Dispatchers.Main).launch {
                    DownloadHelper(ctx).enqueue(
                        downloadUrl, userAgent, contentDisposition, mimeType
                    )
                    viewModel.snackDownloadStarted()
                }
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

            val restored = viewModel.takeWebViewState(tab)
            if (restored != null && restoreState(restored) != null) {
                // Bundle / LRU evict sonrası geçmiş
            } else if (initialUrl.isNotBlank()) {
                loadUrl(initialUrl)
            }
        }
        pool.put(tab, web)
        viewModel.markWebViewLive(tab)
        return web
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            FrameLayout(ctx).also { containerRef[0] = it }
        },
        update = { container ->
            containerRef[0] = container
            pool.destroyMissing(openTabIds)
            val wv = ensureWebView(tabId, url)
            wv.settings.javaScriptEnabled = javascriptEnabled
            wv.settings.javaScriptCanOpenWindowsAutomatically = true
            wv.settings.setSupportMultipleWindows(true)
            wv.settings.loadsImagesAutomatically = !viewModel.prefs.dataSaver.value
            wv.settings.textZoom = textZoom.coerceIn(50, 200)
            holder.blockPopups = blockPopups
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, allowThirdPartyCookies(viewModel))
            wv.applyUa(desktopMode, defaultUa)
            pool.showOnly(container, tabId)
            holder.keepPopupHostOnTop(container)
            onWebViewReady(wv)
        }
    )

    LaunchedEffect(openTabIds) {
        pool.destroyMissing(openTabIds)
        val staleLive = viewModel.liveWebViewIds() - openTabIds
        staleLive.forEach { viewModel.unmarkWebViewLive(it) }
    }

    LaunchedEffect(tabId) {
        holder.dismissOauthPopup()
        val container = containerRef[0] ?: return@LaunchedEffect
        val wv = ensureWebView(tabId, url)
        pool.showOnly(container, tabId)
        holder.keepPopupHostOnTop(container)
        onWebViewReady(wv)
    }

    LaunchedEffect(reloadToken, pendingLoadUrl, tabId) {
        val wv = pool.get(tabId) ?: return@LaunchedEffect
        val target = pendingLoadUrl
        if (!target.isNullOrBlank()) {
            if (viewModel.prefs.safeBrowsing.value &&
                SafeBrowsing.isDangerous(target) &&
                !viewModel.isUnsafeAllowed(target)
            ) {
                viewModel.warnUnsafeUrl(target)
                onConsumeLoad()
            } else {
                wv.loadUrl(target)
                onConsumeLoad()
            }
        }
    }

    LaunchedEffect(pendingNav, tabId) {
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

    LaunchedEffect(pendingFind, tabId) {
        val q = pendingFind ?: return@LaunchedEffect
        pool.get(tabId)?.findAllAsync(q)
        onConsumeFind()
    }

    LaunchedEffect(pendingFindNav, tabId) {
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
    @Volatile var blockPopups: Boolean = true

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
        val content = FrameLayout(host.context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            ).also { it.topMargin = dp(host, 48) }
            addView(popup)
        }
        host.addView(bar)
        host.addView(content)
        host.visibility = View.VISIBLE
        host.bringToFront()
        popupWebView = popup
    }

    fun dismissOauthPopup() {
        val popup = popupWebView
        popupWebView = null
        runCatching {
            popup?.stopLoading()
            (popup?.parent as? ViewGroup)?.removeView(popup)
            popup?.destroy()
        }
        popupHost?.let { host ->
            host.removeAllViews()
            host.visibility = View.GONE
        }
    }

    private fun dp(host: View, value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            host.resources.displayMetrics
        ).toInt()
}

private const val POPUP_HOST_TAG = "makay_oauth_popup_host"

/** Google GIS «İşlem yapılıyor» sonrası boş/terminal sayfalar */
private fun isOauthTerminalPage(url: String): Boolean {
    if (url.isBlank()) return false
    val lower = url.lowercase()
    if (lower == "about:blank" || lower.startsWith("about:blank#")) return true
    if ("/gsi/status" in lower) return true
    if ("accounts.google.com" in lower && ("/gsi/" in lower || "oauth2/close" in lower)) {
        return "status" in lower || "close" in lower || "done" in lower
    }
    return false
}

/**
 * OAuth popup siteye geri döndüyse ana WebView'e alıp popup'ı kapat.
 * Böylece oturum çerezleri / callback ana sayfada tamamlanır.
 */
private fun finishOauthIfReturnedToSite(
    parent: WebView,
    popupUrl: String,
    dismiss: () -> Unit
): Boolean {
    if (popupUrl.isBlank() || popupUrl.startsWith("about:", true)) return false
    if (isAuthOrAccountUrl(popupUrl)) return false
    val parentUrl = parent.url.orEmpty()
    if (parentUrl.isBlank()) return false
    val parentHost = runCatching { Uri.parse(parentUrl).host?.lowercase() }.getOrNull() ?: return false
    val popupHost = runCatching { Uri.parse(popupUrl).host?.lowercase() }.getOrNull() ?: return false
    val sameSite = popupHost == parentHost ||
        popupHost.endsWith(".$parentHost") ||
        parentHost.endsWith(".$popupHost")
    if (!sameSite) return false
    parent.post {
        parent.loadUrl(popupUrl)
        dismiss()
    }
    return true
}

private fun allowThirdPartyCookies(viewModel: BrowserViewModel): Boolean =
    when (viewModel.prefs.trackingProtection.value) {
        // Dengeli'de çerezler açık kalır; aksi halde Google/SSO boş beyaz sayfada kalır.
        TrackingProtection.STRICT -> false
        TrackingProtection.OFF, TrackingProtection.BASIC, TrackingProtection.BALANCED -> true
    }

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

/** Google / Apple / Microsoft OAuth ve hesap pencereleri */
private fun isAuthOrAccountUrl(url: String): Boolean {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    if (host.isEmpty()) return false
    if (host == "accounts.google.com" || host.endsWith(".accounts.google.com")) return true
    if (host == "account.google.com" || host == "myaccount.google.com") return true
    if (host.endsWith(".google.com") && (
            host.startsWith("accounts.") ||
                host.startsWith("oauth.") ||
                host.startsWith("gsi.") ||
                "signin" in host
            )
    ) return true
    if (host == "appleid.apple.com" || host.endsWith(".appleid.apple.com")) return true
    if (host == "login.microsoftonline.com" || host.endsWith(".login.microsoftonline.com")) return true
    if (host == "login.live.com" || host == "account.live.com") return true
    if (host.endsWith("facebook.com") && (
            "oauth" in url || "dialog" in url || "/login" in url || "facebook.com/v" in url
            )
    ) return true
    val path = uri.path.orEmpty().lowercase()
    return "oauth" in path || "/o/oauth2" in path || "/gsi/" in path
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
