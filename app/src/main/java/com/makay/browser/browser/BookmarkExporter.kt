package com.makay.browser.browser

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.makay.browser.data.db.BookmarkEntity
import java.io.File

object BookmarkExporter {

    fun buildHtml(bookmarks: List<BookmarkEntity>, preserveFolders: Boolean): String {
        val grouped = bookmarks.groupBy { it.folder.ifBlank { "Genel" } }
            .mapValues { (_, rows) -> rows.map { it.title to it.url } }
        return BookmarkHtmlIO.exportGrouped(grouped, preserveFolders)
    }

    /** Paylaşım için cache’e yazar; tek tıkla diğer tarayıcıya gönderilir. */
    fun writeShareUri(context: Context, html: String): Uri {
        val dir = File(context.cacheDir, "bookmarks").apply { mkdirs() }
        val file = File(dir, "makay-bookmarks.html")
        file.writeText(html, Charsets.UTF_8)
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun shareIntent(context: Context, uri: Uri): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Makay Browser yer imleri")
            putExtra(Intent.EXTRA_TEXT, "Makay Browser yer imi yedeği (HTML)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = android.content.ClipData.newUri(
                context.contentResolver,
                "bookmarks",
                uri
            )
        }
    }

    /** İndirilenler’e kaydet — diğer tarayıcılar tek tıkla içe aktarabilsin. */
    fun saveToDownloads(context: Context, html: String, fileName: String = "makay-bookmarks.html"): Uri? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/html")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                resolver.openOutputStream(uri)?.use { it.write(html.toByteArray(Charsets.UTF_8)) }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                dir.mkdirs()
                val file = File(dir, fileName)
                file.writeText(html, Charsets.UTF_8)
                Uri.fromFile(file)
            }
        }.getOrNull()
    }
}
