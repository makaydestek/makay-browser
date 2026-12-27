package com.makay.browser.browser

import android.app.DownloadManager
import android.content.Context
import android.webkit.CookieManager
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil
import com.makay.browser.data.db.BrowserDatabase
import com.makay.browser.data.db.DownloadEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

class DownloadHelper(private val context: Context) {

    private val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    private val db = BrowserDatabase.get(context)

    suspend fun enqueue(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?, page: String?,
        recordInDb: Boolean = true
    ): Long = withContext(Dispatchers.IO) {
        val type = mimeType?.substringBefore(';')?.trim()?.takeUnless { it.isBlank() || it == "application/octet-stream" }
        val base = DownloadPolicy.safeName(URLUtil.guessFileName(url, contentDisposition, type))
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val stem = base.substringBeforeLast('.')
        val suffix = base.removePrefix(stem)
        var name = base
        var index = 1
        while (java.io.File(dir, name).exists() || db.downloads().inUse(name)) {
            name = "$stem (${index++})$suffix"
        }
        val req = DownloadManager.Request(Uri.parse(url)).apply {
            DownloadPolicy.mime(name, type).takeUnless { it == "*/*" }?.let { setMimeType(it) }
            CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() }
                ?.let { addRequestHeader("Cookie", it) }
            DownloadPolicy.referer(page, url)?.let { addRequestHeader("Referer", it) }
            if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
            setTitle(name)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
        }
        val systemId = dm.enqueue(req).also { check(it > 0) }
        // Gizli modda indirme kaydı veritabanına yazılmaz; dosya adı ve adres
        // normal moddaki İndirmeler listesine sızmasın.
        if (recordInDb) {
            db.downloads().insert(
                DownloadEntity(
                    fileName = name,
                    url = url,
                    localPath = "Downloads/$name",
                    status = "queued:$systemId",
                    bytesTotal = 0
                )
            )
        }
        systemId
    }

    fun cancel(systemDownloadId: Long) {
        dm.remove(systemDownloadId)
    }

    /** DownloadManager kaydı + public Downloads klasöründeki dosyayı siler. */
    fun deleteFromDevice(item: DownloadEntity) {
        parseSystemId(item.status)?.let { sid ->
            runCatching { dm.remove(sid) }
        }
    }

    fun openDownload(systemDownloadId: Long): Uri? =
        runCatching { dm.getUriForDownloadedFile(systemDownloadId) }.getOrNull()

    fun queryStatus(systemDownloadId: Long): String {
        val q = DownloadManager.Query().setFilterById(systemDownloadId)
        dm.query(q)?.use { c ->
            if (!c.moveToFirst()) return "unknown"
            return when (c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                DownloadManager.STATUS_SUCCESSFUL -> "completed"
                DownloadManager.STATUS_FAILED -> "failed:$systemDownloadId:" +
                    c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                DownloadManager.STATUS_PAUSED -> "paused"
                DownloadManager.STATUS_PENDING -> "pending"
                DownloadManager.STATUS_RUNNING -> "running"
                else -> "unknown"
            }
        }
        return "unknown"
    }

    fun parseSystemId(status: String): Long? =
        status.substringAfter(':').substringBefore(':').toLongOrNull()

    suspend fun localPathForId(systemId: Long): String {
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return runCatching {
            val all = BrowserDatabase.get(context).downloads().observe().first()
            val item = all.firstOrNull { it.status.contains(":$systemId") }
            if (item != null) File(dir, item.fileName).absolutePath else ""
        }.getOrDefault("")
    }
}
