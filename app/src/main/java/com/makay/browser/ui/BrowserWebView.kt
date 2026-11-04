package com.makay.browser.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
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
            settings.javaScriptCanOpenWindowsAutomatically = !blockPopups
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
                    if (blockPopups && !isUserGesture) return false
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    val temp = WebView(ctx)
                    temp.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            v: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val u = request?.url?.toString().orEmpty()
                            if (u.isNotBlank()) viewModel.newTab(u)
                            return true
                        }
                    }
                    transport.webView = temp
                    resultMsg.sendToTarget()
                    return true
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val u = request?.url?.toString().orEmpty()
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
                    if (viewModel.ui.value.activeTabId != tab) return
                    viewModel.onPageFinished(
                        url = pageUrl.orEmpty(),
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
            wv.settings.loadsImagesAutomatically = !viewModel.prefs.dataSaver.value
            wv.settings.textZoom = textZoom.coerceIn(50, 200)
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, allowThirdPartyCookies(viewModel))
            wv.applyUa(desktopMode, defaultUa)
            pool.showOnly(container, tabId)
            onWebViewReady(wv)
        }
    )

    LaunchedEffect(openTabIds) {
        pool.destroyMissing(openTabIds)
        val staleLive = viewModel.liveWebViewIds() - openTabIds
        staleLive.forEach { viewModel.unmarkWebViewLive(it) }
    }

    LaunchedEffect(tabId) {
        val container = containerRef[0] ?: return@LaunchedEffect
        val wv = ensureWebView(tabId, url)
        pool.showOnly(container, tabId)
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
}

private fun allowThirdPartyCookies(viewModel: BrowserViewModel): Boolean =
    when (viewModel.prefs.trackingProtection.value) {
        TrackingProtection.BALANCED, TrackingProtection.STRICT -> false
        TrackingProtection.OFF, TrackingProtection.BASIC -> true
    }

private fun WebView.applyUa(desktop: Boolean, defaultUa: String) {
    settings.userAgentString = if (desktop) {
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    } else {
        defaultUa
    }
}
