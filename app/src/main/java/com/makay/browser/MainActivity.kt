package com.makay.browser

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.makay.browser.browser.BrowserViewModel
import com.makay.browser.data.ThemeRepository
import com.makay.browser.ui.AppWithSplash
import com.makay.browser.ui.theme.MakayBrowserTheme
import com.makay.browser.update.AppUpdateRepository
import com.makay.browser.util.isLeanbackTv
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : FragmentActivity() {

    private lateinit var themeRepository: ThemeRepository
    private val browserVm: BrowserViewModel by viewModels()

    private val _updatePromptToken = mutableLongStateOf(0L)
    private val _updateFromNotification = mutableStateOf(false)
    private val _updateAutoDownload = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        // Compose ilk karesini çizene kadar sistem splash kalsın (siyah ara kare yok)
        val keepSystemSplash = AtomicBoolean(true)
        splashScreen.setKeepOnScreenCondition { keepSystemSplash.get() }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // TV: açılışta soft keyboard otomatik gelmesin; yalnızca adres arama odaklı açılsın
        if (isLeanbackTv()) {
            window.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
            )
        }
        themeRepository = ThemeRepository.getInstance(this)
        consumeUpdateIntent(intent)
        handleBrowseIntent(intent)

        setContent {
            MakayBrowserTheme(themeRepository = themeRepository) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    // Açılışta teal altlık AppWithSplash'te; tema rengi splash sonrası geçerli
                    color = MaterialTheme.colorScheme.background
                ) {
                    val promptToken by _updatePromptToken
                    val fromNotif by _updateFromNotification
                    val autoDl by _updateAutoDownload
                    AppWithSplash(
                        viewModel = browserVm,
                        openFromNotification = fromNotif,
                        autoDownload = autoDl,
                        promptToken = promptToken,
                        onFirstFrame = { keepSystemSplash.set(false) }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeUpdateIntent(intent)
        handleBrowseIntent(intent)
    }

    private fun handleBrowseIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString?.let { browserVm.loadUrl(it) }
            Intent.ACTION_WEB_SEARCH -> {
                val q = intent.getStringExtra("query") ?: intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!q.isNullOrBlank()) browserVm.submitAddress(q)
            }
        }
        browserVm._pendingVpnConsent?.let { consent ->
            browserVm._pendingVpnConsent = null
            startActivity(consent)
        }
    }

    private fun consumeUpdateIntent(intent: Intent?) {
        if (intent == null) return
        val show = intent.getBooleanExtra(AppUpdateRepository.EXTRA_SHOW_UPDATE, false)
        if (!show) return
        val auto = intent.getBooleanExtra(AppUpdateRepository.EXTRA_AUTO_DOWNLOAD, false)
        intent.removeExtra(AppUpdateRepository.EXTRA_SHOW_UPDATE)
        intent.removeExtra(AppUpdateRepository.EXTRA_AUTO_DOWNLOAD)
        intent.removeExtra(AppUpdateRepository.EXTRA_UPDATE_TAG)
        _updateFromNotification.value = true
        _updateAutoDownload.value = auto
        _updatePromptToken.longValue = System.currentTimeMillis()
    }
}
