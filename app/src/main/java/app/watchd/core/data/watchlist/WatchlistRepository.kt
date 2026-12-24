package app.watchd.core.data.watchlist

import app.watchd.core.data.anime.AniListLibrary
import app.watchd.core.data.anime.LibraryItem
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.ListEntry
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.data.title.TitleRepository
import app.watchd.core.data.title.traktType
import app.watchd.core.database.ProgressDao
import app.watchd.core.database.WatchlistEntity
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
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

/** One title you plan to watch or read. [id] is the TMDB id for movies and shows, the AniList id otherwise. */
data class WatchlistEntry(
    val kind: WatchKind,
    val id: Long,
    val title: String,
    val posterUrl: String?,
    val year: String?,
    val addedAt: Instant?,
) {
    val key: String get() = "${kind.name}:$id"
}

/**
 * One watchlist across services: the Trakt watchlist (movies and shows, cached by sync) and your
 * AniList "Planning" lists (anime, and manga when the manga tab is on). Removing a title takes it
 * off the service it came from.
 */
@Singleton
class WatchlistRepository @Inject constructor(
    private val dao: ProgressDao,
    private val titles: TitleRepository,
    private val library: AniListLibrary,
    private val settings: SettingsRepository,
) {
    private val planning = MutableStateFlow<List<WatchlistEntry>?>(null)

    /** Null until AniList has answered once (or straight away when not signed in to AniList). */
    val aniListLoaded: StateFlow<List<WatchlistEntry>?> = planning.asStateFlow()

    /** With anime turned off, AniList Planning stays out even if it was loaded earlier. */
    val entries: Flow<List<WatchlistEntry>> = combine(
        dao.watchlist(),
        planning,
        settings.settings.map { it.animeEnabled }.distinctUntilChanged(),
    ) { trakt, ani, anime ->
        (trakt.mapNotNull { it.toEntry() } + ani.orEmpty().takeIf { anime }.orEmpty())
            .sortedByDescending { it.addedAt ?: Instant.EPOCH }
    }

    val aniListSignedIn: Boolean get() = library.signedIn

    /** Loads your AniList Planning lists. Trakt's watchlist comes from the regular sync. */
    suspend fun refreshAniList() {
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
        planning.value =
            loaded.flatMap { it.orEmpty() }.filter { it.status == ListStatus.Planning }.map { it.toEntry() }
    }

    /** Keeps the list in step after an AniList status change made elsewhere (quick actions, a title page). */
    fun applyAniListStatus(entry: ListEntry, title: String, coverUrl: String?) {
        val kind = if (entry.manga) WatchKind.Manga else WatchKind.Anime
        val key = "${kind.name}:${entry.mediaId}"
        planning.update { list ->
            val rest = list.orEmpty().filterNot { it.key == key }
            if (entry.status == ListStatus.Planning) {
                rest + WatchlistEntry(kind, entry.mediaId, title, coverUrl, null, Instant.now())
            } else {
                rest
            }
        }
    }

    suspend fun remove(entry: WatchlistEntry) {
        when (entry.kind) {
            WatchKind.Movie, WatchKind.Show -> {
                val type = if (entry.kind == WatchKind.Movie) MediaType.Movie else MediaType.Tv
                titles.removeFromWatchlist(type, entry.id)
                dao.removeFromWatchlist(type.traktType, entry.id)
            }
            WatchKind.Anime, WatchKind.Manga -> {
                library.delete(library.entry(entry.id))
                planning.update { list -> list?.filterNot { it.key == entry.key } }
            }
        }
    }

    /** Puts a removed title back (the snackbar's Undo). */
    suspend fun restore(entry: WatchlistEntry) {
        when (entry.kind) {
            WatchKind.Movie, WatchKind.Show -> {
                val type = if (entry.kind == WatchKind.Movie) MediaType.Movie else MediaType.Tv
                titles.addToWatchlist(type, entry.id)
                titles.traktId(type, entry.id)?.let { traktId ->
                    dao.insertWatchlist(
                        listOf(
                            WatchlistEntity(
                                type = type.traktType,
                                traktId = traktId,
                                title = entry.title,
                                year = entry.year?.toIntOrNull(),
                                tmdbId = entry.id,
                                posterPath = entry.posterUrl?.substringAfterLast("/")?.let { "/$it" },
                                listedAt = (entry.addedAt ?: Instant.now()).toString(),
                            ),
                        ),
                    )
                }
            }
            WatchKind.Anime, WatchKind.Manga -> {
                val current = library.entry(entry.id)
                library.save(current, ListStatus.Planning, current.progress, current.score)
                planning.update { list -> list.orEmpty() + entry }
            }
        }
    }
}

private fun WatchlistEntity.toEntry(): WatchlistEntry? {
    val tmdb = tmdbId ?: return null
    return WatchlistEntry(
        kind = if (type == "movie") WatchKind.Movie else WatchKind.Show,
        id = tmdb,
        title = title,
        posterUrl = posterPath?.let { if (it.startsWith("http")) it else TmdbApi.poster(it) },
        year = year?.toString(),
        addedAt = listedAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
    )
}

private fun LibraryItem.toEntry() = WatchlistEntry(
    kind = if (type == LibraryType.Manga) WatchKind.Manga else WatchKind.Anime,
    id = mediaId,
    title = title,
    posterUrl = coverUrl,
    year = year?.toString(),
    addedAt = updatedAt.takeIf { it > 0 }?.let(Instant::ofEpochSecond),
)
