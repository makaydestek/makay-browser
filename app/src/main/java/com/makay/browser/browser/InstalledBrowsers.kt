package com.makay.browser.browser

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build

data class InstalledBrowserApp(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    /** Kullanıcıya tarayıcıdan HTML dışa aktarma yolu */
    val exportHint: String,
    val canLaunch: Boolean
)

object InstalledBrowsers {

    private data class Known(
        val packageName: String,
        val fallbackLabel: String,
        val exportHint: String
    )

    private val KNOWN = listOf(
        Known(
            "com.sec.android.app.sbrowser",
            "Samsung Internet",
            "Menü (⋮) → Yer imleri → Diğer seçenekler → Yer imlerini dışa aktar (HTML)."
        ),
        Known(
            "com.android.chrome",
            "Google Chrome",
            "Chrome’da yer imlerini bilgisayardan veya uzantıyla HTML olarak dışa aktarıp bu telefona kopyalayın; ardından dosyayı seçin."
        ),
        Known(
            "com.chrome.beta",
            "Chrome Beta",
            "Yer imlerini HTML olarak dışa aktarıp dosyayı seçin."
        ),
        Known(
            "com.chrome.dev",
            "Chrome Dev",
            "Yer imlerini HTML olarak dışa aktarıp dosyayı seçin."
        ),
        Known(
            "org.mozilla.firefox",
            "Firefox",
            "Firefox → Yer imleri → Yönet → İçe/dışa aktarma veya masaüstünden HTML yedek; dosyayı seçin."
        ),
        Known(
            "org.mozilla.firefox_beta",
            "Firefox Beta",
            "Yer imlerini HTML olarak dışa aktarıp dosyayı seçin."
        ),
        Known(
            "com.microsoft.emmx",
            "Microsoft Edge",
            "Edge → Favoriler → Diğer seçenekler → Favorileri dışa aktar (mümkünse HTML); dosyayı seçin."
        ),
        Known(
            "com.opera.browser",
            "Opera",
            "Opera’dan yer imlerini HTML dışa aktarıp dosyayı seçin."
        ),
        Known(
            "com.opera.mini.native",
            "Opera Mini",
            "Opera Mini’den HTML yedek alıp dosyayı seçin."
        ),
        Known(
            "com.brave.browser",
            "Brave",
            "Brave → Yer imleri yöneticisi → Dışa aktar (HTML); dosyayı seçin."
        ),
        Known(
            "com.duckduckgo.mobile.android",
            "DuckDuckGo",
            "DuckDuckGo yer imlerini HTML olarak dışa aktarıp dosyayı seçin."
        ),
        Known(
            "com.vivaldi.browser",
            "Vivaldi",
            "Vivaldi’den yer imlerini HTML dışa aktarıp dosyayı seçin."
        ),
        Known(
            "com.kiwibrowser.browser",
            "Kiwi Browser",
            "Kiwi → Yer imleri → Dışa aktar (HTML); dosyayı seçin."
        ),
        Known(
            "com.yandex.browser",
            "Yandex Browser",
            "Yandex’ten yer imlerini HTML dışa aktarıp dosyayı seçin."
        ),
        Known(
            "com.uc.browser.en",
            "UC Browser",
            "UC Browser’dan HTML yedek alıp dosyayı seçin."
        ),
        Known(
            "mark.via.gp",
            "Via Browser",
            "Via → Yer imleri → Dışa aktar; HTML dosyasını seçin."
        ),
        Known(
            "com.android.browser",
            "Tarayıcı",
            "Sistem tarayıcısından yer imlerini HTML olarak dışa aktarıp dosyayı seçin."
        )
    )

    private val knownByPackage = KNOWN.associateBy { it.packageName }

    fun list(context: Context): List<InstalledBrowserApp> {
        val pm = context.packageManager
        val self = context.packageName
        val found = LinkedHashMap<String, InstalledBrowserApp>()

        // 1) Bilinen paketler
        for (k in KNOWN) {
            if (k.packageName == self) continue
            if (!isInstalled(pm, k.packageName)) continue
            found[k.packageName] = toApp(pm, k.packageName, k.fallbackLabel, k.exportHint)
        }

        // 2) http/https açabilen diğer tarayıcı uygulamaları
        val viewHttp = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
        val resolves = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(
                viewHttp,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(viewHttp, PackageManager.MATCH_DEFAULT_ONLY)
        }
        for (ri in resolves) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == self || found.containsKey(pkg)) continue
            // Launcher olmayan webview yardımcılarını ele
            if (pkg.contains("webview", ignoreCase = true)) continue
            val label = ri.loadLabel(pm)?.toString()?.ifBlank { pkg } ?: pkg
            val hint = knownByPackage[pkg]?.exportHint
                ?: "Bu tarayıcıdan yer imlerini HTML olarak dışa aktarın, ardından dosyayı seçin."
            found[pkg] = toApp(pm, pkg, label, hint)
        }

        return found.values.sortedBy { it.label.lowercase() }
    }

    fun launch(context: Context, packageName: String): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launch)
            true
        }.getOrDefault(false)
    }

    private fun isInstalled(pm: PackageManager, packageName: String): Boolean =
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)

    private fun toApp(
        pm: PackageManager,
        packageName: String,
        fallbackLabel: String,
        hint: String
    ): InstalledBrowserApp {
        val label = runCatching {
            val ai = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(ai).toString()
        }.getOrDefault(fallbackLabel)
        val icon = runCatching { pm.getApplicationIcon(packageName) }.getOrNull()
        val canLaunch = pm.getLaunchIntentForPackage(packageName) != null
        return InstalledBrowserApp(
            packageName = packageName,
            label = label,
            icon = icon,
            exportHint = hint,
            canLaunch = canLaunch
        )
    }
}
