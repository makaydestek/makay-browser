package com.makay.browser

import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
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
import com.makay.browser.browser.UrlUtils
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
        volumeControlStream = AudioManager.STREAM_MUSIC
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

    /**
     * Donanım ses tuşları her zaman medya sesini (uygulamadaki video sesi) değiştirsin.
     * volumeControlStream bazı cihaz/oynatıcı durumlarında yetmiyor; burada açıkça yönetilir.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val am = getSystemService(AudioManager::class.java)
        when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (event.action == KeyEvent.ACTION_DOWN && am != null) {
                    val dir = if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP)
                        AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                    am.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI
                    )
                }
                return true
            }
            KeyEvent.KEYCODE_VOLUME_MUTE -> {
                if (event.action == KeyEvent.ACTION_DOWN && am != null) {
                    am.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_TOGGLE_MUTE,
                        AudioManager.FLAG_SHOW_UI
                    )
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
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
            // K1: Dış uygulamalardan gelen ACTION_VIEW yalnız http/https kabul eder.
            // javascript: gibi şemalar loadUrl ile o anki sayfanın bağlamında çalışıp
            // açık sekmenin çerezlerini/DOM'unu okuyabilir (izinsiz exported bileşen).
            Intent.ACTION_VIEW -> {
                val target = intent.dataString?.trim().orEmpty()
                if (target.isNotEmpty() && UrlUtils.isHttp(target)) browserVm.loadUrl(target)
            }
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
        // D26: Güncelleme akışı üçüncü tarafla tetiklenemez — extra'ların
        // yanında uygulama-özel jeton doğrulanır (exported MainActivity).
        val token = intent.getStringExtra(AppUpdateRepository.EXTRA_UPDATE_TOKEN)
        val trusted = token != null && token == AppUpdateRepository.trustedToken(this)
        val auto = intent.getBooleanExtra(AppUpdateRepository.EXTRA_AUTO_DOWNLOAD, false)
        intent.removeExtra(AppUpdateRepository.EXTRA_SHOW_UPDATE)
        intent.removeExtra(AppUpdateRepository.EXTRA_AUTO_DOWNLOAD)
        intent.removeExtra(AppUpdateRepository.EXTRA_UPDATE_TAG)
        intent.removeExtra(AppUpdateRepository.EXTRA_UPDATE_TOKEN)
        if (!trusted) return
        _updateFromNotification.value = true
        _updateAutoDownload.value = auto
        _updatePromptToken.longValue = System.currentTimeMillis()
    }
}
