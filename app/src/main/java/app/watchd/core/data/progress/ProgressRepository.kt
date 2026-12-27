package app.watchd.core.data.progress

import app.watchd.core.database.ProgressDao
import app.watchd.core.database.UpNextEntity
import app.watchd.core.database.UpcomingEntity
import app.watchd.core.database.WatchlistEntity
import app.watchd.core.database.lists.TitleStatusDao
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktShow
import app.watchd.core.network.trakt.TraktShowProgress
import app.watchd.core.network.trakt.TraktSyncEpisode
import app.watchd.core.network.trakt.TraktSyncItems
import app.watchd.core.network.trakt.TraktSyncShow
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Offline-first progress: the UI observes Room, and [refresh] replaces the cache from Trakt.
 * Trakt has no single "up next" call, so we fetch watched shows and then each show's progress.
 */
@Singleton
class ProgressRepository @Inject constructor(
    private val trakt: TraktApi,
    private val dao: ProgressDao,
    private val posters: PosterResolver,
    private val clock: Clock,
    private val watchlist: WatchlistKeeper,
    private val lists: TitleStatusDao,
) {
    fun upNext(): Flow<List<UpNextEntity>> = dao.upNext()

    /**
     * Every watched show from the last [refresh], with whether it's finished when its progress was
     * read. Feeds the automatic Watching and Completed statuses.
     */
    @Volatile
    var watchedShows: List<WatchedShowInfo> = emptyList()
        private set

    fun upcoming(): Flow<List<UpcomingEntity>> =
        dao.upcoming(clock.instant().minus(UPCOMING_GRACE_HOURS, ChronoUnit.HOURS).toString())

    /** Your Planning list (kept on the phone). [refresh] still caches Trakt's watchlist, for syncing. */
    fun watchlist(): Flow<List<WatchlistEntity>> = lists.planning()

    suspend fun refresh(showSpecials: Boolean) = coroutineScope {
        val upNext = async { fetchUpNext(showSpecials) }
        val upcoming = async { fetchUpcoming() }
        val watchlist = async { fetchWatchlist() }
        dao.replaceUpNext(upNext.await())
        dao.replaceUpcoming(upcoming.await())
        dao.replaceWatchlist(watchlist.await())
    }

    /** Marks an episode watched, then re-reads that show's progress so the row advances. */
    suspend fun markWatched(item: UpNextEntity, showSpecials: Boolean) {
        trakt.addToHistory(TraktSyncItems(episodes = listOf(TraktSyncEpisode(TraktIds(trakt = item.episodeTraktId)))))
        val progress = trakt.showProgress(item.showTraktId, specials = showSpecials, countSpecials = showSpecials)
        watchlist.keep(
            WatchedTitle("show", item.showTraktId, item.showTmdbId, item.showTitle, posterPath = item.posterPath),
            finished = progress.aired > 0 && progress.completed >= progress.aired,
        )
        val show =
            TraktShow(
                item.showTitle,
                ids = TraktIds(trakt = item.showTraktId, tmdb = item.showTmdbId, slug = item.showSlug),
                runtime = item.runtime,
            )
        val next = progress.toEntity(show, item.posterPath, lastWatchedAt = clock.instant().toString())
        if (next != null) dao.upsertUpNext(next) else dao.deleteUpNext(item.showTraktId)
    }

    /** Undo for [markWatched]: removes the most recent play of that episode and restores the row. */
    /** Hides a show from Up next here and on Trakt. */
    suspend fun hide(item: UpNextEntity) {
        trakt.hideProgress(TraktSyncItems(shows = listOf(TraktSyncShow(TraktIds(trakt = item.showTraktId)))))
        dao.deleteUpNext(item.showTraktId)
    }

    suspend fun unhide(item: UpNextEntity) {
        trakt.unhideProgress(TraktSyncItems(shows = listOf(TraktSyncShow(TraktIds(trakt = item.showTraktId)))))
        dao.upsertUpNext(item)
    }

    suspend fun unmarkWatched(item: UpNextEntity) {
        trakt.removeFromHistory(
            TraktSyncItems(episodes = listOf(TraktSyncEpisode(TraktIds(trakt = item.episodeTraktId)))),
        )
        dao.upsertUpNext(item)
    }

    private suspend fun fetchUpNext(showSpecials: Boolean): List<UpNextEntity> = coroutineScope {
        val gate = Semaphore(PARALLEL_REQUESTS)
        val hidden = runCatching {
            trakt.hiddenProgress()
        }.getOrDefault(emptyList()).mapNotNull { it.show?.ids?.trakt }.toSet()
        val all = trakt.watchedShows()
        val finished = java.util.concurrent.ConcurrentHashMap<Long, Boolean>()
        val rows = all
            .filter { it.show.ids.trakt !in hidden }
            .sortedByDescending { it.lastWatchedAt }
            .take(MAX_SHOWS)
            .map { watched ->
                async {
                    gate.withPermit {
                        val id = watched.show.ids.trakt ?: return@withPermit null
                        val progress = runCatching {
                            trakt.showProgress(id, specials = showSpecials, countSpecials = showSpecials)
                        }.getOrNull() ?: return@withPermit null
                        if (progress.aired > 0) finished[id] = progress.completed >= progress.aired
                        if (progress.nextEpisode == null) return@withPermit null
                        progress.toEntity(
                            watched.show,
                            posters.showPoster(watched.show.ids.tmdb),
                            watched.lastWatchedAt,
                        )
                    }
                }
            }
            .awaitAll()
            .filterNotNull()
        watchedShows = all.map { w ->
            WatchedShowInfo(w.show, w.lastWatchedAt, finished[w.show.ids.trakt], hidden = w.show.ids.trakt in hidden)
        }
        rows
    }

    private suspend fun fetchUpcoming(): List<UpcomingEntity> {
        val start = LocalDate.now(clock.withZone(ZoneOffset.UTC)).minusDays(1).toString()
        return trakt.myShowsCalendar(start, CALENDAR_DAYS).mapNotNull { entry ->
            val episodeId = entry.episode.ids.trakt ?: return@mapNotNull null
            UpcomingEntity(
                episodeTraktId = episodeId,
                showTraktId = entry.show.ids.trakt ?: return@mapNotNull null,
                showTitle = entry.show.title.orEmpty(),
                showTmdbId = entry.show.ids.tmdb,
                posterPath = posters.showPoster(entry.show.ids.tmdb),
                season = entry.episode.season,
                number = entry.episode.number,
                episodeTitle = entry.episode.title,
                firstAired = entry.firstAired,
            )
        }
    }

    private suspend fun fetchWatchlist(): List<WatchlistEntity> = trakt.watchlist().mapNotNull { item ->
        val movie = item.movie
        val show = item.show
        when {
            movie?.ids?.trakt != null -> WatchlistEntity(
                type = "movie",
                traktId = movie.ids.trakt,
                title = movie.title.orEmpty(),
                year = movie.year,
                tmdbId = movie.ids.tmdb,
                posterPath = posters.moviePoster(movie.ids.tmdb),
                listedAt = item.listedAt,
            )
            show?.ids?.trakt != null -> WatchlistEntity(
                type = "show",
                traktId = show.ids.trakt,
                title = show.title.orEmpty(),
                year = show.year,
                tmdbId = show.ids.tmdb,
                posterPath = posters.showPoster(show.ids.tmdb),
                listedAt = item.listedAt,
            )
            else -> null
        }
    }

    private companion object {
        const val PARALLEL_REQUESTS = 6
        const val MAX_SHOWS = 60
        const val CALENDAR_DAYS = 14
        const val UPCOMING_GRACE_HOURS = 2L
    }
}

internal fun TraktShowProgress.toEntity(show: TraktShow, posterPath: String?, lastWatchedAt: String?): UpNextEntity? {
    val next = nextEpisode ?: return null
    return UpNextEntity(
        showTraktId = show.ids.trakt ?: return null,
        showTitle = show.title.orEmpty(),
        showTmdbId = show.ids.tmdb,
        showSlug = show.ids.slug,
        posterPath = posterPath,
        episodeTraktId = next.ids.trakt ?: return null,
        season = next.season,
        number = next.number,
        episodeTitle = next.title,
        firstAired = next.firstAired,
        lastWatchedAt = lastWatchedAt ?: this.lastWatchedAt,
        aired = aired,
        completed = completed,
        runtime = show.runtime?.takeIf { it > 0 },
    )
}

/** A watched show and, when its progress was read this sync, whether every aired episode is watched. */
data class WatchedShowInfo(val show: TraktShow, val lastWatchedAt: String?, val finished: Boolean?, val hidden: Boolean)
