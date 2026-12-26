package app.watchd.core.data.transfer

import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.anime.chunkedByEpisodes
import app.watchd.core.data.animemap.AnimeMappingRepository
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.history.TYPE_EPISODE
import app.watchd.core.data.history.TYPE_MOVIE
import app.watchd.core.data.settings.SettingsRepository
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
import app.watchd.core.sync.SyncScheduler
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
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
    private val settings: SettingsRepository,
    private val scheduler: SyncScheduler,
) {
    suspend fun letterboxdCsv(zone: ZoneId = ZoneId.systemDefault(), onProgress: OnTransferProgress = {}): String {
        onProgress(TransferProgress(TransferStage.Refreshing))
        history.sync()
        onProgress(TransferProgress(TransferStage.Writing))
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

    suspend fun malXml(onProgress: OnTransferProgress = {}): String {
        onProgress(TransferProgress(TransferStage.Refreshing))
        history.sync()
        mappings.ensureFresh()
        onProgress(TransferProgress(TransferStage.Writing))
        val episodes = historyDao.byType(TYPE_EPISODE)
        val showIds = episodes.mapNotNull { it.tmdbId }.distinct()
        val maps = showIds.chunked(SQL_CHUNK).flatMap { mappingDao.byTmdbTv(it) }
        val info = anime.byIds(maps.map { it.anilistId }).associateBy { it.aniListId }
        val ratings = trakt.myRatings("shows").mapNotNull { r -> r.show?.ids?.tmdb?.let { it to r.rating } }.toMap()
        return MalXml.write(buildMalEntries(episodes, maps, info, ratings))
    }

    suspend fun traktJson(onProgress: OnTransferProgress = {}): String {
        val sections = listOf("watched/movies", "watched/shows", "ratings", "watchlist")
        val raw = sections.mapIndexed { i, section ->
            onProgress(TransferProgress(TransferStage.Refreshing, i, sections.size))
            section.replace('/', '_') to trakt.rawSync(section)
        }
        onProgress(TransferProgress(TransferStage.Writing))
        val body = buildJsonObject {
            put("exported_at", clock.instant().toString())
            put("source", "Watchd")
            raw.forEach { (key, value) -> put(key, value) }
        }
        return json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), body)
    }

    suspend fun importLetterboxd(rows: List<LetterboxdImportRow>, onProgress: OnTransferProgress = {}): ImportResult {
        val notFound = mutableListOf<String>()
        val resolved = rows.mapIndexedNotNull { i, row ->
            onProgress(TransferProgress(TransferStage.Matching, i, rows.size))
            val ids = when {
                row.tmdbId != null -> TraktIds(tmdb = row.tmdbId)
                row.imdbId != null -> TraktIds(imdb = row.imdbId)
                else -> runCatching { trakt.search("movie", row.title, row.year).firstOrNull()?.movie?.ids }.getOrNull()
            }
            if (ids == null) notFound += row.title
            ids?.let { row to it }
        }
        val watched = resolved.filter { it.first.watchedDate != null }.chunked(SYNC_CHUNK).map { chunk ->
            suspend {
                trakt.addToHistory(
                    TraktSyncItems(
                        movies = chunk.map { (row, ids) ->
                            TraktSyncMovie(ids, row.watchedDate!!.toNoonUtc())
                        },
                    ),
                )
            }
        }
        val rated = resolved.filter { it.first.rating10 != null }.chunked(SYNC_CHUNK).map { chunk ->
            suspend {
                trakt.addRatings(
                    TraktRatingsBody(
                        chunk.map { (row, ids) ->
                            TraktRatedMovie(ids, row.rating10!!.coerceIn(1, MAX_RATING))
                        },
                    ),
                )
            }
        }
        val listed = watchlistSteps(
            movies = resolved.filter { it.first.watchedDate != null }.map { it.second },
            shows = emptyList(),
        )
        send(watched + rated + listed, onProgress, watchlistChanged = listed.isNotEmpty())
        return ImportResult(resolved.size, notFound)
    }

    suspend fun importMal(entries: List<MalEntry>, onProgress: OnTransferProgress = {}): ImportResult {
        onProgress(TransferProgress(TransferStage.Matching))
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
        val listed = watchlistSteps(movies = movies.map { it.ids }, shows = shows.map { it.ids })
        send(
            shows.chunked(SYNC_CHUNK).map { suspend { trakt.addToHistory(TraktSyncItems(shows = it)) } } +
                movies.chunked(SYNC_CHUNK).map { suspend { trakt.addToHistory(TraktSyncItems(movies = it)) } } +
                listed,
            onProgress,
            watchlistChanged = listed.isNotEmpty(),
        )
        return ImportResult(shows.size + movies.size, notFound)
    }

    /** Sends a Bingers export to Trakt: history, ratings, watchlist and favourites. */
    suspend fun importBingers(export: BingersExport, onProgress: OnTransferProgress = {}): ImportResult {
        val plan = Bingers.plan(export)
        val listed =
            watchlistSteps(movies = plan.historyMovies.map { it.ids }, shows = plan.historyShows.map { it.ids })
        val steps = buildList<suspend () -> Any?> {
            plan.historyShows.chunkedByEpisodes(EPISODE_CHUNK).forEach {
                add { trakt.addToHistory(TraktSyncItems(shows = it)) }
            }
            plan.historyMovies.chunked(SYNC_CHUNK).forEach { add { trakt.addToHistory(TraktSyncItems(movies = it)) } }
            if (plan.ratings.movies.isNotEmpty() ||
                plan.ratings.shows.isNotEmpty()
            ) {
                add { trakt.addRatings(plan.ratings) }
            }
            plan.watchlist.movies.chunked(SYNC_CHUNK).forEach {
                add { trakt.addToWatchlist(TraktSyncItems(movies = it)) }
            }
            plan.watchlist.shows.chunked(SYNC_CHUNK).forEach {
                add { trakt.addToWatchlist(TraktSyncItems(shows = it)) }
            }
            if (plan.favorites.movies.isNotEmpty() || plan.favorites.shows.isNotEmpty()) {
                add { runCatching { trakt.addToFavorites(plan.favorites) } }
            }
            addAll(listed)
        }
        val watchlistChanged =
            listed.isNotEmpty() || plan.watchlist.movies.isNotEmpty() || plan.watchlist.shows.isNotEmpty()
        send(steps, onProgress, watchlistChanged)
        return ImportResult(plan.titleCount, plan.skipped)
    }

    /**
     * With "add what you watch to your watchlist" on, imported titles go on the watchlist too, like
     * marking them watched in the app does: 100 titles a request.
     */
    private suspend fun watchlistSteps(movies: List<TraktIds>, shows: List<TraktIds>): List<suspend () -> Any?> {
        if (!settings.settings.first().watchedToWatchlist) return emptyList()
        val titles = movies.distinct().map { TraktSyncMovie(it) to null } +
            shows.distinct().map { null to TraktSyncShow(it) }
        return titles.chunked(SYNC_CHUNK).map { chunk ->
            suspend {
                trakt.addToWatchlist(
                    TraktSyncItems(movies = chunk.mapNotNull { it.first }, shows = chunk.mapNotNull { it.second }),
                )
            }
        }
    }

    /**
     * Runs each Trakt request in order, counting them, then refreshes the local history (and the
     * watchlist, when [watchlistChanged]).
     */
    private suspend fun send(
        steps: List<suspend () -> Any?>,
        onProgress: OnTransferProgress,
        watchlistChanged: Boolean = false,
    ) {
        steps.forEachIndexed { i, step ->
            onProgress(TransferProgress(TransferStage.Sending, i, steps.size))
            step()
        }
        onProgress(TransferProgress(TransferStage.Refreshing))
        history.sync()
        // The watchlist row reads the local copy; fetch it again after adding to it.
        if (watchlistChanged) scheduler.syncNow()
    }

    private fun java.time.LocalDate.toNoonUtc(): String = atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC).toString()

    private companion object {
        const val SYNC_CHUNK = 100
        const val EPISODE_CHUNK = 1_000
        const val SQL_CHUNK = 500
        const val MAX_RATING = 10
    }
}
