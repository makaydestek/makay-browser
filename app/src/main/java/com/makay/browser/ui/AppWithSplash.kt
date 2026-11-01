package com.makay.browser.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.makay.browser.browser.BrowserViewModel
import com.makay.browser.update.AppUpdateHost

@Composable
fun AppWithSplash(
    viewModel: BrowserViewModel,
    openFromNotification: Boolean = false,
    autoDownload: Boolean = false,
    promptToken: Long = 0L
) {
    var showSplash by rememberSaveable { mutableStateOf(true) }
    if (showSplash) {
        // Splash sırasında arka planda güncelleme kontrolü başlasın (Host gizli)
        Box(Modifier.fillMaxSize()) {
            SplashScreen(onSplashFinished = { showSplash = false })
            AppUpdateHost(
                openFromNotification = openFromNotification,
                autoDownload = autoDownload,
                promptToken = promptToken,
                allowShowDialog = openFromNotification
            )
        }
    } else {
        // Splash bittikten sonra güncelleme diyaloğu görünür (Makay Cleaner / Wallpaper)
        Box(Modifier.fillMaxSize()) {
            BrowserApp(viewModel = viewModel)
            AppUpdateHost(
                openFromNotification = openFromNotification,
                autoDownload = autoDownload,
                promptToken = promptToken,
                allowShowDialog = true
            )
        }
    }
}
