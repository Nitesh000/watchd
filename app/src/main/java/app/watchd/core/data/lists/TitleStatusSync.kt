package app.watchd.core.data.lists

import app.watchd.core.data.auth.TraktAuthStore
import app.watchd.core.data.history.TYPE_EPISODE
import app.watchd.core.data.history.TYPE_MOVIE
import app.watchd.core.data.progress.PosterResolver
import app.watchd.core.data.progress.ProgressRepository
import app.watchd.core.data.progress.WatchedShowInfo
import app.watchd.core.database.HistoryDao
import app.watchd.core.database.ProgressDao
import app.watchd.core.database.WatchedTitleRow
import app.watchd.core.database.WatchlistEntity
import app.watchd.core.database.lists.TitleStatusEntity
import app.watchd.core.sync.SyncHook
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * After each sync: sets Watching and Completed from your Trakt history, brings titles from the
 * Trakt watchlist in as Planning, then keeps the Trakt watchlist to what you're watching (shows in
 * Continue watching, and anything you set to Watching), taking finished and dropped titles off it.
 */
@Singleton
class TitleStatusSync @Inject constructor(
    private val statuses: TitleStatusRepository,
    private val progress: ProgressRepository,
    private val history: HistoryDao,
    private val progressDao: ProgressDao,
    private val posters: PosterResolver,
    private val auth: TraktAuthStore,
) : SyncHook {
    override suspend fun afterSync() {
        if (auth.session.value == null) return
        val existing = statuses.snapshot().associateBy { it.type to it.tmdbId }
        val traktList = progressDao.watchlistOnce()
        val changes = statusChanges(
            existing = existing,
            movies = history.watchedTitles(TYPE_MOVIE),
            episodes = history.watchedTitles(TYPE_EPISODE),
            shows = progress.watchedShows,
            traktWatchlist = traktList,
        )
        statuses.upsertAll(changes)
        val merged = existing + changes.associateBy { it.type to it.tmdbId }
        mirror(merged.values, traktList, progressDao.upNextOnce().mapNotNull { it.showTmdbId }.toSet())
        fillPosters()
    }

    private suspend fun mirror(
        all: Collection<TitleStatusEntity>,
        traktList: List<WatchlistEntity>,
        upNext: Set<Long>,
    ) {
        val listed = traktList.mapNotNull { e -> e.tmdbId?.let { e.type to it } }.toSet()
        val leaving = all.filter { WatchStatus.from(it.status)?.leavesTraktWatchlist == true }
            .filter { (it.type to it.tmdbId) in listed }
        statuses.traktRemove(leaving.map { it.toTitle() })
        leaving.forEach { progressDao.removeFromWatchlist(it.type, it.tmdbId) }
        val joining = all.filter { it.status == WatchStatus.Watching.name }
            .filter { it.manual || (it.type == StatusTitle.SHOW && it.tmdbId in upNext) }
            .filterNot { (it.type to it.tmdbId) in listed }
        // Once Trakt says the free list is full, don't ask again every sync; the next app start retries.
        if (joining.isNotEmpty() && !statuses.traktFull.value) statuses.traktAdd(joining.map { it.toTitle() })
    }

    /** History has no posters, so look up a few each sync until every title has one. */
    suspend fun fillPosters(limit: Int = POSTERS_PER_SYNC) = coroutineScope {
        val gate = Semaphore(PARALLEL)
        val missing = statuses.snapshot().filter {
            it.posterPath == null
        }.sortedByDescending { it.updatedAt }.take(limit)
        val filled = missing.map { e ->
            async {
                gate.withPermit {
                    val path = if (e.type ==
                        StatusTitle.MOVIE
                    ) {
                        posters.moviePoster(e.tmdbId)
                    } else {
                        posters.showPoster(e.tmdbId)
                    }
                    path?.let { e.copy(posterPath = it) }
                }
            }
        }.awaitAll().filterNotNull()
        // Re-read so a status changed meanwhile isn't overwritten.
        val now = statuses.snapshot().associateBy { it.type to it.tmdbId }
        statuses.upsertAll(filled.mapNotNull { f -> now[f.type to f.tmdbId]?.copy(posterPath = f.posterPath) })
    }

    private companion object {
        const val POSTERS_PER_SYNC = 60
        const val PARALLEL = 6
    }
}

/** The statuses to write, from history, show progress and the Trakt watchlist. Pure, for tests. */
internal fun statusChanges(
    existing: Map<Pair<String, Long>, TitleStatusEntity>,
    movies: List<WatchedTitleRow>,
    episodes: List<WatchedTitleRow>,
    shows: List<WatchedShowInfo>,
    traktWatchlist: List<WatchlistEntity>,
): List<TitleStatusEntity> {
    val existing = withImportsAsAuto(existing, traktWatchlist)
    val out = LinkedHashMap<Pair<String, Long>, TitleStatusEntity>()
    movies.forEach { row ->
        val old = existing[StatusTitle.MOVIE to row.tmdbId]
        val next = decide(old, row.toTitle(StatusTitle.MOVIE), WatchStatus.Completed, row.watchedAt)
        if (next != null) out[next.type to next.tmdbId] = next
    }
    val showInfo = shows.mapNotNull { info -> info.show.ids.tmdb?.let { it to info } }.toMap()
    episodes.forEach { row ->
        val next = showChange(existing[StatusTitle.SHOW to row.tmdbId], row, showInfo[row.tmdbId])
        if (next != null) out[next.type to next.tmdbId] = next
    }
    // Trakt's watched shows are complete, while the history on the phone only goes back so far:
    // a show you're part way through counts as Watching even if its plays aren't on the phone.
    val inHistory = episodes.mapTo(HashSet()) { it.tmdbId }
    showInfo.filterKeys { it !in inHistory }.forEach { (tmdb, info) ->
        val next = showChange(existing[StatusTitle.SHOW to tmdb], info.toRow(tmdb), info)
        if (next != null) out[next.type to next.tmdbId] = next
    }
    traktWatchlist.forEach { item ->
        val tmdb = item.tmdbId ?: return@forEach
        val key = item.type to tmdb
        if (key !in existing && key !in out) out[key] = item.toPlanning(tmdb)
    }
    return out.values.toList()
}

/** A show is Completed once every aired episode is watched (Trakt's progress, or our count), else Watching. */
private fun showChange(old: TitleStatusEntity?, row: WatchedTitleRow, info: WatchedShowInfo?): TitleStatusEntity? {
    val aired = info?.show?.airedEpisodes
    val finished = info?.finished ?: (aired != null && aired > 0 && row.episodes >= aired)
    val title = row.toTitle(StatusTitle.SHOW).copy(
        traktId = row.traktId ?: info?.show?.ids?.trakt,
        tvdbId = info?.show?.ids?.tvdb,
        imdbId = row.imdbId ?: info?.show?.ids?.imdb,
    )
    return decide(old, title, if (finished) WatchStatus.Completed else WatchStatus.Watching, row.watchedAt)
}

/**
 * A title from the Trakt watchlist is Planning until you watch it: not a choice of yours, so your
 * watch history moves it on (0.6.20 put titles you'd watched on the Trakt watchlist, with later dates).
 */
private fun WatchlistEntity.toPlanning(tmdb: Long): TitleStatusEntity = merge(
    null,
    StatusTitle(type, tmdb, title, traktId?.takeIf { it > 0 }, year, posterPath),
    WatchStatus.Planning,
    manual = false,
    at = listedMillis(),
)

private fun WatchlistEntity.listedMillis(): Long =
    listedAt?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L

/**
 * 0.6.21 saved titles brought in from the Trakt watchlist as if you had chosen Planning. Such a
 * row is still exactly as it came in (Planning, dated the moment it was listed on Trakt), so it is
 * treated as brought in, not chosen, and your watch history can move it on.
 */
private fun withImportsAsAuto(
    existing: Map<Pair<String, Long>, TitleStatusEntity>,
    traktWatchlist: List<WatchlistEntity>,
): Map<Pair<String, Long>, TitleStatusEntity> {
    val listed = traktWatchlist.mapNotNull { e -> e.tmdbId?.let { (e.type to it) to e.listedMillis() } }.toMap()
    if (listed.isEmpty()) return existing
    return existing.mapValues { (key, row) ->
        val imported = row.manual && row.status == WatchStatus.Planning.name && listed[key] == row.updatedAt
        if (imported) row.copy(manual = false) else row
    }
}

private fun WatchedShowInfo.toRow(tmdb: Long) = WatchedTitleRow(
    tmdbId = tmdb,
    traktId = show.ids.trakt,
    imdbId = show.ids.imdb,
    title = show.title.orEmpty(),
    year = show.year,
    watchedAt = lastWatchedAt?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L,
    episodes = 0,
)

/** The new row for a watched title, or null to leave [old] as it is. */
private fun decide(
    old: TitleStatusEntity?,
    title: StatusTitle,
    status: WatchStatus,
    watchedAt: Long,
): TitleStatusEntity? {
    // Nothing yet, or a value this version can't read (a damaged row): write a fresh one.
    if (old == null ||
        WatchStatus.from(old.status) == null
    ) {
        return merge(null, title, status, manual = false, at = watchedAt)
    }
    if (old.status == status.name) return null
    val finishing = !old.manual && old.status == WatchStatus.Watching.name && status == WatchStatus.Completed
    // Planning that came from the Trakt watchlist ends as soon as there's a play.
    val started = !old.manual && old.status == WatchStatus.Planning.name
    // A status you chose, or one set after the latest play, stays until you watch something newer.
    if (!finishing && !started && watchedAt <= old.updatedAt) return null
    return merge(old, title, status, manual = false, at = maxOf(watchedAt, old.updatedAt))
}

private fun WatchedTitleRow.toTitle(type: String) = StatusTitle(type, tmdbId, title, traktId, year, imdbId = imdbId)
