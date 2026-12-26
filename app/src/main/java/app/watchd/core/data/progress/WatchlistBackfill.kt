package app.watchd.core.data.progress

import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.history.TYPE_EPISODE
import app.watchd.core.database.HistoryDao
import app.watchd.core.database.HistoryEntity
import app.watchd.core.database.ProgressDao
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktSyncItems
import app.watchd.core.network.trakt.TraktSyncMovie
import app.watchd.core.network.trakt.TraktSyncShow
import app.watchd.core.sync.SyncScheduler
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Puts every movie and show you've watched on your Trakt watchlist, for history from before the
 * "add what you watch to your watchlist" setting (or from imports). Compares the local copies of
 * your history and watchlist, so only the missing titles are sent, 100 to a request.
 */
@Singleton
class WatchlistBackfill @Inject constructor(
    private val trakt: TraktApi,
    private val history: HistoryRepository,
    private val historyDao: HistoryDao,
    private val progressDao: ProgressDao,
    private val scheduler: SyncScheduler,
) {
    /** Returns how many titles were added. */
    suspend fun addWatched(): Int {
        history.sync()
        val listed = progressDao.watchlistOnce().map { it.type to it.traktId }.toSet()
        val missing = missingFromWatchlist(historyDao.all(), listed)
        missing.chunked(PER_REQUEST).forEach { chunk ->
            trakt.addToWatchlist(
                TraktSyncItems(
                    movies = chunk.filter { it.type == MOVIE }.map { TraktSyncMovie(it.ids) },
                    shows = chunk.filter { it.type == SHOW }.map { TraktSyncShow(it.ids) },
                ),
            )
        }
        // Fetch the watchlist again so the new titles show with their posters.
        if (missing.isNotEmpty()) scheduler.syncNow()
        return missing.size
    }

    private companion object {
        const val PER_REQUEST = 100
    }
}

internal data class WatchlistTitle(val type: String, val ids: TraktIds)

private const val MOVIE = "movie"
private const val SHOW = "show"

/** Each watched movie and show (episodes count for their show) that isn't on [listed] yet. */
internal fun missingFromWatchlist(history: List<HistoryEntity>, listed: Set<Pair<String, Long>>): List<WatchlistTitle> =
    history.mapNotNull { h ->
        val traktId = h.traktId ?: return@mapNotNull null
        val type = if (h.type == TYPE_EPISODE) SHOW else MOVIE
        WatchlistTitle(type, TraktIds(trakt = traktId, tmdb = h.tmdbId))
    }
        .distinctBy { it.type to it.ids.trakt }
        .filterNot { (it.type to it.ids.trakt) in listed }
