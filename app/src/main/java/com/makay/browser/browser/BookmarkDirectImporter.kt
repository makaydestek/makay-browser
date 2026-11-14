package com.makay.browser.browser

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

data class DirectImportResult(
    val items: List<ImportedBookmark>,
    val source: String
)

/**
 * Diğer tarayıcılardan tek tıkla yer imi okuma.
 * 1) Bilinen ContentProvider’lar
 * 2) İndirilenler’deki son HTML dışa aktarım dosyaları
 */
object BookmarkDirectImporter {

    private data class ProviderSpec(
        val packages: Set<String>,
        val uris: List<Uri>,
        val sourceLabel: String
    )

    private val PROVIDERS = listOf(
        ProviderSpec(
            packages = setOf("com.android.chrome", "com.chrome.beta", "com.chrome.dev"),
            uris = listOf(
                Uri.parse("content://com.android.chrome.browser/bookmarks"),
                Uri.parse("content://com.android.chrome.browser/bookmarks/bookmarks"),
                Uri.parse("content://com.chrome.browser/bookmarks")
            ),
            sourceLabel = "Chrome"
        ),
        ProviderSpec(
            packages = setOf("com.sec.android.app.sbrowser"),
            uris = listOf(
                Uri.parse("content://com.sec.android.app.sbrowser.browser/bookmarks"),
                Uri.parse("content://com.sec.android.app.sbrowser/bookmarks")
            ),
            sourceLabel = "Samsung Internet"
        ),
        ProviderSpec(
            packages = setOf("org.mozilla.firefox", "org.mozilla.firefox_beta"),
            uris = listOf(
                Uri.parse("content://org.mozilla.firefox.db.browser/bookmarks"),
                Uri.parse("content://org.mozilla.firefox.provider.bookmarks/bookmarks"),
                Uri.parse("content://org.mozilla.firefox/bookmarks")
            ),
            sourceLabel = "Firefox"
        ),
        ProviderSpec(
            packages = setOf("com.microsoft.emmx"),
            uris = listOf(
                Uri.parse("content://com.microsoft.emmx.browser/bookmarks"),
                Uri.parse("content://com.microsoft.emmx/bookmarks")
            ),
            sourceLabel = "Edge"
        ),
        ProviderSpec(
            packages = setOf("com.opera.browser", "com.opera.mini.native"),
            uris = listOf(Uri.parse("content://com.opera.browser/bookmarks")),
            sourceLabel = "Opera"
        ),
        ProviderSpec(
            packages = setOf("com.brave.browser"),
            uris = listOf(Uri.parse("content://com.brave.browser/bookmarks")),
            sourceLabel = "Brave"
        ),
        ProviderSpec(
            packages = setOf("com.android.browser", "com.google.android.browser"),
            uris = listOf(
                Uri.parse("content://browser/bookmarks"),
                Uri.parse("content://com.android.browser/bookmarks")
            ),
            sourceLabel = "Sistem tarayıcısı"
        )
    )

    private val exportNameHints = listOf(
        "bookmark", "bookmarks", "yerimi", "yer_imi", "yer-imi", "favori", "favorites",
        "netscape", "samsung", "sbrowser", "chrome", "firefox", "edge"
    )

    private val exportExtensions = listOf(".html", ".htm", ".txt", ".json", ".csv")

    /** D21: Yer imi dışa aktarım dosyaları küçük olsa da sınırsız okuma OOM üretir. */
    private const val MAX_IMPORT_BYTES = 20L * 1024 * 1024

    /** D21: İçerik imzası — dosya adı ipucu yoksa gerçek yer imi dosyası mı? */
    private fun looksLikeBookmarkFile(text: String, name: String): Boolean {
        val lowerName = name.lowercase()
        if (exportNameHints.any { lowerName.contains(it) }) return true
        val head = text.take(8192)
        return head.contains("NETSCAPE-BookmarkFile", true) ||
            head.contains("<DL>", true) ||
            head.contains("bookmark_bar", true) ||
            head.contains("\"roots\"", true) ||
            (head.contains("<!doctype", true) && head.contains("bookmark", true))
    }

    fun importFromBrowser(
        context: Context,
        packageName: String,
        preserveFolders: Boolean,
        flatFolder: String = "Genel"
    ): DirectImportResult? {
        val spec = PROVIDERS.firstOrNull { packageName in it.packages }
        val folderFallback = if (preserveFolders) {
            spec?.sourceLabel ?: flatFolder
        } else {
            flatFolder
        }

        // 1) ContentProvider
        if (spec != null) {
            for (uri in spec.uris) {
                val items = queryProvider(context.contentResolver, uri, preserveFolders, folderFallback)
                if (items.isNotEmpty()) {
                    return DirectImportResult(items, "${spec.sourceLabel} (doğrudan)")
                }
            }
            // Pakete ait provider authority tara
            val scanned = scanPackageProviders(context, packageName, preserveFolders, folderFallback)
            if (scanned.isNotEmpty()) {
                return DirectImportResult(scanned, "${spec.sourceLabel} (doğrudan)")
            }
        }

        // 2) İndirilenler’de HTML / TXT / JSON yedek
        val file = findRecentBookmarkExport(context, packageName, spec?.sourceLabel)
        if (file != null) {
            val items = BookmarkImportParser.parse(
                file.first,
                preserveFolders,
                folderFallback,
                fileNameHint = file.second
            )
            if (items.isNotEmpty()) {
                return DirectImportResult(items, file.second)
            }
        }

        return null
    }

    /** Herhangi bir tarayıcı seçmeden: provider + son HTML */
    fun importBestEffort(
        context: Context,
        preserveFolders: Boolean,
        flatFolder: String = "Genel"
    ): DirectImportResult? {
        for (spec in PROVIDERS) {
            for (uri in spec.uris) {
                val items = queryProvider(
                    context.contentResolver,
                    uri,
                    preserveFolders,
                    if (preserveFolders) spec.sourceLabel else flatFolder
                )
                if (items.isNotEmpty()) {
                    return DirectImportResult(items, "${spec.sourceLabel} (doğrudan)")
                }
            }
        }
        val file = findRecentBookmarkExport(context, null, null)
        if (file != null) {
            val items = BookmarkImportParser.parse(
                file.first,
                preserveFolders,
                flatFolder,
                fileNameHint = file.second
            )
            if (items.isNotEmpty()) return DirectImportResult(items, file.second)
        }
        return null
    }

    private fun scanPackageProviders(
        context: Context,
        packageName: String,
        preserveFolders: Boolean,
        flatFolder: String
    ): List<ImportedBookmark> {
        val pm = context.packageManager
        val info = runCatching {
            pm.getPackageInfo(packageName, android.content.pm.PackageManager.GET_PROVIDERS)
        }.getOrNull() ?: return emptyList()
        val providers = info.providers ?: return emptyList()
        val out = ArrayList<ImportedBookmark>()
        for (p in providers) {
            val auth = p.authority ?: continue
            if (!auth.contains("bookmark", ignoreCase = true) &&
                !auth.contains("browser", ignoreCase = true)
            ) {
                continue
            }
            val candidates = listOf(
                Uri.parse("content://$auth/bookmarks"),
                Uri.parse("content://$auth")
            )
            for (uri in candidates) {
                val items = queryProvider(context.contentResolver, uri, preserveFolders, flatFolder)
                if (items.isNotEmpty()) {
                    out.clear()
                    out.addAll(items)
                    return out
                }
            }
        }
        return emptyList()
    }

    private fun queryProvider(
        resolver: ContentResolver,
        uri: Uri,
        preserveFolders: Boolean,
        flatFolder: String
    ): List<ImportedBookmark> {
        val cursor = runCatching {
            resolver.query(uri, null, null, null, null)
        }.getOrNull() ?: return emptyList()
        return cursor.use { c -> readBookmarkCursor(c, preserveFolders, flatFolder) }
    }

    private fun readBookmarkCursor(
        c: Cursor,
        preserveFolders: Boolean,
        flatFolder: String
    ): List<ImportedBookmark> {
        if (c.count <= 0) return emptyList()
        val titleIdx = indexOf(c, "title", "TITLE", "name", "NAME")
        val urlIdx = indexOf(c, "url", "URL", "uri", "URI", "bookmark", "BOOKMARK")
        val folderIdx = indexOf(c, "folder", "FOLDER", "parent", "PARENT", "foldername", "path")
        val typeIdx = indexOf(c, "type", "TYPE", "bookmark", "BOOKMARK")
        val isBookmarkIdx = indexOf(c, "bookmark", "BOOKMARK", "bookmarktype")

        if (urlIdx < 0 && titleIdx < 0) return emptyList()

        val out = ArrayList<ImportedBookmark>()
        while (c.moveToNext()) {
            val url = if (urlIdx >= 0) c.getStringSafe(urlIdx)?.trim().orEmpty() else ""
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) continue

            // Klasör satırlarını atla (url yok / type=folder)
            if (typeIdx >= 0) {
                val t = c.getStringSafe(typeIdx)?.lowercase().orEmpty()
                if (t.contains("folder") || t == "2") continue
            }
            if (isBookmarkIdx >= 0) {
                val flag = runCatching { c.getInt(isBookmarkIdx) }.getOrNull()
                // Bazı sağlayıcılarda bookmark=1 yer imi, 0 geçmiş
                if (flag == 0) {
                    // url http ise yine de al (Chrome bazen farklı)
                }
            }

            val title = (if (titleIdx >= 0) c.getStringSafe(titleIdx) else null)
                ?.trim()
                ?.ifBlank { null }
                ?: UrlUtils.displayHost(url)
            val folder = if (preserveFolders) {
                (if (folderIdx >= 0) c.getStringSafe(folderIdx) else null)
                    ?.trim()
                    ?.takeIf { it.isNotBlank() && !it.matches(Regex("\\d+")) }
                    ?: flatFolder
            } else {
                flatFolder
            }
            out += ImportedBookmark(title, url, folder)
        }
        val map = LinkedHashMap<String, ImportedBookmark>()
        out.forEach { map[it.url.lowercase()] = it }
        return map.values.toList()
    }

    private fun indexOf(c: Cursor, vararg names: String): Int {
        for (n in names) {
            val i = c.getColumnIndex(n)
            if (i >= 0) return i
        }
        // case-insensitive
        for (i in 0 until c.columnCount) {
            val name = c.getColumnName(i) ?: continue
            if (names.any { it.equals(name, true) }) return i
        }
        return -1
    }

    private fun Cursor.getStringSafe(index: Int): String? =
        runCatching {
            if (isNull(index)) null else getString(index)
        }.getOrNull()

    private fun isExportFileName(name: String): Boolean {
        val lower = name.lowercase()
        if (exportExtensions.none { lower.endsWith(it) }) return false
        // Genel isimler: bookmarks.txt, Samsung Internet Bookmarks.html, ...
        if (exportNameHints.any { lower.contains(it) }) return true
        // D21: .txt/.json/.csv evrensel dosya adlarıdır — ipucu olmadan yer imi
        // sayılmaz (rahatça yanlış dosya içe aktarılıyordu). HTML adayı kalır;
        // son karar içerik imzası + parse ile verilir (bkz. looksLikeBookmarkFile).
        return lower.endsWith(".html") || lower.endsWith(".htm")
    }

    private fun findRecentBookmarkExport(
        context: Context,
        packageName: String?,
        sourceLabel: String?
    ): Pair<String, String>? {
        val candidates = mutableListOf<Pair<File, Long>>()

        // MediaStore Downloads
        runCatching {
            val collection = if (Build.VERSION.SDK_INT >= 29) {
                MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Files.getContentUri("external")
            }
            val projection = arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.DATA
            )
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                MediaStore.MediaColumns.DATE_MODIFIED + " DESC"
            )?.use { c ->
                val nameIdx = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val dateIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val dataIdx = c.getColumnIndex(MediaStore.MediaColumns.DATA)
                var n = 0
                while (c.moveToNext() && n < 120) {
                    n++
                    val name = c.getStringSafe(nameIdx) ?: continue
                    if (!isExportFileName(name)) continue
                    val path = if (dataIdx >= 0) c.getStringSafe(dataIdx) else null
                    val modified = if (dateIdx >= 0) c.getLong(dateIdx) else 0L
                    if (!path.isNullOrBlank()) {
                        val f = File(path)
                        if (f.isFile && f.canRead()) candidates += f to modified
                    }
                }
            }
        }

        // Klasik Downloads klasörü
        runCatching {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            dir?.listFiles()
                ?.filter { it.isFile && isExportFileName(it.name) }
                ?.forEach { candidates += it to it.lastModified() / 1000 }
        }

        // Uygulama önbelleği
        runCatching {
            File(context.cacheDir, "bookmarks").listFiles()
                ?.filter { it.isFile && isExportFileName(it.name) }
                ?.forEach { candidates += it to it.lastModified() / 1000 }
        }

        val ranked = candidates
            .distinctBy { it.first.absolutePath }
            .sortedByDescending { it.second }
            .map { it.first }

        val preferred = ranked.filter { f ->
            val n = f.name.lowercase()
            when {
                sourceLabel != null &&
                    n.contains(sourceLabel.lowercase().substringBefore(' ')) -> true
                packageName?.contains("chrome", true) == true && n.contains("chrome") -> true
                packageName?.contains("firefox", true) == true && n.contains("firefox") -> true
                packageName?.contains("sbrowser", true) == true &&
                    (n.contains("samsung") || n.contains("sbrowser") || n.contains("internet")) -> true
                else -> false
            }
        }.ifEmpty { ranked }

        for (file in preferred.take(8)) {
            // D21: Boyut sınırı — GB'lık dosya readText ile OOM çökertiyordu
            if (!file.isFile || file.length() > MAX_IMPORT_BYTES) continue
            val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: continue
            // D21: İçerik doğrulaması — dosya adı ipucu yoksa yer imi imzası aranır
            if (!looksLikeBookmarkFile(text, file.name)) continue
            val parsed = BookmarkImportParser.parse(
                text,
                preserveFolders = true,
                flatFolder = "Genel",
                fileNameHint = file.name
            )
            if (parsed.isNotEmpty()) return text to file.name
        }
        return null
    }
}
