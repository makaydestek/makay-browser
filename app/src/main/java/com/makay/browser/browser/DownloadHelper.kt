package com.makay.browser.browser

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil
import com.makay.browser.data.db.BrowserDatabase
import com.makay.browser.data.db.DownloadEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DownloadHelper(private val context: Context) {

    private val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    private val db = BrowserDatabase.get(context)

    suspend fun enqueue(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?
    ): Long = withContext(Dispatchers.IO) {
        val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val req = DownloadManager.Request(Uri.parse(url)).apply {
            setMimeType(mimeType)
            if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
            setTitle(name)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
        }
        val systemId = dm.enqueue(req)
        db.downloads().insert(
            DownloadEntity(
                fileName = name,
                url = url,
                localPath = "Downloads/$name",
                status = "queued:$systemId",
                bytesTotal = 0
            )
        )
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
        val name = item.fileName.trim()
        if (name.isNotEmpty()) {
            val publicFile = java.io.File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                name
            )
            runCatching { if (publicFile.exists()) publicFile.delete() }
        }
        val local = item.localPath.trim()
        if (local.isNotEmpty() && !local.startsWith("Downloads/", ignoreCase = true)) {
            runCatching {
                val f = java.io.File(local)
                if (f.exists()) f.delete()
            }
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
                DownloadManager.STATUS_FAILED -> "failed"
                DownloadManager.STATUS_PAUSED -> "paused"
                DownloadManager.STATUS_PENDING -> "pending"
                DownloadManager.STATUS_RUNNING -> "running"
                else -> "unknown"
            }
        }
        return "unknown"
    }

    fun parseSystemId(status: String): Long? =
        status.substringAfter(":", "").toLongOrNull()
            ?: status.filter { it.isDigit() }.toLongOrNull()
}
