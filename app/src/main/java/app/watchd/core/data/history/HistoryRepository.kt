package app.watchd.core.data.history

import app.watchd.core.data.auth.TraktAuthStore
import app.watchd.core.database.HistoryDao
import app.watchd.core.database.HistoryEntity
import app.watchd.core.model.MediaType
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktHistoryEntry
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktStats
import app.watchd.core.network.trakt.TraktSyncItems
import app.watchd.core.network.trakt.TraktSyncMovie
import app.watchd.core.network.trakt.TraktSyncShow
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Mirrors Trakt's watch history into Room. The first sync pulls everything. Later syncs fetch only
 * plays newer than the latest one cached; [sync] with `full = true` rebuilds it, which also picks up removals.
 */
@Singleton
class HistoryRepository @Inject constructor(
    private val api: TraktApi,
    private val dao: HistoryDao,
    private val auth: TraktAuthStore,
) {
    private val lock = Mutex()

    val history: Flow<List<HistoryEntity>> = dao.observeAll()

    /**
     * Trakt's own totals, which count every play even when a runtime is missing locally. Only VIP
     * members get real numbers: for everyone else Trakt answers with every count set to 0, so
     * that (and an empty answer) comes back as null and callers keep the local figures.
     */
    suspend fun traktTotals(): TraktStats? {
        if (auth.session.value?.vip != true) return null
        return api.myStats().takeIf { it.movies.plays > 0 || it.episodes.plays > 0 }
    }

    suspend fun sync(full: Boolean = false) = lock.withLock {
        if (auth.session.value == null) return@withLock
        val since = if (full) null else dao.latestWatchedAt()?.let { Instant.ofEpochMilli(it).toString() }
        val fetched = mutableListOf<HistoryEntity>()
        var page = 1
        var pageCount = 1
        while (page <= pageCount && page <= MAX_PAGES) {
            val response = api.historyPage(startAt = since, page = page)
            if (!response.isSuccessful) throw IOException("Trakt history HTTP ${response.code()}")
            pageCount = response.headers()["X-Pagination-Page-Count"]?.toIntOrNull() ?: 1
            response.body().orEmpty().mapNotNullTo(fetched) { it.toEntity() }
            page++
        }
        if (full) dao.clear()
        dao.insert(fetched)
    }

    /** How many times a movie was watched, or how many episodes of a show, from the local copy. */
    fun watchedCount(type: MediaType, tmdbId: Long): Flow<Int> =
        dao.observeCount(if (type == MediaType.Movie) TYPE_MOVIE else TYPE_EPISODE, tmdbId)

    /**
     * Takes a movie, or every episode of a show, off your Trakt history (and the local copy), for
     * when it was marked watched by mistake. One request.
     */
    suspend fun removeTitle(type: MediaType, tmdbId: Long) {
        val ids = TraktIds(tmdb = tmdbId)
        api.removeFromHistory(
            if (type == MediaType.Movie) {
                TraktSyncItems(movies = listOf(TraktSyncMovie(ids)))
            } else {
                TraktSyncItems(shows = listOf(TraktSyncShow(ids)))
            },
        )
        dao.deleteTitle(if (type == MediaType.Movie) TYPE_MOVIE else TYPE_EPISODE, tmdbId)
    }

    /** Removes one play from Trakt and from the cache. */
    suspend fun removePlay(id: Long) {
        api.removeFromHistory(TraktSyncItems(ids = listOf(id)))
        dao.delete(id)
    }

    private companion object {
        /** 250 per page, so up to 50,000 plays. */
        const val MAX_PAGES = 200
    }
}

internal fun TraktHistoryEntry.toEntity(): HistoryEntity? {
    val watched = runCatching { Instant.parse(watchedAt).toEpochMilli() }.getOrNull() ?: return null
    return when (type) {
        "movie" -> movie?.let { m ->
            HistoryEntity(
                id = id,
                watchedAt = watched,
                type = TYPE_MOVIE,
                traktId = m.ids.trakt,
                tmdbId = m.ids.tmdb,
                imdbId = m.ids.imdb,
                title = m.title.orEmpty(),
                year = m.year,
                season = null,
                episode = null,
                runtimeMinutes = m.runtime ?: 0,
                genres = m.genres.joinToString(","),
            )
        }
        "episode" -> {
            val s = show ?: return null
            val e = episode ?: return null
            HistoryEntity(
                id = id,
                watchedAt = watched,
                type = TYPE_EPISODE,
                traktId = s.ids.trakt,
                tmdbId = s.ids.tmdb,
                imdbId = s.ids.imdb,
                title = s.title.orEmpty(),
                year = s.year,
                season = e.season,
                episode = e.number,
                runtimeMinutes = e.runtime ?: s.runtime ?: 0,
                genres = s.genres.joinToString(","),
            )
        }
        else -> null
    }
}

const val TYPE_MOVIE = "movie"
const val TYPE_EPISODE = "episode"
