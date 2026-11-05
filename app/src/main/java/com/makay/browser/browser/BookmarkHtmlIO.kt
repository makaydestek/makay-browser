package com.makay.browser.browser

data class ImportedBookmark(
    val title: String,
    val url: String,
    val folder: String
)

/**
 * Netscape Bookmark File Format (Chrome / Samsung / Firefox dışa aktarım HTML).
 */
object BookmarkHtmlIO {

    private val rootFolderNames = setOf(
        "bookmarks",
        "bookmarks bar",
        "bookmark bar",
        "other bookmarks",
        "mobile bookmarks",
        "yer imleri",
        "yer imleri çubuğu",
        "favoriler",
        "favorites",
        "favorites bar"
    )

    fun parse(
        html: String,
        preserveFolders: Boolean,
        flatFolder: String = "Genel"
    ): List<ImportedBookmark> {
        val out = ArrayList<ImportedBookmark>()
        val folderStack = ArrayDeque<String>()
        val doc = html.replace("\r\n", "\n").replace('\r', '\n')
        val lower = doc.lowercase()
        var i = 0

        while (i < doc.length) {
            when {
                lower.startsWith("</dl", i) -> {
                    if (folderStack.isNotEmpty()) folderStack.removeLast()
                    i = skipTagEnd(doc, i)
                }
                lower.startsWith("<h3", i) -> {
                    val close = lower.indexOf("</h3>", i)
                    if (close < 0) {
                        i++
                        continue
                    }
                    val innerStart = doc.indexOf('>', i) + 1
                    if (innerStart <= 0 || innerStart >= close) {
                        i = close + 5
                        continue
                    }
                    val name = stripTags(doc.substring(innerStart, close)).trim().ifBlank { "Klasör" }
                    folderStack.addLast(name)
                    i = close + 5
                }
                lower.startsWith("<a ", i) ||
                    lower.startsWith("<a\t", i) ||
                    lower.startsWith("<a\n", i) ||
                    lower.startsWith("<a\r", i) ||
                    lower.startsWith("<a>", i) -> {
                    val tagEnd = doc.indexOf('>', i)
                    if (tagEnd < 0) {
                        i++
                        continue
                    }
                    val close = lower.indexOf("</a>", tagEnd)
                    if (close < 0) {
                        i++
                        continue
                    }
                    val href = extractHref(doc.substring(i, tagEnd + 1))?.trim().orEmpty()
                    if (href.startsWith("http://", true) || href.startsWith("https://", true)) {
                        val title = stripTags(doc.substring(tagEnd + 1, close)).trim()
                            .ifBlank { UrlUtils.displayHost(href) }
                        out += ImportedBookmark(
                            title = title,
                            url = href,
                            folder = resolveFolder(folderStack, preserveFolders, flatFolder)
                        )
                    }
                    i = close + 4
                }
                else -> i++
            }
        }

        if (out.isEmpty()) {
            val hrefRegex = Regex(
                """<a\s+[^>]*href\s*=\s*["']([^"']+)["'][^>]*>(.*?)</a>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            )
            hrefRegex.findAll(doc).forEach { m ->
                val href = decodeHtml(m.groupValues[1]).trim()
                if (!href.startsWith("http://", true) && !href.startsWith("https://", true)) return@forEach
                val title = stripTags(m.groupValues[2]).trim().ifBlank { UrlUtils.displayHost(href) }
                out += ImportedBookmark(title, href, flatFolder)
            }
        }

        val map = LinkedHashMap<String, ImportedBookmark>()
        out.forEach { map[it.url.lowercase()] = it }
        return map.values.toList()
    }

    fun exportGrouped(
        byFolder: Map<String, List<Pair<String, String>>>,
        preserveFolders: Boolean = true
    ): String {
        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
        sb.appendLine("<!-- This is an automatically generated file.")
        sb.appendLine("     It will be read and overwritten.")
        sb.appendLine("     DO NOT EDIT! -->")
        sb.appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
        sb.appendLine("<TITLE>Bookmarks</TITLE>")
        sb.appendLine("<H1>Bookmarks</H1>")
        sb.appendLine("<DL><p>")
        if (preserveFolders) {
            byFolder.toSortedMap().forEach { (folder, rows) ->
                val name = folder.ifBlank { "Genel" }
                sb.appendLine("    <DT><H3>${escapeHtml(name)}</H3>")
                sb.appendLine("    <DL><p>")
                rows.forEach { (title, url) ->
                    sb.appendLine(
                        "        <DT><A HREF=\"${escapeAttr(url)}\">${escapeHtml(title)}</A>"
                    )
                }
                sb.appendLine("    </DL><p>")
            }
        } else {
            byFolder.values.flatten().forEach { (title, url) ->
                sb.appendLine("    <DT><A HREF=\"${escapeAttr(url)}\">${escapeHtml(title)}</A>")
            }
        }
        sb.appendLine("</DL><p>")
        return sb.toString()
    }

    private fun resolveFolder(
        stack: ArrayDeque<String>,
        preserveFolders: Boolean,
        flatFolder: String
    ): String {
        if (!preserveFolders) return flatFolder.ifBlank { "Genel" }
        val path = stack.filterNot { it.lowercase() in rootFolderNames }
        return when {
            path.isEmpty() -> flatFolder.ifBlank { "Genel" }
            path.size == 1 -> path.first()
            else -> path.joinToString(" / ")
        }
    }

    private fun skipTagEnd(doc: String, from: Int): Int {
        val end = doc.indexOf('>', from)
        return if (end < 0) doc.length else end + 1
    }

    private fun extractHref(tag: String): String? {
        // "url" | 'url' | url (tırnaksız — bazı OEM dışa aktarımları)
        val m = Regex(
            """href\s*=\s*(?:["']([^"']+)["']|([^\s>]+))""",
            RegexOption.IGNORE_CASE
        ).find(tag) ?: return null
        val raw = m.groupValues[1].ifBlank { m.groupValues[2] }
        return decodeHtml(raw)
    }

    private fun stripTags(s: String): String =
        decodeHtml(s.replace(Regex("<[^>]+>"), "")).trim()

    private fun decodeHtml(s: String): String {
        var t = s
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
        t = t.replace(Regex("&#(\\d+);")) { mr ->
            mr.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: mr.value
        }
        return t
    }

    private fun escapeHtml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun escapeAttr(s: String): String =
        escapeHtml(s).replace("\"", "&quot;")
}
