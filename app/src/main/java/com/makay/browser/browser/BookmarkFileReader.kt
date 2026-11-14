package com.makay.browser.browser

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

data class BookmarkFileContent(
    val text: String,
    val displayName: String,
    val encodingUsed: String,
    val byteSize: Int
)

/**
 * Yer imi dosyasını kodlamadan bağımsız okur.
 * Samsung/Chrome dışa aktarımları sıkça UTF-16 veya Windows-1254 olur;
 * yalnızca UTF-8 denemek boş/bozuk metin üretir.
 */
object BookmarkFileReader {

    /** D21: Sınırsız okuma GB'lık dosyada OOM — en fazla 20 MB. */
    private const val MAX_BYTES = 20L * 1024 * 1024

    fun read(resolver: ContentResolver, uri: Uri): BookmarkFileContent {
        val name = queryDisplayName(resolver, uri)
        val stream = resolver.openInputStream(uri)
            ?: error("Dosya açılamadı (izin veya yol)")
        val bytes = stream.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                // D21: Sınırı aşınca null dön → açıkça hata ver (OOM değil)
                if (total > MAX_BYTES) return@use null
                out.write(buf, 0, n)
            }
            out.toByteArray()
        } ?: error("Dosya çok büyük (en fazla ${MAX_BYTES / (1024 * 1024)} MB)")
        if (bytes.isEmpty()) error("Dosya boş")

        val (text, enc) = decodeBest(bytes)
        if (text.isBlank()) error("Dosya metin olarak okunamadı")
        return BookmarkFileContent(
            text = text,
            displayName = name,
            encodingUsed = enc,
            byteSize = bytes.size
        )
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String {
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
                }
        }.getOrNull().orEmpty().ifBlank {
            uri.lastPathSegment.orEmpty()
        }
    }

    fun decodeBest(bytes: ByteArray): Pair<String, String> {
        // BOM
        when {
            bytes.size >= 3 &&
                bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8) to "UTF-8-BOM"
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                return String(bytes, StandardCharsets.UTF_16LE) to "UTF-16LE"
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                return String(bytes, StandardCharsets.UTF_16BE) to "UTF-16BE"
        }

        // UTF-16 LE without BOM (null bytes between ASCII) — Samsung .txt sık
        if (looksLikeUtf16Le(bytes)) {
            runCatching {
                val t = String(bytes, StandardCharsets.UTF_16LE)
                if (score(t) > 0) return t to "UTF-16LE*"
            }
        }

        val candidates = listOf(
            StandardCharsets.UTF_8,
            charsetOrNull("windows-1254"),
            charsetOrNull("ISO-8859-9"),
            StandardCharsets.ISO_8859_1,
            StandardCharsets.UTF_16LE,
            StandardCharsets.UTF_16BE
        ).filterNotNull()

        var best: Pair<String, String>? = null
        var bestScore = -1
        for (cs in candidates) {
            val decoded = decodeLenient(bytes, cs) ?: continue
            val s = score(decoded)
            if (s > bestScore) {
                bestScore = s
                best = decoded to cs.name()
            }
        }
        return best ?: (String(bytes, StandardCharsets.UTF_8) to "UTF-8")
    }

    private fun looksLikeUtf16Le(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        var nulOdd = 0
        val n = minOf(bytes.size, 200)
        for (i in 0 until n step 2) {
            if (i + 1 < n && bytes[i + 1] == 0.toByte() && bytes[i] != 0.toByte()) nulOdd++
        }
        return nulOdd >= 8
    }

    private fun decodeLenient(bytes: ByteArray, charset: Charset): String? {
        return runCatching {
            val decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE)
            decoder.decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        }.getOrNull()
    }

    private fun charsetOrNull(name: String): Charset? =
        runCatching { Charset.forName(name) }.getOrNull()

    /** Yer imi içeriğine benzerlik skoru. */
    private fun score(text: String): Int {
        if (text.isBlank()) return -1
        val sample = text.take(50_000)
        var s = 0
        if (sample.contains("http://", true) || sample.contains("https://", true)) s += 50
        if (sample.contains("NETSCAPE", true) || sample.contains("<A ", true) ||
            sample.contains("<a ", true) || sample.contains("HREF", true)
        ) s += 40
        if (sample.contains("\"roots\"") || sample.contains("\"children\"")) s += 30
        // Çok fazla replacement char = yanlış kodlama
        val bad = sample.count { it == '\uFFFD' }
        s -= bad * 3
        // Kontrol karakterleri (BOM hariç)
        val ctrl = sample.count { it < ' ' && it != '\n' && it != '\r' && it != '\t' }
        s -= ctrl
        return s
    }
}
