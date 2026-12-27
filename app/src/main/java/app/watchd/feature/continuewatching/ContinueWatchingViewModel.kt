package app.watchd.feature.continuewatching

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.progress.ProgressRepository
import app.watchd.core.data.settings.ContinueFilter
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.database.AnimeMappingDao
import app.watchd.core.database.UpNextEntity
import app.watchd.core.database.UpcomingEntity
import app.watchd.core.database.WatchlistEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ContinueUiState(
    val configured: Boolean = true,
    val signedIn: Boolean = false,
    val refreshing: Boolean = false,
    /** True until the first refresh after sign-in finishes; drives skeletons when the cache is empty. */
    val firstLoad: Boolean = true,
    val upcoming: List<UpcomingEntity> = emptyList(),
    val upNext: List<UpNextEntity> = emptyList(),
    val watchlist: List<WatchlistEntity> = emptyList(),
    val spoilerSafe: Boolean = false,
    /** Shows currently being marked, so their tick buttons can show progress and ignore double taps. */
    val marking: Set<Long> = emptySet(),
    val filter: ContinueFilter = ContinueFilter.All,
    val showTimeLeft: Boolean = true,
) {
    /** Aired episodes left across Up next, and their running time when Trakt knows it. */
    val episodesLeft: Int get() = upNext.sumOf { (it.aired - it.completed).coerceAtLeast(0) }
    val minutesLeft: Int get() = upNext.sumOf { (it.aired - it.completed).coerceAtLeast(0) * (it.runtime ?: 0) }
}

/** TMDB ids that are anime (from the AniList mapping), so Continue can split anime from the rest. */
private data class AnimeIds(val shows: Set<Long> = emptySet(), val movies: Set<Long> = emptySet())

sealed interface ContinueEvent {
    data class MarkedWatched(val item: UpNextEntity) : ContinueEvent
    data class Hidden(val item: UpNextEntity) : ContinueEvent
    data class Error(val message: String?) : ContinueEvent
}

private data class Transient(
    val refreshing: Boolean = false,
    val firstLoad: Boolean = true,
    val marking: Set<Long> = emptySet(),
)

@HiltViewModel
class ContinueWatchingViewModel @Inject constructor(
    private val auth: TraktAuthRepository,
    private val progress: ProgressRepository,
    private val settings: SettingsRepository,
    private val mappings: AnimeMappingDao,
) : ViewModel() {
    private val transient = MutableStateFlow(Transient())
    private val animeIds = MutableStateFlow(AnimeIds())
    private val events = Channel<ContinueEvent>(Channel.BUFFERED)
    val eventFlow: Flow<ContinueEvent> = events.receiveAsFlow()

    val state: StateFlow<ContinueUiState> = combine(
        auth.session.map { it != null }.distinctUntilChanged(),
        progress.upNext(),
        progress.upcoming(),
        progress.watchlist(),
        combine(settings.settings, transient, animeIds, ::Triple),
    ) { signedIn, upNext, upcoming, watchlist, (userSettings, t, anime) ->
        val filter = if (userSettings.animeEnabled) userSettings.continueFilter else ContinueFilter.All
        val watchingIds = upNext.mapNotNullTo(HashSet()) { it.showTmdbId }
        fun keepShow(tmdbId: Long?) = when (filter) {
            ContinueFilter.All -> true
            ContinueFilter.Anime -> tmdbId in anime.shows
            ContinueFilter.MoviesTv -> tmdbId !in anime.shows
        }
        fun keepListed(item: WatchlistEntity): Boolean {
            val isAnime = if (item.type == "movie") item.tmdbId in anime.movies else item.tmdbId in anime.shows
            return when (filter) {
                ContinueFilter.All -> true
                ContinueFilter.Anime -> isAnime
                ContinueFilter.MoviesTv -> !isAnime
            }
        }
        ContinueUiState(
            configured = auth.isConfigured,
            signedIn = signedIn,
            refreshing = t.refreshing,
            firstLoad = t.firstLoad,
            upcoming = upcoming.filter { keepShow(it.showTmdbId) },
            upNext = upNext.filter { keepShow(it.showTmdbId) },
            // A show you're watching already has its Up next row; don't list it twice.
            watchlist = watchlist.filter { keepListed(it) && !(it.type == "show" && it.tmdbId in watchingIds) },
            spoilerSafe = userSettings.spoilerSafe,
            showTimeLeft = userSettings.showTimeLeft,
            marking = t.marking,
            filter = filter,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        ContinueUiState(configured = auth.isConfigured),
    )

    init {
        viewModelScope.launch { loadAnimeIds() }
        // Refresh whenever the user becomes signed in (app start, or right after OAuth).
        viewModelScope.launch {
            auth.session.map { it != null }.distinctUntilChanged().collect { signedIn ->
                if (signedIn) refresh() else transient.update { Transient() }
            }
        }
    }

    fun authorizeUrl(): Uri = auth.authorizeUrl()

    private suspend fun loadAnimeIds() {
        animeIds.value = AnimeIds(mappings.animeShowIds().toSet(), mappings.animeMovieIds().toSet())
    }

    fun setFilter(filter: ContinueFilter) {
        viewModelScope.launch { settings.setContinueFilter(filter) }
    }

    fun refresh() {
        if (transient.value.refreshing) return
        transient.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            try {
                progress.refresh(showSpecials = settings.settings.first().showSpecials)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                events.send(ContinueEvent.Error(e.message))
            } finally {
                transient.update { it.copy(refreshing = false, firstLoad = false) }
                // The mapping may have arrived with this sync.
                loadAnimeIds()
            }
        }
    }

    fun markWatched(item: UpNextEntity) {
        if (item.showTraktId in transient.value.marking) return
        transient.update { it.copy(marking = it.marking + item.showTraktId) }
        viewModelScope.launch {
            try {
                progress.markWatched(item, showSpecials = settings.settings.first().showSpecials)
                events.send(ContinueEvent.MarkedWatched(item))
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                events.send(ContinueEvent.Error(e.message))
            } finally {
                transient.update { it.copy(marking = it.marking - item.showTraktId) }
            }
        }
    }

    fun hide(item: UpNextEntity) {
        viewModelScope.launch {
            runCatching { progress.hide(item) }
                .onSuccess { events.send(ContinueEvent.Hidden(item)) }
                .onFailure { events.send(ContinueEvent.Error(it.message)) }
        }
    }

    fun unhide(item: UpNextEntity) {
        viewModelScope.launch {
            runCatching { progress.unhide(item) }.onFailure { events.send(ContinueEvent.Error(it.message)) }
        }
    }

    fun undoMarkWatched(item: UpNextEntity) {
        viewModelScope.launch {
            runCatching { progress.unmarkWatched(item) }.onFailure { events.send(ContinueEvent.Error(it.message)) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
