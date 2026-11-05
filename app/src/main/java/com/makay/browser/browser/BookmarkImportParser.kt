package com.makay.browser.browser

/**
 * Çoklu format yer imi içe aktarma.
 *
 * Desteklenenler:
 * - Netscape HTML (.html / .htm) — Chrome, Firefox, Samsung, Edge
 * - HTML içeriği .txt uzantısıyla kaydedilmiş dosyalar (Samsung sıkça böyle dışa aktarır)
 * - Satır satır URL listesi (.txt)
 * - `başlık | url`, `başlık<TAB>url`, `url başlık`
 * - Markdown `[başlık](url)`
 * - Basit CSV `url,title` / `title,url`
 * - Chrome/Firefox masaüstü bookmarks JSON (roots…)
 */
object BookmarkImportParser {

    fun parse(
        text: String,
        preserveFolders: Boolean,
        flatFolder: String = "Genel",
        fileNameHint: String = ""
    ): List<ImportedBookmark> {
        val raw = text.trim().removePrefix("\uFEFF")
            .replace("\u0000", "") // UTF-16 artıklarından kalan null’lar
        if (raw.isBlank()) return emptyList()

        // 1) Netscape / HTML (uzantı .txt olsa bile — Samsung/Chrome)
        if (looksLikeHtmlBookmarks(raw)) {
            val htmlItems = BookmarkHtmlIO.parse(raw, preserveFolders, flatFolder)
            if (htmlItems.isNotEmpty()) return htmlItems
        }

        // 2) Chrome/Firefox / Samsung Bookmarks JSON
        if (looksLikeBookmarkJson(raw)) {
            val jsonItems = parseChromeStyleJson(raw, preserveFolders, flatFolder)
            if (jsonItems.isNotEmpty()) return jsonItems
        }

        // 3) Düz metin / CSV / Markdown
        val plain = parsePlainText(raw, flatFolder)
        if (plain.isNotEmpty()) return plain

        // 4) Kırık HTML — BookmarkHtmlIO bir kez daha
        if (raw.contains("href", true)) {
            val htmlItems = BookmarkHtmlIO.parse(raw, preserveFolders, flatFolder)
            if (htmlItems.isNotEmpty()) return htmlItems
        }

        // 5) Son çare: dosyadaki tüm http(s) URL’lerini tara
        val scraped = scrapeAllHttpUrls(raw, flatFolder)
        if (scraped.isNotEmpty()) return scraped

        return emptyList()
    }

    /** Her türlü dışa aktarımdan URL kurtarma. */
    fun scrapeAllHttpUrls(text: String, flatFolder: String = "Genel"): List<ImportedBookmark> {
        val folder = flatFolder.ifBlank { "Genel" }
        val out = LinkedHashMap<String, ImportedBookmark>()
        val pattern = Regex(
            """(?i)(?:href\s*=\s*["']?)?(https?://[^\s"'<>\\]+)|(?:["']url["']\s*:\s*["'])(https?://[^"']+)"""
        )
        pattern.findAll(text).forEach { m ->
            val rawUrl = (m.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
                ?: m.groupValues.getOrNull(2).orEmpty())
                .trim()
                .trimEnd(',', ';', '.', ')', ']', '}', '\\')
            val url = sanitizeUrl(rawUrl) ?: return@forEach
            val key = url.lowercase()
            if (key in out) return@forEach
            out[key] = ImportedBookmark(UrlUtils.displayHost(url), url, folder)
        }
        // www. örnekleri (şemasız)
        Regex("""(?i)(?<![/@\w])(www\.[^\s"'<>]+)""").findAll(text).forEach { m ->
            val url = sanitizeUrl("https://${m.groupValues[1].trimEnd(',', ';', '.')}") ?: return@forEach
            out.putIfAbsent(url.lowercase(), ImportedBookmark(UrlUtils.displayHost(url), url, folder))
        }
        return out.values.toList()
    }

    private fun sanitizeUrl(url: String): String? {
        var u = url.trim()
        // HTML entity
        u = u.replace("&amp;", "&")
        // Kırpık tırnak / entity kalıntısı
        u = u.removeSuffix("&quot;").removeSuffix("&#39;")
        if (!u.startsWith("http://", true) && !u.startsWith("https://", true)) return null
        // javascript / data değil
        if (u.contains("javascript:", true)) return null
        // Mantıklı uzunluk
        if (u.length < 10 || u.length > 2048) return null
        return u
    }

    fun looksLikeHtmlBookmarks(text: String): Boolean {
        val t = text.take(4000)
        return t.contains("NETSCAPE-Bookmark-file", ignoreCase = true) ||
            t.contains("<!DOCTYPE NETSCAPE", ignoreCase = true) ||
            (t.contains("<DL", ignoreCase = true) && t.contains("<A ", ignoreCase = true)) ||
            (t.contains("<H3", ignoreCase = true) && t.contains("HREF", ignoreCase = true)) ||
            Regex("""<a\s+[^>]*href\s*=""", RegexOption.IGNORE_CASE).containsMatchIn(t)
    }

    fun looksLikeBookmarkJson(text: String): Boolean {
        val t = text.trimStart()
        if (!t.startsWith("{")) return false
        return t.contains("\"roots\"") ||
            (t.contains("\"type\"") && t.contains("\"url\"") && t.contains("\"children\"")) ||
            (t.contains("\"uri\"") && t.contains("\"title\""))
    }

    private fun parsePlainText(text: String, flatFolder: String): List<ImportedBookmark> {
        val out = ArrayList<ImportedBookmark>()
        val folder = flatFolder.ifBlank { "Genel" }

        // Markdown linkleri (çok satırlı da olabilir)
        val md = Regex("""\[([^\]]*)\]\((https?://[^)\s]+)\)""", RegexOption.IGNORE_CASE)
        md.findAll(text).forEach { m ->
            val title = m.groupValues[1].trim().ifBlank { UrlUtils.displayHost(m.groupValues[2]) }
            out += ImportedBookmark(title, m.groupValues[2].trim(), folder)
        }

        text.lineSequence().forEach { lineRaw ->
            val line = lineRaw.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) return@forEach
            // Zaten markdown ile alındıysa satırı atla
            if (md.containsMatchIn(line) && out.any { line.contains(it.url) }) return@forEach

            parsePlainLine(line, folder)?.let { out += it }
        }

        val map = LinkedHashMap<String, ImportedBookmark>()
        out.forEach { map[it.url.lowercase()] = it }
        return map.values.toList()
    }

    private fun parsePlainLine(line: String, folder: String): ImportedBookmark? {
        // CSV: "title","url" veya url,title
        if (line.contains(',')) {
            val cols = splitCsv(line)
            if (cols.size >= 2) {
                val a = cols[0].trim().removeSurrounding("\"")
                val b = cols[1].trim().removeSurrounding("\"")
                when {
                    isHttp(a) -> return ImportedBookmark(
                        b.ifBlank { UrlUtils.displayHost(a) }, a, folder
                    )
                    isHttp(b) -> return ImportedBookmark(
                        a.ifBlank { UrlUtils.displayHost(b) }, b, folder
                    )
                }
            }
        }

        // title | url  veya  url | title
        if (line.contains('|')) {
            val parts = line.split('|', limit = 2).map { it.trim() }
            if (parts.size == 2) {
                when {
                    isHttp(parts[0]) -> return ImportedBookmark(
                        parts[1].ifBlank { UrlUtils.displayHost(parts[0]) }, parts[0], folder
                    )
                    isHttp(parts[1]) -> return ImportedBookmark(
                        parts[0].ifBlank { UrlUtils.displayHost(parts[1]) }, parts[1], folder
                    )
                }
            }
        }

        // title <TAB> url
        if (line.contains('\t')) {
            val parts = line.split('\t').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size >= 2) {
                when {
                    isHttp(parts[0]) -> return ImportedBookmark(
                        parts[1].ifBlank { UrlUtils.displayHost(parts[0]) }, parts[0], folder
                    )
                    isHttp(parts.last()) -> return ImportedBookmark(
                        parts.dropLast(1).joinToString(" ").ifBlank {
                            UrlUtils.displayHost(parts.last())
                        },
                        parts.last(),
                        folder
                    )
                }
            }
        }

        // Yalnız URL
        val onlyUrl = Regex("""^(https?://\S+)$""", RegexOption.IGNORE_CASE).find(line)
        if (onlyUrl != null) {
            val url = onlyUrl.groupValues[1].trimEnd(',', ';', '.')
            return ImportedBookmark(UrlUtils.displayHost(url), url, folder)
        }

        // URL + başlık veya başlık + URL (boşlukla)
        val urlInLine = Regex("""(https?://\S+)""", RegexOption.IGNORE_CASE).find(line) ?: return null
        val url = urlInLine.groupValues[1].trimEnd(',', ';', ')', ']', '"')
        val title = line.replace(urlInLine.value, "").trim()
            .trim(',', '-', '–', '|', ':', '"')
            .ifBlank { UrlUtils.displayHost(url) }
        return ImportedBookmark(title, url, folder)
    }

    private fun splitCsv(line: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out += sb.toString()
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        out += sb.toString()
        return out
    }

    private fun isHttp(s: String): Boolean =
        s.startsWith("http://", true) || s.startsWith("https://", true)

    /**
     * Chrome `Bookmarks` JSON / Firefox-benzeri ağaç.
     * Masaüstünden telefona kopyalanan dosyalar için.
     */
    private fun parseChromeStyleJson(
        text: String,
        preserveFolders: Boolean,
        flatFolder: String
    ): List<ImportedBookmark> {
        return runCatching {
            val root = org.json.JSONObject(text)
            val out = ArrayList<ImportedBookmark>()
            val roots = root.optJSONObject("roots")
            if (roots != null) {
                val keys = roots.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val node = roots.optJSONObject(key) ?: continue
                    walkJsonNode(
                        node,
                        folderStack = ArrayDeque(),
                        preserveFolders = preserveFolders,
                        flatFolder = flatFolder,
                        out = out
                    )
                }
            } else {
                walkJsonNode(
                    root,
                    folderStack = ArrayDeque(),
                    preserveFolders = preserveFolders,
                    flatFolder = flatFolder,
                    out = out
                )
            }
            val map = LinkedHashMap<String, ImportedBookmark>()
            out.forEach { map[it.url.lowercase()] = it }
            map.values.toList()
        }.getOrDefault(emptyList())
    }

    private fun walkJsonNode(
        node: org.json.JSONObject,
        folderStack: ArrayDeque<String>,
        preserveFolders: Boolean,
        flatFolder: String,
        out: MutableList<ImportedBookmark>
    ) {
        val type = node.optString("type").lowercase()
        val title = node.optString("name").ifBlank { node.optString("title") }
        val url = node.optString("url").ifBlank { node.optString("uri") }

        when {
            type == "url" || (url.startsWith("http", true) && type != "folder") -> {
                if (isHttp(url)) {
                    val folder = if (!preserveFolders) {
                        flatFolder
                    } else {
                        folderStack.filter { it.isNotBlank() }.joinToString(" / ")
                            .ifBlank { flatFolder }
                    }
                    out += ImportedBookmark(
                        title = title.ifBlank { UrlUtils.displayHost(url) },
                        url = url,
                        folder = folder
                    )
                }
            }
            else -> {
                val children = node.optJSONArray("children") ?: return
                val folderName = title.takeIf {
                    it.isNotBlank() && it.lowercase() !in setOf(
                        "bookmarks bar", "other bookmarks", "synced bookmarks",
                        "mobile bookmarks", "bookmark menu", "toolbar", "unfiled",
                        "menu", "tags", "yer imleri çubuğu", "diğer yer imleri"
                    )
                }
                if (folderName != null) folderStack.addLast(folderName)
                for (i in 0 until children.length()) {
                    val child = children.optJSONObject(i) ?: continue
                    walkJsonNode(child, folderStack, preserveFolders, flatFolder, out)
                }
                if (folderName != null && folderStack.isNotEmpty()) folderStack.removeLast()
            }
        }
    }
}
