package com.makay.browser.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.makay.browser.browser.BrowserViewModel

@Composable
fun AppWithSplash(viewModel: BrowserViewModel) {
    var showSplash by rememberSaveable { mutableStateOf(true) }
    if (showSplash) {
        SplashScreen(onSplashFinished = { showSplash = false })
    } else {
        BrowserApp(viewModel = viewModel)
    }
}
