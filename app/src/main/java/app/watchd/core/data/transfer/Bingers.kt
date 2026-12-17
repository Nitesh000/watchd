package app.watchd.core.data.transfer

import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktRatedMovie
import app.watchd.core.network.trakt.TraktRatingsBody
import app.watchd.core.network.trakt.TraktSyncEpisodeNumber
import app.watchd.core.network.trakt.TraktSyncItems
import app.watchd.core.network.trakt.TraktSyncMovie
import app.watchd.core.network.trakt.TraktSyncSeason
import app.watchd.core.network.trakt.TraktSyncShow
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

/** One row of Bingers' `watches.csv`. Episode rows carry the show's TMDB id. */
data class BingersWatch(
    val isMovie: Boolean,
    val title: String,
    val tmdbId: Long?,
    val tvdbId: Long?,
    val season: Int?,
    val episode: Int?,
    val firstWatchedAt: String?,
    val lastWatchedAt: String?,
)

/** One row of Bingers' `library.csv`. [status] is following, watching or stopped. */
data class BingersLibraryEntry(
    val isMovie: Boolean,
    val title: String,
    val tmdbId: Long?,
    val tvdbId: Long?,
    val favorite: Boolean,
    val status: String,
    val forLater: Boolean,
)

/** One row of Bingers' `ratings.csv`, rated 1 to 5. Show ratings have no season or episode. */
data class BingersRating(
    val kind: String,
    val title: String,
    val tmdbId: Long?,
    val tvdbId: Long?,
    val season: Int?,
    val episode: Int?,
    val stars: Int,
)

data class BingersExport(
    val watches: List<BingersWatch> = emptyList(),
    val library: List<BingersLibraryEntry> = emptyList(),
    val ratings: List<BingersRating> = emptyList(),
) {
    val isEmpty: Boolean get() = watches.isEmpty() && library.isEmpty() && ratings.isEmpty()
}

/** What a Bingers export turns into on Trakt. [skipped] names titles with no TMDB or TVDB id. */
data class BingersPlan(
    val historyShows: List<TraktSyncShow>,
    val historyMovies: List<TraktSyncMovie>,
    val ratings: TraktRatingsBody,
    val watchlist: TraktSyncItems,
    val favorites: TraktSyncItems,
    val skipped: List<String>,
) {
    val titleCount: Int get() = historyShows.size + historyMovies.size + watchlist.shows.size + watchlist.movies.size
    val episodeCount: Int get() = historyShows.sumOf { s -> s.seasons.orEmpty().sumOf { it.episodes.orEmpty().size } }
}

/**
 * Reads the ZIP that Bingers exports (watches, library, ratings and lists as CSV with a UTF-8 BOM).
 * A single CSV from the ZIP works too: it's recognised by its header.
 */
object Bingers {
    private const val STAR_TO_TRAKT = 2
    private const val MAX_STARS = 5

    fun read(bytes: ByteArray): BingersExport {
        val files = if (bytes.isZip()) unzip(bytes) else mapOf("" to bytes.decodeToString())
        var export = BingersExport()
        files.values.forEach { text ->
            val rows = Csv.parse(text.removePrefix("\uFEFF"))
            val header = rows.firstOrNull()?.map { it.trim().lowercase() } ?: return@forEach
            val body = rows.drop(1).map { Row(header, it) }
            export = when {
                "plays" in header || "last_watched_at" in header -> export.copy(watches = body.mapNotNull(::watch))
                "list_status" in header -> export.copy(library = body.mapNotNull(::libraryEntry))
                "rating" in header && "emotions" in header -> export.copy(ratings = body.mapNotNull(::rating))
                else -> export
            }
        }
        return export
    }

    fun plan(export: BingersExport): BingersPlan {
        val skipped = linkedSetOf<String>()
        fun ids(title: String, tmdb: Long?, tvdb: Long?): TraktIds? =
            if (tmdb == null && tvdb == null) {
                skipped += title
                null
            } else {
                TraktIds(tmdb = tmdb, tvdb = tvdb.takeIf { tmdb == null })
            }

        val episodeWatches = export.watches.filter { !it.isMovie && it.season != null && it.episode != null }
        val historyShows = historyShows(episodeWatches, ::ids)
        val historyMovies = export.watches.filter { it.isMovie }.flatMap { w ->
            val movieIds = ids(w.title, w.tmdbId, w.tvdbId) ?: return@flatMap emptyList()
            w.plays().map { TraktSyncMovie(movieIds, it) }
        }

        val watchedShows = episodeWatches.mapNotNullTo(HashSet()) { it.tmdbId ?: it.tvdbId }
        val watchedMovies = export.watches.filter { it.isMovie }.mapNotNullTo(HashSet()) { it.tmdbId ?: it.tvdbId }
        val wanted = export.library.filter { e ->
            val key = e.tmdbId ?: e.tvdbId
            val watched = key in (if (e.isMovie) watchedMovies else watchedShows)
            e.forLater || (e.status == "following" && !watched)
        }
        val watchlist = itemsOf(wanted, ::ids)
        val favorites = itemsOf(export.library.filter { it.favorite }, ::ids)

        return BingersPlan(
            historyShows = historyShows,
            historyMovies = historyMovies,
            ratings = ratingsBody(export.ratings, ::ids),
            watchlist = watchlist,
            favorites = favorites,
            skipped = skipped.toList(),
        )
    }

    private fun historyShows(
        episodeWatches: List<BingersWatch>,
        ids: (String, Long?, Long?) -> TraktIds?,
    ): List<TraktSyncShow> = episodeWatches.groupBy { it.tmdbId ?: it.tvdbId }.mapNotNull { (_, rows) ->
        val first = rows.first()
        val showIds = ids(first.title, first.tmdbId, first.tvdbId) ?: return@mapNotNull null
        TraktSyncShow(
            ids = showIds,
            seasons = rows.groupBy { it.season!! }.toSortedMap().map { (number, eps) ->
                TraktSyncSeason(
                    number = number,
                    episodes = eps.flatMap { w ->
                        w.plays().map { TraktSyncEpisodeNumber(w.episode!!, watchedAt = it) }
                    },
                )
            },
        )
    }

    private fun itemsOf(
        entries: List<BingersLibraryEntry>,
        ids: (String, Long?, Long?) -> TraktIds?,
    ): TraktSyncItems {
        val (movies, shows) = entries.partition { it.isMovie }
        return TraktSyncItems(
            movies = movies.mapNotNull { e -> ids(e.title, e.tmdbId, e.tvdbId)?.let { TraktSyncMovie(it) } },
            shows = shows.mapNotNull { e -> ids(e.title, e.tmdbId, e.tvdbId)?.let { TraktSyncShow(it) } },
        )
    }

    private fun ratingsBody(ratings: List<BingersRating>, ids: (String, Long?, Long?) -> TraktIds?): TraktRatingsBody {
        val movies = ratings.filter { it.kind == "movie" }.mapNotNull { r ->
            ids(r.title, r.tmdbId, r.tvdbId)?.let { TraktRatedMovie(it, r.stars * STAR_TO_TRAKT) }
        }
        val showRatings = ratings.filter { it.kind == "show" || it.kind == "episode" }
        val shows = showRatings.groupBy { it.tmdbId ?: it.tvdbId }.mapNotNull { (_, rows) ->
            val first = rows.first()
            val showIds = ids(first.title, first.tmdbId, first.tvdbId) ?: return@mapNotNull null
            val episodes = rows.filter { it.kind == "episode" && it.season != null && it.episode != null }
            TraktSyncShow(
                ids = showIds,
                rating = rows.firstOrNull { it.kind == "show" }?.let { it.stars * STAR_TO_TRAKT },
                seasons = episodes.groupBy { it.season!! }.toSortedMap().map { (number, eps) ->
                    TraktSyncSeason(
                        number,
                        eps.map {
                            TraktSyncEpisodeNumber(
                                it.episode!!,
                                rating =
                                it.stars * STAR_TO_TRAKT,
                            )
                        },
                    )
                }.ifEmpty { null },
            )
        }
        return TraktRatingsBody(movies = movies, shows = shows)
    }

    /** First and last watch when they differ, so rewatches show up as a second play. */
    private fun BingersWatch.plays(): List<String?> =
        listOfNotNull(firstWatchedAt, lastWatchedAt).distinct().ifEmpty { listOf(null) }

    private fun watch(row: Row): BingersWatch? {
        val type = row["type"]
        if (type != "movie" && type != "episode") return null
        return BingersWatch(
            isMovie = type == "movie",
            title = row["title"],
            tmdbId = row.long("tmdb_id"),
            tvdbId = row.long("tvdb_id"),
            season = row.int("season_number"),
            episode = row.int("episode_number"),
            firstWatchedAt = row["first_watched_at"].ifEmpty { null },
            lastWatchedAt = row["last_watched_at"].ifEmpty { null },
        )
    }

    private fun libraryEntry(row: Row): BingersLibraryEntry? {
        val type = row["type"]
        if (type != "movie" && type != "show") return null
        return BingersLibraryEntry(
            isMovie = type == "movie",
            title = row["title"],
            tmdbId = row.long("tmdb_id"),
            tvdbId = row.long("tvdb_id"),
            favorite = row["favorite"].lowercase() in setOf("yes", "true", "1"),
            status = row["list_status"].lowercase(),
            forLater = row["for_later_at"].isNotEmpty(),
        )
    }

    private fun rating(row: Row): BingersRating? {
        val stars = row.int("rating")?.coerceIn(1, MAX_STARS) ?: return null
        return BingersRating(
            kind = row["type"].lowercase(),
            title = row["title"],
            tmdbId = row.long("tmdb_id"),
            tvdbId = row.long("tvdb_id"),
            season = row.int("season_number"),
            episode = row.int("episode_number"),
            stars = stars,
        )
    }

    private class Row(private val header: List<String>, private val cells: List<String>) {
        operator fun get(name: String): String = cells.getOrNull(header.indexOf(name))?.trim().orEmpty()
        fun int(name: String): Int? = get(name).toIntOrNull()
        fun long(name: String): Long? = get(name).toLongOrNull()
    }

    private fun ByteArray.isZip() = size > 1 && this[0] == 'P'.code.toByte() && this[1] == 'K'.code.toByte()

    private fun unzip(bytes: ByteArray): Map<String, String> = buildMap {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                if (!entry.isDirectory && entry.name.endsWith(".csv", ignoreCase = true)) {
                    put(entry.name.substringAfterLast('/'), zip.readBytes().decodeToString())
                }
            }
        }
    }
}
