package com.makay.browser.ui

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.makay.browser.browser.BrowserSheet
import kotlin.math.abs

internal fun isBackSwipe(dx: Float, dy: Float, minimum: Float) =
    abs(dx) >= minimum && abs(dx) > abs(dy) * 2

// Çocuk bileşenlerin (kaydırıcılar, sekme kartları) kullandığı hareketlere dokunma.
private fun Modifier.menuBackGesture(back: () -> Unit) = pointerInput(back) {
    val minimum = 72.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var horizontal = false
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.singleOrNull() ?: break
            if (change.id != down.id || change.isConsumed) break
            val delta = change.position - down.position
            if (!horizontal && delta.getDistance() > viewConfiguration.touchSlop) {
                if (abs(delta.x) <= abs(delta.y) * 2) break
                horizontal = true
            }
            if (!change.pressed) {
                if (horizontal && isBackSwipe(delta.x, delta.y, minimum)) back()
                break
            }
            if (horizontal) change.consume()
        }
    }
}

private fun safeDrawingInsets(view: android.view.View): Insets? {
    val wi = ViewCompat.getRootWindowInsets(view) ?: return null
    return wi.getInsets(
        WindowInsetsCompat.Type.systemBars() or
            WindowInsetsCompat.Type.displayCutout() or
            WindowInsetsCompat.Type.ime()
    )
}

@Composable
internal fun MenuPage(sheet: BrowserSheet, onBack: () -> Unit, content: @Composable () -> Unit) {
    val full = sheet == BrowserSheet.Tabs || sheet == BrowserSheet.Bookmarks || sheet == BrowserSheet.History || sheet == BrowserSheet.Downloads || sheet == BrowserSheet.Privacy
    // Dialog penceresi kendi inset'lerini her cihazda doğru iletmiyor (Compose 1.7 hatası):
    // alt sistem çubuğu boşluğu düşmeyince Sekmeler/Geçmiş/Ayarlar gibi panellerin alt
    // bölümü ekran dışına taşıyordu. Bu yüzden ev sahibi Activity penceresinin güvenli
    // alan ölçüsü de okunur ve iki kaynağın büyüğü uygulanır.
    val hostView = LocalView.current
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        androidx.activity.compose.BackHandler(onBack = onBack)
        val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        val back: () -> Unit = { dispatcher?.onBackPressed() ?: onBack() }
        val layoutDirection = LocalLayoutDirection.current
        val density = LocalDensity.current
        val composePadding = WindowInsets.safeDrawing.asPaddingValues()
        var hostInset by remember(hostView) { mutableStateOf<Insets?>(null) }
        DisposableEffect(hostView) {
            fun read() {
                val value = safeDrawingInsets(hostView)
                if (value != null && value != hostInset) hostInset = value
            }
            read()
            val listener = android.view.View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> read() }
            hostView.addOnLayoutChangeListener(listener)
            onDispose { hostView.removeOnLayoutChangeListener(listener) }
        }
        val host = hostInset
        val padLeft = maxOf(
            composePadding.calculateLeftPadding(layoutDirection),
            with(density) { (host?.left ?: 0).toDp() }
        )
        val padTop = maxOf(
            composePadding.calculateTopPadding(),
            with(density) { (host?.top ?: 0).toDp() }
        )
        val padRight = maxOf(
            composePadding.calculateRightPadding(layoutDirection),
            with(density) { (host?.right ?: 0).toDp() }
        )
        val padBottom = maxOf(
            composePadding.calculateBottomPadding(),
            with(density) { (host?.bottom ?: 0).toDp() }
        )
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = padLeft, top = padTop, end = padRight, bottom = padBottom),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(Modifier.matchParentSize().pointerInput(back) { detectTapGestures { back() } })
            key(sheet) {
                val size = if (full) Modifier.fillMaxSize() else Modifier.widthIn(max = 640.dp).fillMaxWidth()
                Surface(
                    modifier = size.menuBackGesture(back),
                    shape = RoundedCornerShape(topStart = if (full) 0.dp else 24.dp, topEnd = if (full) 0.dp else 24.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(if (full) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
                        if (sheet != BrowserSheet.Tabs && sheet != BrowserSheet.Bookmarks && sheet != BrowserSheet.BookmarkTransfer && sheet != BrowserSheet.History && sheet != BrowserSheet.Downloads) {
                            TextButton(onClick = back, modifier = Modifier.padding(start = 8.dp)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                                Text(" Geri")
                            }
                        }
                        val scroll = when (sheet) {
                            BrowserSheet.Privacy, BrowserSheet.PrivacyPolicy, BrowserSheet.SiteInfo,
                            BrowserSheet.Assist, BrowserSheet.Find, BrowserSheet.QrInfo,
                            BrowserSheet.TabGroups, BrowserSheet.Account, BrowserSheet.Extensions,
                            BrowserSheet.Vpn, BrowserSheet.Passwords, BrowserSheet.BookmarkTransfer ->
                                Modifier.verticalScroll(rememberScrollState())
                            else -> Modifier
                        }
                        val contentSize = if (sheet == BrowserSheet.Privacy)
                            Modifier.fillMaxWidth().weight(1f)
                        else Modifier.fillMaxWidth()
                        Box(contentSize.then(scroll)) { content() }
                    }
                }
            }
        }
    }
}
