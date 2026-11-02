package com.makay.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.makay.browser.browser.BrowserViewModel
import com.makay.browser.update.AppUpdateHost

/** Sistem → Compose geçişinde siyah kare oluşmasın diye teal altlık */
private val SplashTeal = Color(0xFF00897B)

@Composable
fun AppWithSplash(
    viewModel: BrowserViewModel,
    openFromNotification: Boolean = false,
    autoDownload: Boolean = false,
    promptToken: Long = 0L,
    onFirstFrame: () -> Unit = {}
) {
    var showSplash by rememberSaveable { mutableStateOf(true) }

    // İlk Compose karesi çizilince sistem splash’ini bırak (siyah ara kare olmasın)
    LaunchedEffect(Unit) {
        withFrameNanos { }
        onFirstFrame()
    }

    // Tarayıcı UI splash altında hazırlansın; splash bitince yenileme/kararma hissi olmasın
    Box(
        Modifier
            .fillMaxSize()
            .background(SplashTeal)
    ) {
        BrowserApp(viewModel = viewModel)
        AppUpdateHost(
            openFromNotification = openFromNotification,
            autoDownload = autoDownload,
            promptToken = promptToken,
            allowShowDialog = !showSplash || openFromNotification
        )
        if (showSplash) {
            SplashScreen(onSplashFinished = { showSplash = false })
        }
    }
}
