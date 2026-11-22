package com.makay.browser.browser

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Yerel önbellekli ABP kural alt kümesi: alan adı engelleri ve siteye özel CSS. */
internal class FilterSubscriptions(context: Context) {
    private val directory = context.applicationContext.filesDir
    @Volatile private var lists: List<Rules> = emptyList()

    @Synchronized
    fun refresh() {
        val cachedLists = sources.associate { (name, _) ->
            val file = AtomicFile(File(directory, "filters-$name.txt"))
            name to runCatching { parse(file.readFully()) }.getOrNull()
        }
        lists = cachedLists.values.filterNotNull()
        val loaded = sources.map { (name, url) ->
            val file = AtomicFile(File(directory, "filters-$name.txt"))
            val cached = cachedLists[name]
            if (cached != null && System.currentTimeMillis() - file.baseFile.lastModified() in 0 until maxAge) {
                return@map cached
            }
            runCatching {
                val bytes = download(url)
                val rules = parse(bytes)
                val output = file.startWrite()
                try {
                    output.write(bytes)
                    file.finishWrite(output)
                } catch (e: Exception) {
                    file.failWrite(output)
                    throw e
                }
                rules
            }.getOrNull() ?: cached
        }
        lists = loaded.filterNotNull()
    }

    fun blocks(host: String): Boolean {
        val snapshot = lists
        val domains = suffixes(host)
        return snapshot.any { rules -> domains.any { it in rules.blocked } } &&
            snapshot.none { rules -> domains.any { it in rules.allowed } }
    }

    fun cosmeticScript(host: String): String? {
        val domains = suffixes(host)
        val snapshot = lists
        val exceptions = snapshot.flatMap { rules ->
            rules.cosmeticExceptions[""].orEmpty() + domains.flatMap { rules.cosmeticExceptions[it].orEmpty() }
        }.toSet()
        val selectors = snapshot.flatMap { rules ->
            domains.flatMap { rules.cosmetic[it].orEmpty() }
        }.filter { rule ->
            rule.selector !in exceptions && rule.excluded.none { it in domains }
        }.map { it.selector }.distinct()
        if (selectors.isEmpty()) return null
        return """
            (function() {
              if (location.hostname.toLowerCase() !== ${JSONObject.quote(host)} ||
                  !document.documentElement || document.getElementById('makay-subscription-css')) return;
              var style = document.createElement('style');
              style.id = 'makay-subscription-css';
              (document.head || document.documentElement).appendChild(style);
              if (!style.sheet) return;
              ${JSONArray(selectors)}.forEach(function(selector) {
                try { style.sheet.insertRule(selector + '{display:none!important}'); } catch (e) {}
              });
            })();
        """.trimIndent()
    }

    private fun download(url: String): ByteArray {
        val connection = URL(url).openConnection() as HttpsURLConnection
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.instanceFollowRedirects = false
        try {
            check(connection.responseCode == 200)
            return connection.inputStream.use { input ->
                val bytes = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                val deadline = android.os.SystemClock.elapsedRealtime() + 30_000
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    check(bytes.size() + count <= maxBytes && android.os.SystemClock.elapsedRealtime() < deadline)
                    bytes.write(buffer, 0, count)
                }
                bytes.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(bytes: ByteArray): Rules {
        val rules = Rules()
        bytes.toString(Charsets.UTF_8).lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("!") || line.startsWith("[")) return@forEach
            val exception = line.startsWith("@@")
            val network = line.removePrefix("@@")
            if (network.startsWith("||") && network.endsWith("^")) {
                val host = network.substring(2, network.lastIndex).lowercase()
                if (domain.matches(host)) (if (exception) rules.allowed else rules.blocked).add(host)
                return@forEach
            }
            val cosmeticException = "#@#" in line
            val separator = if (cosmeticException) "#@#" else "##"
            val split = line.indexOf(separator)
            if (split < 0 || (split == 0 && !cosmeticException)) return@forEach
            val selector = line.substring(split + separator.length)
            // Yalnız CSS seçicisi kabul edilir; scriptlet, CSS bildirimi ve usul kuralları çalıştırılmaz.
            if (selector.isBlank() || selector.length > 512 || selector.any { it in "{};\\@\u0000" } ||
                ":has-text(" in selector || ":matches-" in selector || selector.startsWith("+")) return@forEach
            val hosts = line.substring(0, split).lowercase().split(',')
            if (hosts.any { it.isNotEmpty() && !domain.matches(it.removePrefix("~")) }) return@forEach
            val excluded = hosts.filter { it.startsWith("~") }.map { it.drop(1) }.toSet()
            for (host in hosts.filterNot { it.startsWith("~") }) {
                if (cosmeticException && excluded.isEmpty()) {
                    rules.cosmeticExceptions.getOrPut(host) { mutableSetOf() }.add(selector)
                } else if (!cosmeticException && host.isNotEmpty()) {
                    rules.cosmetic.getOrPut(host) { mutableListOf() }.add(CosmeticRule(selector, excluded))
                }
            }
        }
        check(rules.blocked.size >= 10)
        return rules
    }

    private fun suffixes(host: String): List<String> =
        generateSequence(host) { it.substringAfter('.', "").takeIf(String::isNotEmpty) }.toList()

    private data class CosmeticRule(val selector: String, val excluded: Set<String>)
    private class Rules {
        val blocked = hashSetOf<String>()
        val allowed = hashSetOf<String>()
        val cosmetic = hashMapOf<String, MutableList<CosmeticRule>>()
        val cosmeticExceptions = hashMapOf<String, MutableSet<String>>()
    }

    private companion object {
        const val maxAge = 24L * 60 * 60 * 1000
        const val maxBytes = 8 * 1024 * 1024
        val domain = Regex("(?:[a-z0-9-]+\\.)+[a-z0-9-]+")
        val sources = listOf(
            "easylist" to "https://easylist.to/easylist/easylist.txt",
            "turkish" to "https://filters.adtidy.org/extension/chromium/filters/13.txt"
        )
    }
}
