package app.watchd.feature.profile

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.auth.AniListAuthRepository
import app.watchd.core.data.auth.AniListSession
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.auth.TraktSession
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.history.TYPE_EPISODE
import app.watchd.core.data.history.TYPE_MOVIE
import app.watchd.core.data.progress.PosterResolver
import app.watchd.core.data.settings.ProfileIdentity
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.data.stats.ActivityDays
import app.watchd.core.data.stats.StatsSummary
import app.watchd.core.data.stats.WatchStats
import app.watchd.core.data.watchlist.WatchlistEntry
import app.watchd.core.data.watchlist.WatchlistRepository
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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A poster in one of the profile rows. [count] is episodes watched for shows. */
data class ProfileTitle(val item: MediaItem, val count: Int = 0)

/** One signed-in account as the Profile header shows it. */
data class ProfileAccount(
    val source: ProfileIdentity,
    val name: String?,
    val handle: String?,
    val avatarUrl: String?,
    val bannerUrl: String?,
)

/** The account the header shows, and the other one (if signed in) as a compact chip. */
data class ProfileAccounts(val primary: ProfileAccount? = null, val secondary: ProfileAccount? = null) {
    val canChoose: Boolean get() = primary != null && secondary != null
}

data class ProfileUiState(
    val configured: Boolean = false,
    val signedIn: Boolean = false,
    val accounts: ProfileAccounts = ProfileAccounts(),
    val summary: StatsSummary? = null,
    val shows: List<ProfileTitle> = emptyList(),
    val movies: List<ProfileTitle> = emptyList(),
    val watchlist: List<ProfileTitle> = emptyList(),
    /** Trakt watchlist and AniList Planning together, newest first. */
    val planned: List<WatchlistEntry> = emptyList(),
    val showCount: Int = 0,
    val movieCount: Int = 0,
    val watchlistCount: Int = 0,
)

private const val ROW_LIMIT = 20
private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: TraktAuthRepository,
    history: HistoryRepository,
    progressDao: ProgressDao,
    posters: PosterResolver,
    private val clock: Clock,
    private val aniList: AniListAuthRepository,
    private val settings: SettingsRepository,
    private val activityDays: ActivityDays,
    private val watchlistRepository: WatchlistRepository,
) : ViewModel() {
    private val posterCache = PosterCache(viewModelScope, posters)

    private val accounts = combine(
        auth.session,
        aniList.session,
        settings.settings.map { it.profileIdentity }.distinctUntilChanged(),
    ) { trakt, ani, preferred -> profileAccounts(trakt, ani, preferred) }

    val state: StateFlow<ProfileUiState> = combine(
        auth.session,
        accounts,
        combine(history.history, activityDays.aniList, ::Pair),
        progressDao.watchlist(),
        posterCache.resolved,
    ) { session, accounts, (plays, aniListDays), watchlist, images ->
        val zone = ZoneId.systemDefault()
        val shows = latestShows(plays)
        val movies = latestMovies(plays)
        ProfileUiState(
            configured = auth.isConfigured,
            signedIn = session != null,
            accounts = accounts,
            summary = if (plays.isEmpty()) {
                null
            } else {
                WatchStats.summary(
                    plays,
                    LocalDate.now(clock.withZone(zone)),
                    zone,
                    otherDays = aniListDays,
                )
            },
            shows = shows.take(ROW_LIMIT).map { it.withPoster(images) },
            movies = movies.take(ROW_LIMIT).map { it.withPoster(images) },
            watchlist = watchlist.filter { it.tmdbId != null }.take(ROW_LIMIT).map { it.toProfileTitle() },
            showCount = shows.size,
            movieCount = movies.size,
            watchlistCount = watchlist.count { it.tmdbId != null },
        )
    }.flowOn(Dispatchers.Default)
        .combine(watchlistRepository.entries) { state, planned -> state.copy(planned = planned) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ProfileUiState())

    init {
        viewModelScope.launch { auth.refreshProfile() }
        // Anime and manga days count towards the streak too.
        viewModelScope.launch { runCatching { activityDays.refresh() } }
        viewModelScope.launch { runCatching { watchlistRepository.refreshAniList() } }
        // Picks up the AniList banner for accounts that signed in before it was stored.
        viewModelScope.launch { runCatching { aniList.refreshViewer() } }
    }

    fun showOnProfile(identity: ProfileIdentity) {
        viewModelScope.launch { settings.setProfileIdentity(identity) }
    }

    fun authorizeUrl(): Uri = auth.authorizeUrl()

    /** Called as poster rows come into view; each title is looked up once. */
    fun loadPosters(titles: List<ProfileTitle>) = posterCache.load(titles)
}

internal fun profileAccounts(
    trakt: TraktSession?,
    ani: AniListSession?,
    preferred: ProfileIdentity,
): ProfileAccounts {
    val traktAccount = trakt?.let {
        ProfileAccount(ProfileIdentity.Trakt, it.displayName ?: it.username, it.username, it.avatarUrl, it.coverUrl)
    }
    val aniAccount = ani?.let {
        ProfileAccount(ProfileIdentity.AniList, it.name, handle = null, it.avatarUrl, it.bannerUrl)
    }
    val (first, second) = if (preferred ==
        ProfileIdentity.AniList
    ) {
        aniAccount to traktAccount
    } else {
        traktAccount to aniAccount
    }
    return if (first != null) ProfileAccounts(first, second) else ProfileAccounts(second, null)
}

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

internal fun WatchlistEntity.toProfileTitle() = ProfileTitle(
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
