package app.watchd.core.model

import java.text.Normalizer

/** How a person's, studio's or company's titles are ordered. */
enum class WorksSort { Newest, Oldest, Popular, TopRated, Title }

/** Lower case without accents, so "pokemon" finds "Pokémon". */
fun String.searchKey(): String =
    Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(DIACRITICS, "").trim()

/** Whether [title] holds every word of [query], in any order. */
fun titleMatches(title: String, query: String): Boolean {
    val words = query.searchKey().split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val key = title.searchKey()
    return words.all { it in key }
}

private val DIACRITICS = Regex("\\p{Mn}+")
