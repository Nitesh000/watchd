package app.watchd.core.data.watchlist

import app.watchd.core.data.anime.AniListLibrary
import app.watchd.core.data.anime.LibraryItem
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.ListEntry
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.lists.StatusTitle
import app.watchd.core.data.lists.TitleStatusRepository
import app.watchd.core.data.lists.TitleStatusSync
import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.database.lists.TitleStatusEntity
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** What a watchlist title is, which also says where it's kept: Trakt for movies and shows, AniList for the rest. */
enum class WatchKind { Movie, Show, Anime, Manga }

/** One title on your lists. [id] is the TMDB id for movies and shows, the AniList id otherwise. */
data class WatchlistEntry(
    val kind: WatchKind,
    val id: Long,
    val title: String,
    val posterUrl: String?,
    val year: String?,
    val addedAt: Instant?,
    val status: WatchStatus = WatchStatus.Planning,
) {
    val key: String get() = "${kind.name}:$id"
}

/**
 * Your lists across services: movies and shows from Watchd's own lists (kept on the phone), and
 * anime and manga from AniList. [entries] has every list; [planned] only Planning, the watchlist.
 * Removing a title takes it off where it's kept.
 */
@Singleton
class WatchlistRepository @Inject constructor(
    private val statuses: TitleStatusRepository,
    private val statusSync: TitleStatusSync,
    private val library: AniListLibrary,
    private val settings: SettingsRepository,
) {
    private val planning = MutableStateFlow<List<WatchlistEntry>?>(null)

    /** Null until AniList has answered once (or straight away when not signed in to AniList). */
    val aniListLoaded: StateFlow<List<WatchlistEntry>?> = planning.asStateFlow()

    /** Every list. With anime turned off, AniList stays out even if it was loaded earlier. */
    val entries: Flow<List<WatchlistEntry>> = combine(
        statuses.all,
        planning,
        settings.settings.map { it.animeEnabled }.distinctUntilChanged(),
    ) { mine, ani, anime ->
        (mine.mapNotNull { it.toEntry() } + ani.orEmpty().takeIf { anime }.orEmpty())
            .sortedByDescending { it.addedAt ?: Instant.EPOCH }
    }

    /** Only what you plan to watch or read: the watchlist. */
    val planned: Flow<List<WatchlistEntry>> = entries.map { all -> all.filter { it.status == WatchStatus.Planning } }

    val aniListSignedIn: Boolean get() = library.signedIn

    /** Trakt refused a title for the watchlist because the free account's list is full. */
    val traktFull: StateFlow<Boolean> get() = statuses.traktFull

    /** Loads your AniList lists, and posters for any of your own titles still missing one. */
    suspend fun refreshAniList() {
        runCatching { statusSync.fillPosters() }.onFailure { if (it is CancellationException) throw it }
        if (!library.signedIn) {
            planning.value = emptyList()
            return
        }
        val prefs = settings.settings.first()
        val includeAdult = !prefs.hideAdult
        val loaded = coroutineScope {
            val anime = async { runCatching { library.collection(LibraryType.Anime, includeAdult) }.getOrNull() }
            val manga = async {
                if (prefs.showManga) {
                    runCatching {
                        library.collection(LibraryType.Manga, includeAdult)
                    }.getOrNull()
                } else {
                    emptyList()
                }
            }
            listOf(anime.await(), manga.await())
        }
        // Keep what we had if AniList didn't answer.
        if (loaded.all { it == null } && planning.value != null) return
        planning.value = loaded.flatMap { it.orEmpty() }.map { it.toEntry() }
    }

    /** Keeps the list in step after an AniList status change made elsewhere (quick actions, a title page). */
    fun applyAniListStatus(entry: ListEntry, title: String, coverUrl: String?) {
        val kind = if (entry.manga) WatchKind.Manga else WatchKind.Anime
        val key = "${kind.name}:${entry.mediaId}"
        planning.update { list ->
            val old = list.orEmpty().firstOrNull { it.key == key }
            val rest = list.orEmpty().filterNot { it.key == key }
            val status = entry.status?.toWatchStatus() ?: return@update rest
            rest +
                (
                    old?.copy(status = status)
                        ?: WatchlistEntry(kind, entry.mediaId, title, coverUrl, null, Instant.now(), status)
                    )
        }
    }

    suspend fun remove(entry: WatchlistEntry) {
        when (entry.kind) {
            WatchKind.Movie, WatchKind.Show -> {
                removed[entry.key] = statuses.get(entry.mediaType(), entry.id)
                statuses.remove(StatusTitle.typeOf(entry.mediaType()), entry.id)
            }
            WatchKind.Anime, WatchKind.Manga -> {
                library.delete(library.entry(entry.id))
                planning.update { list -> list?.filterNot { it.key == entry.key } }
            }
        }
    }

    /** Puts a removed title back (the snackbar's Undo), on the list it was on. */
    suspend fun restore(entry: WatchlistEntry) {
        when (entry.kind) {
            WatchKind.Movie, WatchKind.Show -> {
                val old = removed.remove(entry.key)
                if (old != null) {
                    statuses.restore(old)
                } else {
                    val type = StatusTitle.typeOf(entry.mediaType())
                    val poster = entry.posterUrl?.substringAfterLast("/")?.let { "/$it" }
                    statuses.set(StatusTitle(type, entry.id, entry.title, posterPath = poster), entry.status)
                }
            }
            WatchKind.Anime, WatchKind.Manga -> {
                val current = library.entry(entry.id)
                library.save(current, entry.status.toListStatus(), current.progress, current.score)
                planning.update { list -> list.orEmpty() + entry }
            }
        }
    }

    private val removed = java.util.concurrent.ConcurrentHashMap<String, TitleStatusEntity?>()
}

private fun WatchlistEntry.mediaType() = if (kind == WatchKind.Movie) MediaType.Movie else MediaType.Tv

private fun ListStatus.toWatchStatus(): WatchStatus = when (this) {
    ListStatus.Current, ListStatus.Repeating -> WatchStatus.Watching
    ListStatus.Planning -> WatchStatus.Planning
    ListStatus.Completed -> WatchStatus.Completed
    ListStatus.Paused -> WatchStatus.Paused
    ListStatus.Dropped -> WatchStatus.Dropped
}

private fun WatchStatus.toListStatus(): ListStatus = when (this) {
    WatchStatus.Watching -> ListStatus.Current
    WatchStatus.Planning -> ListStatus.Planning
    WatchStatus.Completed -> ListStatus.Completed
    WatchStatus.Paused -> ListStatus.Paused
    WatchStatus.Dropped -> ListStatus.Dropped
}

private fun TitleStatusEntity.toEntry(): WatchlistEntry? {
    val status = WatchStatus.from(status) ?: return null
    return WatchlistEntry(
        kind = if (type == StatusTitle.MOVIE) WatchKind.Movie else WatchKind.Show,
        id = tmdbId,
        title = title,
        posterUrl = posterPath?.let { if (it.startsWith("http")) it else TmdbApi.poster(it) },
        year = year?.toString(),
        addedAt = Instant.ofEpochMilli(if (status == WatchStatus.Planning) addedAt else updatedAt),
        status = status,
    )
}

private fun LibraryItem.toEntry() = WatchlistEntry(
    kind = if (type == LibraryType.Manga) WatchKind.Manga else WatchKind.Anime,
    id = mediaId,
    title = title,
    posterUrl = coverUrl,
    year = year?.toString(),
    addedAt = updatedAt.takeIf { it > 0 }?.let(Instant::ofEpochSecond),
    status = status.toWatchStatus(),
)
