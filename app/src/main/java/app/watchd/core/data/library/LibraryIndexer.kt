package app.watchd.core.data.library

import app.watchd.core.data.anime.AniListLibrary
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.history.TYPE_MOVIE
import app.watchd.core.data.lists.TitleStatusSync
import app.watchd.core.database.HistoryDao
import app.watchd.core.database.LibraryDao
import app.watchd.core.database.LibraryEntity
import app.watchd.core.database.ProgressDao
import app.watchd.core.database.lists.TitleStatusDao
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.core.sync.SyncHook
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Builds the on-device library index after each sync: every title you've watched, your watchlist,
 * Up next, and your AniList anime and manga. Searching it is a full-text index lookup, so it stays
 * instant however large the library gets, and it works offline.
 */
@Singleton
class LibraryIndexer @Inject constructor(
    private val library: LibraryDao,
    private val history: HistoryDao,
    private val progress: ProgressDao,
    private val aniList: AniListLibrary,
    private val clock: Clock,
    private val statuses: TitleStatusDao,
    private val statusSync: TitleStatusSync,
) : SyncHook {
    private val lock = Mutex()

    /** Your lists update first, so the index includes their changes. */
    override suspend fun afterSync() {
        runCatching { statusSync.afterSync() }.onFailure { if (it is CancellationException) throw it }
        rebuild()
    }

    /** Builds the index the first time it's needed, for libraries synced before it existed. */
    suspend fun ensureBuilt() {
        if (library.count() == 0) rebuild()
    }

    suspend fun rebuild() = lock.withLock {
        val now = clock.millis()
        val rows = LinkedHashMap<String, LibraryEntity>()
        (traktRows(now) + aniListRows(now)).forEach { row ->
            val old = rows[row.key]
            rows[row.key] =
                old?.copy(posterUrl = old.posterUrl ?: row.posterUrl, touchedAt = maxOf(old.touchedAt, row.touchedAt))
                    ?: row
        }
        library.replaceAll(rows.values.toList(), now)
    }

    private suspend fun traktRows(now: Long): List<LibraryEntity> = buildList {
        progress.upNextOnce().forEach { up ->
            val id = up.showTmdbId ?: return@forEach
            add(
                row(
                    "tv",
                    id,
                    up.showTitle,
                    null,
                    TmdbApi.poster(up.posterPath),
                    "up_next",
                    up.lastWatchedAt.millis(),
                    now,
                ),
            )
        }
        statuses.all().forEach { e ->
            add(row(kindOf(e.type), e.tmdbId, e.title, e.year, TmdbApi.poster(e.posterPath), "list", e.updatedAt, now))
        }
        history.titles().forEach { h ->
            add(row(kindOf(h.type), h.tmdbId, h.title, h.year, null, "history", h.watchedAt, now))
        }
    }

    private suspend fun aniListRows(now: Long): List<LibraryEntity> {
        if (!aniList.signedIn) return emptyList()
        return LibraryType.entries.flatMap { type ->
            val kind = if (type == LibraryType.Manga) "manga" else "anime"
            runCatching { aniList.collection(type, includeAdult = true) }.getOrDefault(emptyList()).map { item ->
                row(kind, item.mediaId, item.title, item.year, item.coverUrl, "anilist", item.updatedAt * MILLIS, now)
            }
        }
    }

    private fun kindOf(traktType: String) = if (traktType == TYPE_MOVIE) "movie" else "tv"

    @Suppress("LongParameterList")
    private fun row(
        kind: String,
        id: Long,
        title: String,
        year: Int?,
        poster: String?,
        source: String,
        touched: Long,
        now: Long,
    ) =
        LibraryEntity("$kind:$id", kind, title, year, poster, id, source, touched, now)

    private fun String?.millis(): Long =
        this?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L

    private companion object {
        const val MILLIS = 1000L
    }
}

/**
 * Turns what someone typed into an FTS4 query: every word must start a word in the title, so
 * "spy fam" finds "Spy x Family". Returns null when there's nothing searchable.
 */
fun ftsQuery(input: String): String? {
    val words = input.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return null
    return words.joinToString(" ") { "\"$it*\"" }
}
