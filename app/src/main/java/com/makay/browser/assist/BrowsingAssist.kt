package com.makay.browser.assist

/** Offline extractive page helper. It does not send page contents to a server. */
object BrowsingAssist {
    private val stopWords = setOf(
        "ve", "veya", "ile", "için", "bir", "bu", "şu", "o", "de", "da", "ki", "mi", "mı",
        "mu", "mü", "daha", "çok", "gibi", "olarak", "olan", "the", "and", "for", "with",
        "from", "that", "this", "are", "was", "were", "you", "your", "have", "has", "what",
        "when", "where", "which", "who", "how", "does", "did", "is", "are"
    )
    private val sentenceBreak = Regex("(?<=[.!?])\\s+|\\n+")
    private val tokenPattern = Regex("[\\p{L}\\p{N}]{3,}")

    private fun sentences(text: String): List<String> = text
        .replace(Regex("\\s+"), " ")
        .split(sentenceBreak)
        .map { it.trim().trim('•', '-', '–', '|') }
        .filter { it.length in 35..600 && it.count { c -> c.isLetter() } >= 20 }
        .distinctBy { it.lowercase() }

    private fun terms(text: String): List<String> = tokenPattern.findAll(text.lowercase())
        .map { it.value }
        .filterNot { it in stopWords }
        .toList()

    fun summarize(title: String, text: String, maxSentences: Int = 5): String {
        if (text.isBlank()) return "Özetlenecek içerik bulunamadı."
        val parts = sentences(text)
        if (parts.isEmpty()) return "Başlık: $title\n\n${text.trim().take(500)}"

        val frequencies = terms(text).groupingBy { it }.eachCount()
        val ranked = parts.mapIndexed { index, sentence ->
            val words = terms(sentence).distinct()
            val relevance = words.sumOf { (frequencies[it] ?: 0).toDouble() / (1 + kotlin.math.ln(1.0 + (frequencies[it] ?: 0))) }
            val lengthPenalty = if (sentence.length > 280) 0.8 else 1.0
            (index to sentence) to relevance * lengthPenalty
        }
        val selected = ranked.sortedByDescending { it.second }
            .take(maxSentences.coerceIn(1, 8))
            .map { it.first }
            .sortedBy { it.first }
        return buildString {
            if (title.isNotBlank()) append("Başlık: ").append(title.trim()).append("\n\n")
            selected.forEach { append("• ").append(it.second).append("\n\n") }
        }.trim()
    }

    fun keywords(text: String, limit: Int = 12): List<String> = terms(text)
        .groupingBy { it }.eachCount()
        .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .take(limit.coerceIn(1, 30))
        .map { it.key }

    fun answer(question: String, pageText: String): String {
        if (pageText.isBlank()) return "Sayfa metni henüz hazır değil. Sayfa yüklendikten sonra tekrar deneyin."
        val q = question.trim().lowercase()
        if (q.contains("özet") || q.contains("summar")) return summarize("Sayfa", pageText)
        if (q.contains("anahtar") || q.contains("keyword")) {
            val words = keywords(pageText)
            return if (words.isEmpty()) "Anahtar kelime bulunamadı." else "Anahtar kelimeler: ${words.joinToString(", ")}"
        }
        val queryTerms = terms(q).distinct()
        if (queryTerms.isEmpty()) return "Soruyu biraz daha açıklayarak yazın; sayfadaki metin üzerinden yanıt arayabilirim."
        val ranked = sentences(pageText).mapIndexed { index, sentence ->
            val sentenceTerms = terms(sentence)
            val matches = queryTerms.count { it in sentenceTerms }
            val score = matches.toDouble() / queryTerms.size + if (matches > 0) matches.toDouble() / sentenceTerms.size.coerceAtLeast(1) else 0.0
            Triple(index, sentence, score)
        }.filter { it.third > 0.0 }.sortedWith(compareByDescending<Triple<Int, String, Double>> { it.third }.thenBy { it.first })
        if (ranked.isEmpty()) return "Sayfa metninde soruyla eşleşen bir bölüm bulamadım.\n\n${summarize("Sayfa", pageText, 3)}"
        return ranked.take(3).sortedBy { it.first }.joinToString("\n\n") { "• ${it.second}" }
    }

    fun explainSelection(selection: String, pageText: String): String {
        val selected = selection.trim().take(1800)
        if (selected.isBlank()) return "Önce sayfada açıklanmasını istediğiniz metni seçin."
        val selectedTerms = terms(selected).toSet()
        val related = sentences(pageText).map { sentence ->
            val sentenceTerms = terms(sentence).toSet()
            sentence to selectedTerms.intersect(sentenceTerms).size
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(2)
        return buildString {
            append("Seçilen metin:\n").append(selected)
            if (related.isNotEmpty()) {
                append("\n\nSayfadaki ilişkili bağlam:\n")
                related.forEach { append("• ").append(it.first).append("\n") }
            } else {
                append("\n\nBu çevrimdışı açıklama, metni yeniden ifade etmek yerine sayfadaki ilişkili bağlamı gösterir.")
            }
        }
    }
}
