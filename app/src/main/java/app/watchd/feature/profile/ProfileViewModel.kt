package app.watchd.feature.profile

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.history.TYPE_EPISODE
import app.watchd.core.data.history.TYPE_MOVIE
import app.watchd.core.data.progress.PosterResolver
import app.watchd.core.data.stats.StatsSummary
import app.watchd.core.data.stats.WatchStats
import app.watchd.core.database.HistoryEntity
import app.watchd.core.database.ProgressDao
import app.watchd.core.database.WatchlistEntity
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A poster in one of the profile rows. [count] is episodes watched for shows. */
data class ProfileTitle(val item: MediaItem, val count: Int = 0)

data class ProfileUiState(
    val configured: Boolean = false,
    val signedIn: Boolean = false,
    val displayName: String? = null,
    val username: String? = null,
    val avatarUrl: String? = null,
    val summary: StatsSummary? = null,
    val shows: List<ProfileTitle> = emptyList(),
    val movies: List<ProfileTitle> = emptyList(),
    val watchlist: List<ProfileTitle> = emptyList(),
    val showCount: Int = 0,
    val movieCount: Int = 0,
)

private const val ROW_LIMIT = 20
private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: TraktAuthRepository,
    history: HistoryRepository,
    progressDao: ProgressDao,
    private val posters: PosterResolver,
    private val clock: Clock,
) : ViewModel() {
    /** Posters resolved from TMDB, keyed by [posterKey]. History rows don't carry images. */
    private val resolved = MutableStateFlow<Map<String, String>>(emptyMap())
    private val requested = mutableSetOf<String>()

    val state: StateFlow<ProfileUiState> = combine(
        auth.session,
        history.history,
        progressDao.watchlist(),
        resolved,
    ) { session, plays, watchlist, images ->
        val zone = ZoneId.systemDefault()
        val shows = latestShows(plays)
        val movies = latestMovies(plays)
        ProfileUiState(
            configured = auth.isConfigured,
            signedIn = session != null,
            displayName = session?.displayName,
            username = session?.username,
            avatarUrl = session?.avatarUrl,
            summary = if (plays.isEmpty()) {
                null
            } else {
                WatchStats.summary(
                    plays,
                    LocalDate.now(clock.withZone(zone)),
                    zone,
                )
            },
            shows = shows.take(ROW_LIMIT).map { it.withPoster(images) },
            movies = movies.take(ROW_LIMIT).map { it.withPoster(images) },
            watchlist = watchlist.filter { it.tmdbId != null }.take(ROW_LIMIT).map { it.toProfileTitle() },
            showCount = shows.size,
            movieCount = movies.size,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ProfileUiState())

    init {
        viewModelScope.launch { auth.refreshProfile() }
    }

    fun authorizeUrl(): Uri = auth.authorizeUrl()

    /** Called as poster rows come into view; each title is looked up once. */
    fun loadPosters(titles: List<ProfileTitle>) {
        val missing = titles.filter { it.item.posterUrl == null && requested.add(posterKey(it.item)) }
        if (missing.isEmpty()) return
        viewModelScope.launch {
            for (title in missing) {
                val path = when (title.item.type) {
                    MediaType.Tv -> posters.showPoster(title.item.tmdbId)
                    MediaType.Movie -> posters.moviePoster(title.item.tmdbId)
                }
                TmdbApi.poster(path)?.let { url -> resolved.update { it + (posterKey(title.item) to url) } }
            }
        }
    }

    private fun ProfileTitle.withPoster(images: Map<String, String>): ProfileTitle =
        images[posterKey(item)]?.let { copy(item = item.copy(posterUrl = it)) } ?: this
}

private fun posterKey(item: MediaItem) = "${item.type}:${item.tmdbId}"

/** Shows by most recent watch, newest first, with how many episodes were watched. */
internal fun latestShows(plays: List<HistoryEntity>): List<ProfileTitle> = plays
    .filter { it.type == TYPE_EPISODE && it.tmdbId != null }
    .groupBy { it.tmdbId!! }
    .map { (id, episodes) ->
        val latest = episodes.maxBy { it.watchedAt }
        latest.watchedAt to ProfileTitle(
            MediaItem(id, MediaType.Tv, latest.title, null, null, latest.year?.toString(), null),
            count = episodes.distinctBy { it.season to it.episode }.size,
        )
    }
    .sortedByDescending { it.first }
    .map { it.second }

internal fun latestMovies(plays: List<HistoryEntity>): List<ProfileTitle> = plays
    .filter { it.type == TYPE_MOVIE && it.tmdbId != null }
    .sortedByDescending { it.watchedAt }
    .distinctBy { it.tmdbId }
    .map { ProfileTitle(MediaItem(it.tmdbId!!, MediaType.Movie, it.title, null, null, it.year?.toString(), null)) }

private fun WatchlistEntity.toProfileTitle() = ProfileTitle(
    MediaItem(
        tmdbId = checkNotNull(tmdbId),
        type = if (type == "movie") MediaType.Movie else MediaType.Tv,
        title = title,
        posterUrl = TmdbApi.poster(posterPath),
        backdropUrl = null,
        year = year?.toString(),
        rating = null,
    ),
)
