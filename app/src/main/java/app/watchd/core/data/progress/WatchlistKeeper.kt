package app.watchd.core.data.progress

import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.database.ProgressDao
import app.watchd.core.database.WatchlistEntity
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktSyncItems
import app.watchd.core.network.trakt.TraktSyncMovie
import app.watchd.core.network.trakt.TraktSyncShow
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first

/** What was just watched, for [WatchlistKeeper]. */
data class WatchedTitle(
    /** "movie" or "show", as in [WatchlistEntity.type]. */
    val type: String,
    val traktId: Long,
    val tmdbId: Long? = null,
    val title: String? = null,
    val year: Int? = null,
    val posterPath: String? = null,
)

/**
 * Puts what you watch on your Trakt watchlist (Settings → Content, on by default).
 *
 * Trakt drops a title from the watchlist when you watch it, so this adds it back after every
 * watch, not only the first. It's best effort: a failure here never fails the watch itself.
 */
@Singleton
class WatchlistKeeper @Inject constructor(
    private val trakt: TraktApi,
    private val dao: ProgressDao,
    private val settings: SettingsRepository,
    private val clock: Clock,
) {
    suspend fun keep(watched: WatchedTitle) {
        if (!settings.settings.first().watchedToWatchlist) return
        try {
            val ids = TraktIds(trakt = watched.traktId, tmdb = watched.tmdbId)
            trakt.addToWatchlist(
                if (watched.type == MOVIE) {
                    TraktSyncItems(movies = listOf(TraktSyncMovie(ids)))
                } else {
                    TraktSyncItems(shows = listOf(TraktSyncShow(ids)))
                },
            )
            remember(watched)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            // The next sync reads the watchlist from Trakt anyway.
        }
    }

    /** Shows it on the watchlist row right away, without waiting for the next sync. */
    private suspend fun remember(watched: WatchedTitle) {
        val title = watched.title?.takeIf { it.isNotBlank() } ?: return
        if (dao.isOnWatchlistOnce(watched.type, watched.traktId)) return
        val poster = watched.posterPath
            ?: watched.tmdbId?.takeIf { watched.type != MOVIE }?.let { dao.cachedShowPoster(it) }
        dao.insertWatchlist(
            listOf(
                WatchlistEntity(
                    type = watched.type,
                    traktId = watched.traktId,
                    title = title,
                    year = watched.year,
                    tmdbId = watched.tmdbId,
                    posterPath = poster,
                    listedAt = clock.instant().toString(),
                ),
            ),
        )
    }

    private companion object {
        const val MOVIE = "movie"
    }
}
