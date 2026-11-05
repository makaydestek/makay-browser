package com.makay.browser.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkImportParserTest {

    @Test
    fun parsesNetscapeHtml() {
        val html = """
            <!DOCTYPE NETSCAPE-Bookmark-file-1>
            <DL><p>
            <DT><H3>Haber</H3>
            <DL><p>
            <DT><A HREF="https://example.com/news">Haberler</A>
            </DL><p>
            </DL><p>
        """.trimIndent()
        val items = BookmarkImportParser.parse(html, preserveFolders = true)
        assertEquals(1, items.size)
        assertEquals("https://example.com/news", items[0].url)
        assertEquals("Haber", items[0].folder)
    }

    @Test
    fun parsesHtmlContentSavedAsTxt() {
        val txt = """
            <!DOCTYPE NETSCAPE-Bookmark-file-1>
            <META HTTP-EQUIV="Content-Type" CONTENT="text/html; charset=UTF-8">
            <DL><p>
            <DT><A HREF="https://samsung.example/page">Samsung Sayfa</A>
            </DL><p>
        """.trimIndent()
        val items = BookmarkImportParser.parse(txt, preserveFolders = false, fileNameHint = "bookmarks.txt")
        assertEquals(1, items.size)
        assertEquals("https://samsung.example/page", items[0].url)
    }

    @Test
    fun parsesPlainUrlList() {
        val text = """
            https://a.example
            Başlık | https://b.example/path
            https://c.example Başka Başlık
        """.trimIndent()
        val items = BookmarkImportParser.parse(text, preserveFolders = false)
        assertEquals(3, items.size)
        assertTrue(items.any { it.url == "https://b.example/path" && it.title == "Başlık" })
    }

    @Test
    fun parsesMarkdownLinks() {
        val text = "[Google](https://www.google.com/)\n[Örnek](https://example.org)"
        val items = BookmarkImportParser.parse(text, preserveFolders = false)
        assertEquals(2, items.size)
        assertEquals("Google", items.first { it.url.contains("google") }.title)
    }

    @Test
    fun parsesCsv() {
        val csv = """
            title,url
            Ana,https://home.example
            https://other.example,Diğer
        """.trimIndent()
        val items = BookmarkImportParser.parse(csv, preserveFolders = false)
        assertTrue(items.size >= 2)
        assertTrue(items.any { it.url == "https://home.example" })
    }

    @Test
    fun scrapesUrlsFromMessySamsungTxt() {
        // Samsung bazen HTML parçası + düz metin karışık .txt üretir
        val messy = """
            Yer imlerim
            https://www.sabah.com.tr/
            Bazı metin
            href="https://www.hurriyet.com.tr/ekonomi"
            www.ntv.com.tr/son-dakika
        """.trimIndent()
        val items = BookmarkImportParser.parse(messy, preserveFolders = false)
        assertTrue(items.size >= 2)
        assertTrue(items.any { it.url.contains("sabah.com.tr") })
    }

    @Test
    fun chromeHtmlWithAttributes() {
        val html = """
            <!DOCTYPE NETSCAPE-Bookmark-file-1>
            <META HTTP-EQUIV="Content-Type" CONTENT="text/html; charset=UTF-8">
            <DL><p>
            <DT><A HREF="https://news.ycombinator.com/" ADD_DATE="123" ICON="data:image/png;base64,xx">Hacker News</A>
            <DT><A HREF="https://github.com/makaydestek" ADD_DATE="456">Makay</A>
            </DL><p>
        """.trimIndent()
        val items = BookmarkImportParser.parse(html, preserveFolders = true)
        assertEquals(2, items.size)
    }

    @Test
    fun decodeUtf16LeBytes() {
        val original = "https://example.com/utf16\nBaşlık | https://tr.example/"
        val bytes = original.toByteArray(Charsets.UTF_16LE)
        val (text, enc) = BookmarkFileReader.decodeBest(bytes)
        assertTrue(enc.contains("UTF-16", ignoreCase = true) || text.contains("example.com"))
        val items = BookmarkImportParser.parse(text, preserveFolders = false)
        assertTrue(items.isNotEmpty())
    }
}
