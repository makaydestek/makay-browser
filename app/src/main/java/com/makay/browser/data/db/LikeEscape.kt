package com.makay.browser.data.db

/**
 * D27: Kullanıcı arama girdisi SQL LIKE jokerlerine karşı kaçırılır.
 * `ESCAPE '\'` ile birlikte kullanılır — aksi halde "%" araması her kaydı,
 * "_" araması tek karakterli her eşleşmeyi getiriyordu.
 */
object LikeEscape {
    fun escape(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_")
}
