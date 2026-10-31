package com.makay.browser.assist

/**
 * Samsung Browsing Assist benzeri yerel asistan.
 * Bulut API bağlanana kadar sayfa metninden özet / anahtar kelime üretir.
 */
object BrowsingAssist {

    fun summarize(title: String, text: String, maxSentences: Int = 5): String {
        if (text.isBlank()) return "Özetlenecek içerik bulunamadı."
        val sentences = text
            .replace('\n', ' ')
            .split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.length in 40..400 }
        if (sentences.isEmpty()) {
            val clip = text.take(500).trim()
            return "Başlık: $title\n\n$clip…"
        }
        val scored = sentences.map { s ->
            val score = s.split(' ').size + if (s.contains(Regex("""\d"""))) 5 else 0
            score to s
        }.sortedByDescending { it.first }.take(maxSentences).map { it.second }
        return buildString {
            append("Başlık: ").append(title).append("\n\n")
            scored.forEachIndexed { i, s -> append("${i + 1}. ").append(s).append("\n\n") }
        }.trim()
    }

    fun keywords(text: String, limit: Int = 12): List<String> {
        val stop = setOf(
            "ve", "veya", "ile", "için", "bir", "bu", "şu", "o", "de", "da", "ki", "mi", "mı",
            "the", "and", "for", "with", "from", "that", "this", "are", "was", "were", "you", "your"
        )
        return text.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length > 3 && it !in stop }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .take(limit)
            .map { it.key }
    }

    fun answer(question: String, pageText: String): String {
        val q = question.lowercase()
        if (q.contains("özet") || q.contains("summar")) {
            return summarize("Sayfa", pageText)
        }
        if (q.contains("anahtar") || q.contains("keyword")) {
            return "Anahtar kelimeler: " + keywords(pageText).joinToString(", ")
        }
        val tokens = q.split(Regex("\\s+")).filter { it.length > 3 }
        val hit = pageText.split(Regex("(?<=[.!?])\\s+"))
            .firstOrNull { s -> tokens.any { t -> s.contains(t, ignoreCase = true) } }
        return hit?.trim()
            ?: "Sayfada doğrudan bir yanıt bulamadım. Özet için «özetle» yazın.\n\n" +
            summarize("Sayfa", pageText, 3)
    }
}
