package app.watchd.core.data.history

import app.watchd.core.data.auth.TraktAuthStore
import app.watchd.core.database.HistoryDao
import app.watchd.core.database.HistoryEntity
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktHistoryEntry
import app.watchd.core.network.trakt.TraktStats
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

    /** Trakt's own totals, which count every play even when a runtime is missing locally. */
    suspend fun traktTotals(): TraktStats = api.myStats()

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
