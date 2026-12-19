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
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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

@Composable
internal fun MenuPage(sheet: BrowserSheet, onBack: () -> Unit, content: @Composable () -> Unit) {
    val full = sheet == BrowserSheet.Tabs || sheet == BrowserSheet.Bookmarks || sheet == BrowserSheet.Privacy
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
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.matchParentSize().pointerInput(back) { detectTapGestures { back() } })
            key(sheet) {
                val size = if (full) Modifier.fillMaxSize() else Modifier.widthIn(max = 640.dp).fillMaxWidth()
                Surface(
                    modifier = size.menuBackGesture(back),
                    shape = RoundedCornerShape(topStart = if (full) 0.dp else 24.dp, topEnd = if (full) 0.dp else 24.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(if (full) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
                        if (sheet != BrowserSheet.Tabs && sheet != BrowserSheet.Bookmarks && sheet != BrowserSheet.BookmarkTransfer) {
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
