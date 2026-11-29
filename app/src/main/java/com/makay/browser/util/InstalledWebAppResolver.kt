package com.makay.browser.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/** A non-browser app that can open the current web URL. */
data class InstalledWebApp(
    val packageName: String,
    val label: String
)

object InstalledWebAppResolver {
    /**
     * Find apps registered for this URL, excluding apps that handle ordinary
     * web pages too (typically browsers). Android App Links and custom web
     * intent filters are therefore surfaced as app handoff candidates.
     */
    fun find(context: Context, url: String): List<InstalledWebApp> {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return emptyList()
        if (uri.scheme !in setOf("http", "https") || uri.host.isNullOrBlank()) return emptyList()

        val genericWebPackages = queryPackages(context, "https://example.invalid/")
        val pm = context.packageManager
        return queryActivities(context, url)
            .mapNotNull { info ->
                val activity = info.activityInfo ?: return@mapNotNull null
                val packageName = activity.packageName
                if (packageName == context.packageName || packageName in genericWebPackages) {
                    return@mapNotNull null
                }
                val appInfo = activity.applicationInfo
                if (appInfo.category == android.content.pm.ApplicationInfo.CATEGORY_BROWSERS) {
                    return@mapNotNull null
                }
                InstalledWebApp(packageName, info.loadLabel(pm)?.toString().orEmpty())
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun open(context: Context, app: InstalledWebApp, url: String): Boolean = runCatching {
        val uri = Uri.parse(url)
        require(uri.scheme == "http" || uri.scheme == "https")
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri)
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setPackage(app.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    private fun queryActivities(context: Context, url: String) =
        context.packageManager.queryIntentActivities(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addCategory(Intent.CATEGORY_BROWSABLE),
            PackageManager.MATCH_DEFAULT_ONLY
        )

    private fun queryPackages(context: Context, url: String): Set<String> =
        queryActivities(context, url).mapNotNull { it.activityInfo?.packageName }.toSet()
}
