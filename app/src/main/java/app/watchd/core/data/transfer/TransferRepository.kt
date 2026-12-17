package app.watchd.core.data.transfer

import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.animemap.AnimeMappingRepository
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.history.TYPE_EPISODE
import app.watchd.core.data.history.TYPE_MOVIE
import app.watchd.core.database.AnimeMappingDao
import app.watchd.core.database.HistoryDao
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktRatedMovie
import app.watchd.core.network.trakt.TraktRatingsBody
import app.watchd.core.network.trakt.TraktSyncEpisodeNumber
import app.watchd.core.network.trakt.TraktSyncItems
import app.watchd.core.network.trakt.TraktSyncMovie
import app.watchd.core.network.trakt.TraktSyncSeason
import app.watchd.core.network.trakt.TraktSyncShow
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class ImportResult(val imported: Int, val notFound: List<String>)

/** Exports to Letterboxd CSV, MAL XML and Trakt JSON, and imports Letterboxd and MAL files into Trakt. */
@Singleton
class TransferRepository @Inject constructor(
    private val trakt: TraktApi,
    private val history: HistoryRepository,
    private val historyDao: HistoryDao,
    private val mappings: AnimeMappingRepository,
    private val mappingDao: AnimeMappingDao,
    private val anime: AnimeRepository,
    private val json: Json,
    private val clock: Clock,
) {
    suspend fun letterboxdCsv(zone: ZoneId = ZoneId.systemDefault()): String {
        history.sync()
        val ratings = trakt.myRatings("movies").mapNotNull { r -> r.movie?.ids?.trakt?.let { it to r.rating } }.toMap()
        val seen = mutableSetOf<Long?>()
        val rows = historyDao.byType(TYPE_MOVIE).sortedBy { it.watchedAt }.map { play ->
            LetterboxdExportRow(
                title = play.title,
                year = play.year,
                tmdbId = play.tmdbId,
                imdbId = play.imdbId,
                watchedDate = Instant.ofEpochMilli(play.watchedAt).atZone(zone).toLocalDate(),
                rating10 = ratings[play.traktId],
                rewatch = !seen.add(play.traktId),
            )
        }
        return Letterboxd.write(rows)
    }

    suspend fun malXml(): String {
        history.sync()
        mappings.ensureFresh()
        val episodes = historyDao.byType(TYPE_EPISODE)
        val showIds = episodes.mapNotNull { it.tmdbId }.distinct()
        val maps = showIds.chunked(SQL_CHUNK).flatMap { mappingDao.byTmdbTv(it) }
        val info = anime.byIds(maps.map { it.anilistId }).associateBy { it.aniListId }
        val ratings = trakt.myRatings("shows").mapNotNull { r -> r.show?.ids?.tmdb?.let { it to r.rating } }.toMap()
        return MalXml.write(buildMalEntries(episodes, maps, info, ratings))
    }

    suspend fun traktJson(): String {
        val sections = listOf("watched/movies", "watched/shows", "ratings", "watchlist")
        val body = buildJsonObject {
            put("exported_at", clock.instant().toString())
            put("source", "Watchd")
            sections.forEach { put(it.replace('/', '_'), trakt.rawSync(it)) }
        }
        return json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), body)
    }

    suspend fun importLetterboxd(rows: List<LetterboxdImportRow>): ImportResult {
        val notFound = mutableListOf<String>()
        val resolved = rows.mapNotNull { row ->
            val ids = when {
                row.tmdbId != null -> TraktIds(tmdb = row.tmdbId)
                row.imdbId != null -> TraktIds(imdb = row.imdbId)
                else -> runCatching { trakt.search("movie", row.title, row.year).firstOrNull()?.movie?.ids }.getOrNull()
            }
            if (ids == null) notFound += row.title
            ids?.let { row to it }
        }
        resolved.filter { it.first.watchedDate != null }.chunked(SYNC_CHUNK).forEach { chunk ->
            trakt.addToHistory(
                TraktSyncItems(
                    movies = chunk.map { (row, ids) ->
                        TraktSyncMovie(ids, row.watchedDate!!.toNoonUtc())
                    },
                ),
            )
        }
        resolved.filter { it.first.rating10 != null }.chunked(SYNC_CHUNK).forEach { chunk ->
            trakt.addRatings(
                TraktRatingsBody(
                    chunk.map { (row, ids) ->
                        TraktRatedMovie(ids, row.rating10!!.coerceIn(1, MAX_RATING))
                    },
                ),
            )
        }
        history.sync()
        return ImportResult(resolved.size, notFound)
    }

    suspend fun importMal(entries: List<MalEntry>): ImportResult {
        mappings.ensureFresh()
        val notFound = mutableListOf<String>()
        val shows = mutableListOf<TraktSyncShow>()
        val movies = mutableListOf<TraktSyncMovie>()
        entries.filter { it.watchedEpisodes > 0 }.forEach { entry ->
            val m = mappingDao.byMalId(entry.malId)
            val tv = m?.tmdbTvId
            val movie = m?.tmdbMovieId
            when {
                tv != null -> shows += TraktSyncShow(
                    ids = TraktIds(tmdb = tv),
                    seasons = listOf(
                        TraktSyncSeason(
                            number = m.season ?: 1,
                            episodes = (1..entry.watchedEpisodes).map { TraktSyncEpisodeNumber(m.episodeOffset + it) },
                        ),
                    ),
                )
                movie != null -> movies += TraktSyncMovie(TraktIds(tmdb = movie))
                else -> notFound += entry.title.ifEmpty { "MAL ${entry.malId}" }
            }
        }
        shows.chunked(SYNC_CHUNK).forEach { trakt.addToHistory(TraktSyncItems(shows = it)) }
        movies.chunked(SYNC_CHUNK).forEach { trakt.addToHistory(TraktSyncItems(movies = it)) }
        history.sync()
        return ImportResult(shows.size + movies.size, notFound)
    }

    /** Sends a Bingers export to Trakt: history, ratings, watchlist and favourites. */
    suspend fun importBingers(export: BingersExport): ImportResult {
        val plan = Bingers.plan(export)
        plan.historyShows.chunkedByEpisodes(EPISODE_CHUNK).forEach { trakt.addToHistory(TraktSyncItems(shows = it)) }
        plan.historyMovies.chunked(SYNC_CHUNK).forEach { trakt.addToHistory(TraktSyncItems(movies = it)) }
        if (plan.ratings.movies.isNotEmpty() || plan.ratings.shows.isNotEmpty()) trakt.addRatings(plan.ratings)
        plan.watchlist.movies.chunked(SYNC_CHUNK).forEach { trakt.addToWatchlist(TraktSyncItems(movies = it)) }
        plan.watchlist.shows.chunked(SYNC_CHUNK).forEach { trakt.addToWatchlist(TraktSyncItems(shows = it)) }
        if (plan.favorites.movies.isNotEmpty() || plan.favorites.shows.isNotEmpty()) {
            runCatching { trakt.addToFavorites(plan.favorites) }
        }
        history.sync()
        return ImportResult(plan.titleCount, plan.skipped)
    }

    private fun List<TraktSyncShow>.chunkedByEpisodes(max: Int): List<List<TraktSyncShow>> {
        val out = mutableListOf<MutableList<TraktSyncShow>>()
        var size = 0
        forEach { show ->
            val n = show.seasons.orEmpty().sumOf { it.episodes.orEmpty().size }.coerceAtLeast(1)
            if (out.isEmpty() || size + n > max) {
                out += mutableListOf<TraktSyncShow>()
                size = 0
            }
            out.last() += show
            size += n
        }
        return out
    }

    private fun java.time.LocalDate.toNoonUtc(): String = atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC).toString()

    private companion object {
        const val SYNC_CHUNK = 100
        const val EPISODE_CHUNK = 1_000
        const val SQL_CHUNK = 500
        const val MAX_RATING = 10
    }
}
