package app.watchd.core.data.lists

import app.watchd.core.data.auth.TraktAuthStore
import app.watchd.core.database.lists.TitleStatusDao
import app.watchd.core.database.lists.TitleStatusEntity
import app.watchd.core.model.MediaType
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktSyncItems
import app.watchd.core.network.trakt.TraktSyncMovie
import app.watchd.core.network.trakt.TraktSyncShow
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException

/** Where a movie or show is for you, the same five lists AniList has. */
enum class WatchStatus {
    Planning,
    Watching,
    Completed,
    Paused,
    Dropped,
    ;

    /** Titles in these lists come off the Trakt watchlist, which only holds what you're watching. */
    val leavesTraktWatchlist: Boolean get() = this == Completed || this == Dropped

    companion object {
        fun from(name: String?): WatchStatus? = entries.firstOrNull { it.name == name }
    }
}

/** What a status is about. [type] is "movie" or "show". */
data class StatusTitle(
    val type: String,
    val tmdbId: Long,
    val title: String,
    val traktId: Long? = null,
    val year: Int? = null,
    val posterPath: String? = null,
    val imdbId: String? = null,
    val tvdbId: Long? = null,
) {
    val isMovie: Boolean get() = type == MOVIE

    companion object {
        const val MOVIE = "movie"
        const val SHOW = "show"

        fun typeOf(type: MediaType) = if (type == MediaType.Movie) MOVIE else SHOW
    }
}

/**
 * Your movie and show lists, kept on the phone with no limit. Trakt still records what you watch;
 * its watchlist only mirrors what you're watching (added when a title becomes Watching, removed
 * when you finish or drop it), so a free account's watchlist limit never loses anything here.
 */
@Singleton
class TitleStatusRepository @Inject constructor(
    private val dao: TitleStatusDao,
    private val trakt: TraktApi,
    private val auth: TraktAuthStore,
    private val clock: Clock,
) {
    private val lock = Mutex()
    private val _traktFull = MutableStateFlow(false)

    /** Trakt refused a watchlist add because the account's limit is reached. */
    val traktFull: StateFlow<Boolean> = _traktFull.asStateFlow()

    val all: Flow<List<TitleStatusEntity>> = dao.observeAll()

    fun observe(type: MediaType, tmdbId: Long): Flow<TitleStatusEntity?> = dao.observe(StatusTitle.typeOf(type), tmdbId)

    suspend fun get(type: MediaType, tmdbId: Long): TitleStatusEntity? = dao.get(StatusTitle.typeOf(type), tmdbId)

    /** You picked [status] for [title]. */
    suspend fun set(title: StatusTitle, status: WatchStatus) {
        val before = lock.withLock {
            val old = dao.get(title.type, title.tmdbId)
            dao.upsert(listOf(merge(old, title, status, manual = true, at = clock.millis())))
            old
        }
        mirror(title, WatchStatus.from(before?.status), status)
    }

    /** Takes [title] off your lists, and off the Trakt watchlist if it was there for watching. */
    suspend fun remove(type: String, tmdbId: Long) {
        val old = lock.withLock { dao.get(type, tmdbId)?.also { dao.delete(type, tmdbId) } } ?: return
        if (WatchStatus.from(old.status) == WatchStatus.Watching) {
            traktRemove(listOf(old.toTitle()))
        }
    }

    /** Puts back what [remove] took away (the snackbar's Undo). */
    suspend fun restore(entity: TitleStatusEntity) {
        lock.withLock { dao.upsert(listOf(entity)) }
        if (WatchStatus.from(entity.status) == WatchStatus.Watching) traktAdd(listOf(entity.toTitle()))
    }

    /**
     * You just watched [title]: a movie is Completed, a show Watching until [finished]. This
     * replaces even a status you chose, since watching is newer news than the choice.
     */
    suspend fun watched(title: StatusTitle, finished: Boolean) {
        val status = if (title.isMovie || finished) WatchStatus.Completed else WatchStatus.Watching
        val before = lock.withLock {
            val old = dao.get(title.type, title.tmdbId)
            dao.upsert(listOf(merge(old, title, status, manual = false, at = clock.millis())))
            old
        }
        val old = WatchStatus.from(before?.status)
        // Trakt drops a show from its watchlist as you watch it, so put a Watching show back each time.
        mirror(title, old, status, force = status == WatchStatus.Watching)
    }

    /** After unmarking a whole title watched: it's no longer Watching or Completed. */
    suspend fun unwatched(type: String, tmdbId: Long) {
        val old = lock.withLock { dao.get(type, tmdbId) } ?: return
        if (!old.manual) remove(type, tmdbId)
    }

    /** Writes many statuses at once (sync and restore), without touching Trakt. */
    internal suspend fun upsertAll(items: List<TitleStatusEntity>) = lock.withLock { dao.upsert(items) }

    internal suspend fun snapshot(): List<TitleStatusEntity> = lock.withLock { dao.all() }

    private suspend fun mirror(title: StatusTitle, old: WatchStatus?, new: WatchStatus, force: Boolean = false) {
        when {
            new == WatchStatus.Watching && (force || old != new) -> traktAdd(listOf(title))
            new.leavesTraktWatchlist && old != new -> traktRemove(listOf(title))
        }
    }

    /** Best effort: the status is saved here whatever Trakt says. Returns false once Trakt is full. */
    internal suspend fun traktAdd(titles: List<StatusTitle>): Boolean {
        if (titles.isEmpty() || auth.session.value == null) return true
        return try {
            titles.chunked(PER_REQUEST).forEach { trakt.addToWatchlist(it.syncItems()) }
            _traktFull.value = false
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (e.code() == HTTP_ACCOUNT_LIMIT) _traktFull.value = true
            e.code() != HTTP_ACCOUNT_LIMIT
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            true
        }
    }

    internal suspend fun traktRemove(titles: List<StatusTitle>) {
        if (titles.isEmpty() || auth.session.value == null) return
        try {
            titles.chunked(PER_REQUEST).forEach { trakt.removeFromWatchlist(it.syncItems()) }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            // The next sync compares the lists again and retries.
        }
    }

    internal companion object {
        const val PER_REQUEST = 100

        /** Trakt's "account limit exceeded", sent when a free account's watchlist is full. */
        const val HTTP_ACCOUNT_LIMIT = 420
    }
}

internal fun merge(
    old: TitleStatusEntity?,
    title: StatusTitle,
    status: WatchStatus,
    manual: Boolean,
    at: Long,
): TitleStatusEntity = TitleStatusEntity(
    type = title.type,
    tmdbId = title.tmdbId,
    traktId = title.traktId ?: old?.traktId,
    imdbId = title.imdbId ?: old?.imdbId,
    tvdbId = title.tvdbId ?: old?.tvdbId,
    title = title.title.ifBlank { old?.title.orEmpty() },
    year = title.year ?: old?.year,
    posterPath = title.posterPath ?: old?.posterPath,
    status = status.name,
    manual = manual,
    addedAt = old?.addedAt ?: at,
    updatedAt = if (old?.status == status.name && old.manual == manual) old.updatedAt else at,
    rating = old?.rating,
)

internal fun TitleStatusEntity.toTitle() = StatusTitle(type, tmdbId, title, traktId, year, posterPath, imdbId, tvdbId)

private fun List<StatusTitle>.syncItems(): TraktSyncItems {
    fun ids(t: StatusTitle) = TraktIds(trakt = t.traktId, tmdb = t.tmdbId)
    return TraktSyncItems(
        movies = filter { it.isMovie }.map { TraktSyncMovie(ids(it)) },
        shows = filterNot { it.isMovie }.map { TraktSyncShow(ids(it)) },
    )
}
