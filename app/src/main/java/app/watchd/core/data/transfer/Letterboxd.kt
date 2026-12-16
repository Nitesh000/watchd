package app.watchd.core.data.transfer

import java.time.LocalDate

/** One movie play for Letterboxd's importer. */
data class LetterboxdExportRow(
    val title: String,
    val year: Int?,
    val tmdbId: Long?,
    val imdbId: String?,
    val watchedDate: LocalDate?,
    val rating10: Int?,
    val rewatch: Boolean,
)

/** A row from a Letterboxd export (diary.csv, watched.csv, ratings.csv) or from our own export. */
data class LetterboxdImportRow(
    val title: String,
    val year: Int?,
    val tmdbId: Long?,
    val imdbId: String?,
    val watchedDate: LocalDate?,
    val rating10: Int?,
)

object Letterboxd {
    private val HEADER = listOf("Title", "Year", "tmdbID", "imdbID", "WatchedDate", "Rating10", "Rewatch")

    fun write(rows: List<LetterboxdExportRow>): String = buildString {
        appendLine(Csv.row(*HEADER.toTypedArray()))
        rows.forEach {
            appendLine(
                Csv.row(
                    it.title,
                    it.year,
                    it.tmdbId,
                    it.imdbId,
                    it.watchedDate,
                    it.rating10,
                    if (it.rewatch) "true" else "",
                ),
            )
        }
    }

    /** Reads columns by header name, so it accepts Letterboxd's own files and the format [write] produces. */
    fun read(text: String): List<LetterboxdImportRow> {
        val rows = Csv.parse(text.removePrefix("\uFEFF"))
        val header = rows.firstOrNull()?.map { it.trim().lowercase() } ?: return emptyList()
        fun col(vararg names: String) = names.firstNotNullOfOrNull { n -> header.indexOf(n).takeIf { it >= 0 } }
        val title = col("title", "name") ?: return emptyList()
        val year = col("year")
        val tmdb = col("tmdbid")
        val imdb = col("imdbid")
        val watched = col("watcheddate", "watched date", "date")
        val rating10 = col("rating10")
        val rating5 = col("rating")
        return rows.drop(1).mapNotNull { r ->
            val name = r.getOrNull(title)?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            LetterboxdImportRow(
                title = name,
                year = year?.let { r.getOrNull(it)?.trim()?.toIntOrNull() },
                tmdbId = tmdb?.let { r.getOrNull(it)?.trim()?.toLongOrNull() },
                imdbId = imdb?.let { r.getOrNull(it)?.trim()?.takeIf(String::isNotEmpty) },
                watchedDate = watched?.let {
                    r.getOrNull(it)?.trim()?.let { d -> runCatching { LocalDate.parse(d) }.getOrNull() }
                },
                rating10 = rating10?.let { r.getOrNull(it)?.trim()?.toIntOrNull() }
                    ?: rating5?.let { r.getOrNull(it)?.trim()?.toDoubleOrNull()?.let { stars -> (stars * 2).toInt() } },
            )
        }
    }
}
