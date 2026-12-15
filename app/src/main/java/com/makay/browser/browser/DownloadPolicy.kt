package com.makay.browser.browser

import android.app.DownloadManager
import android.webkit.MimeTypeMap
import java.net.URI

internal object DownloadPolicy {
    const val APK = "application/vnd.android.package-archive"

    fun mime(name: String, reported: String?): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "apk" -> APK
            "pdf" -> "application/pdf"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                ?: reported?.substringBefore(';')?.trim()?.takeIf { it.contains('/') && it != APK }
                ?: "*/*"
        }
    }

    fun referer(page: String?, target: String): String? = runCatching {
        val source = URI(page ?: return null)
        val dest = URI(target)
        if (source.scheme !in listOf("http", "https") || source.host == null ||
            source.userInfo != null || (source.scheme == "https" && dest.scheme != "https")) return null
        if (source.scheme == dest.scheme && source.authority == dest.authority)
            source.toASCIIString().substringBefore('#')
        else "${source.scheme}://${source.rawAuthority}/"
    }.getOrNull()

    fun safeName(raw: String): String {
        val name = raw.replace(Regex("""[\\/:*?"<>|\p{Cc}\p{Cf}]"""), "_").trim(' ', '.')
            .ifBlank { "indirme" }
        return if (name.length <= 100) name else name.take(80) + name.takeLast(20)
    }

    fun label(status: String): String = when (status.substringBefore(':')) {
        "completed" -> "İndirildi"
        "paused" -> "İndirme bekletiliyor"
        "queued", "pending" -> "Sırada"
        "running" -> "İndiriliyor"
        "failed" -> when (val reason = status.substringAfterLast(':').toIntOrNull()) {
            401, 403 -> "Erişim reddedildi. Oturumu kontrol edin."
            404, 410 -> "Dosya bulunamadı veya bağlantı süresi doldu."
            DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Depolama alanı yetersiz."
            DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "Aynı adlı dosya zaten var."
            DownloadManager.ERROR_DEVICE_NOT_FOUND, DownloadManager.ERROR_FILE_ERROR -> "Dosya kaydedilemedi."
            DownloadManager.ERROR_CANNOT_RESUME -> "İndirme sürdürülemedi."
            DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "Çok fazla yönlendirme."
            else -> "İndirme başarısız (kod $reason)"
        }
        else -> "Dosyaya erişilemiyor"
    }
}
