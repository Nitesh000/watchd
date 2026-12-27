package app.watchd.feature.title

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.comments.CommentTarget
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.progress.WatchedTitle
import app.watchd.core.data.progress.WatchlistKeeper
import app.watchd.core.data.ratings.RatingTarget
import app.watchd.core.data.ratings.RatingsRepository
import app.watchd.core.data.title.NextEpisode
import app.watchd.core.data.title.TitleRepository
import app.watchd.core.data.title.traktType
import app.watchd.core.database.ProgressDao
import app.watchd.core.database.WatchlistEntity
import app.watchd.core.model.MediaType
import app.watchd.core.model.RatingDistribution
import app.watchd.core.model.TitleDetails
import app.watchd.core.sync.SyncScheduler
import app.watchd.navigation.TitleRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TitleUiState(
    val route: TitleRoute,
    val details: TitleDetails? = null,
    val loading: Boolean = true,
    /** A pull to refresh is running; the page stays on screen. */
    val refreshing: Boolean = false,
    val error: String? = null,
    val ratings: RatingDistribution? = null,
    val signedIn: Boolean = false,
    val onWatchlist: Boolean = false,
    val busy: Boolean = false,
    val traktId: Long? = null,
    val watched: Boolean = false,
    val watchStateKnown: Boolean = false,
    /** For a show you've started: the episode to watch next. */
    val next: NextEpisode? = null,
    /** Your Trakt rating, 0 to 10; null when signed out or not loaded yet. */
    val myRating: Int? = null,
) {
    val type: MediaType get() = MediaType.valueOf(route.type)
    val commentTarget: CommentTarget? get() = traktId?.let {
        if (type == MediaType.Movie) CommentTarget.Movie(it) else CommentTarget.Show(it)
    }
}

sealed interface TitleEvent {
    data class Message(val text: TitleMessage) : TitleEvent
    data class Error(val message: String?) : TitleEvent
}

enum class TitleMessage { AddedToWatchlist, RemovedFromWatchlist, MarkedWatched, MarkedSeriesWatched, MarkedUnwatched }

@HiltViewModel
class TitleViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: TitleRepository,
    private val auth: TraktAuthRepository,
    private val dao: ProgressDao,
    private val clock: Clock,
    private val sync: SyncScheduler,
    private val watchlist: WatchlistKeeper,
    private val ratingsRepo: RatingsRepository,
    private val history: HistoryRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<TitleRoute>()
    private val type = MediaType.valueOf(route.type)
    private val local = MutableStateFlow(TitleUiState(route))
    private val events = Channel<TitleEvent>(Channel.BUFFERED)
    val eventFlow: Flow<TitleEvent> = events.receiveAsFlow()

    val state: StateFlow<TitleUiState> = combine(
        local,
        auth.session.map { it != null },
        dao.isOnWatchlist(type.traktType, route.tmdbId),
    ) { s, signedIn, onWatchlist -> s.copy(signedIn = signedIn, onWatchlist = onWatchlist) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TitleUiState(route))

    init {
        load()
    }

    /** Pull to refresh: details from TMDB (skipping the cache), ratings and your watch state. */
    fun refresh() {
        if (local.value.refreshing) return
        local.update { it.copy(refreshing = true) }
        load(fresh = true)
    }

    fun load(fresh: Boolean = false) {
        local.update { it.copy(loading = !fresh, error = null) }
        viewModelScope.launch {
            try {
                val details = repository.details(type, route.tmdbId, fresh = fresh)
                local.update { it.copy(details = details, loading = false, refreshing = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                // A failed refresh keeps what's on screen.
                local.update {
                    it.copy(loading = false, refreshing = false, error = if (it.details == null) e.message else null)
                }
            }
        }
        if (auth.isConfigured) {
            viewModelScope.launch {
                val ratings = runCatching { repository.ratings(type, route.tmdbId) }.getOrNull()
                local.update { it.copy(ratings = ratings) }
            }
            viewModelScope.launch {
                val traktId = runCatching { repository.traktId(type, route.tmdbId) }.getOrNull()
                val watchState = if (traktId != null && auth.session.value != null) {
                    runCatching { repository.watchState(type, route.tmdbId) }.getOrNull()
                } else {
                    null
                }
                val mine = if (traktId != null && auth.session.value != null) {
                    runCatching { ratingsRepo.mine(ratingTarget(traktId)) }.getOrNull()
                } else {
                    null
                }
                local.update {
                    it.copy(
                        traktId = traktId,
                        myRating = mine,
                        watched = watchState?.watched ?: false,
                        next = watchState?.next,
                        watchStateKnown = true,
                    )
                }
            }
        }
    }

    private fun ratingTarget(traktId: Long) =
        if (type == MediaType.Movie) RatingTarget.Movie(traktId) else RatingTarget.Show(traktId)

    /** Rates this title 1–10 on Trakt (0 removes the rating); the stars update straight away. */
    fun rate(rating: Int) {
        val traktId = local.value.traktId ?: return
        val before = local.value.myRating
        local.update { it.copy(myRating = rating) }
        viewModelScope.launch {
            try {
                ratingsRepo.rate(ratingTarget(traktId), rating)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                local.update { it.copy(myRating = before) }
                events.send(TitleEvent.Error(e.message))
            }
        }
    }

    fun toggleWatchlist() = action {
        val details = local.value.details
        if (state.value.onWatchlist) {
            repository.removeFromWatchlist(type, route.tmdbId)
            dao.removeFromWatchlist(type.traktType, route.tmdbId)
            TitleMessage.RemovedFromWatchlist
        } else {
            repository.addToWatchlist(type, route.tmdbId)
            val traktId = repository.traktId(type, route.tmdbId)
            if (traktId != null) {
                dao.insertWatchlist(
                    listOf(
                        WatchlistEntity(
                            type = type.traktType,
                            traktId = traktId,
                            title = details?.title ?: route.title,
                            year = details?.year?.toIntOrNull(),
                            tmdbId = route.tmdbId,
                            posterPath = details?.posterUrl?.substringAfterLast("/")?.let { "/$it" },
                            listedAt = clock.instant().toString(),
                        ),
                    ),
                )
            }
            TitleMessage.AddedToWatchlist
        }
    }

    fun markWatched() = action {
        repository.markMovieWatched(route.tmdbId)
        local.update { it.copy(watched = true) }
        keepOnWatchlist()
        TitleMessage.MarkedWatched
    }

    fun markSeriesWatched() = action {
        repository.markShowWatched(route.tmdbId)
        local.update { it.copy(watched = true, next = null) }
        keepOnWatchlist()
        // Continue watching and history catch up in the background.
        sync.syncNow()
        TitleMessage.MarkedSeriesWatched
    }

    /** Takes the movie, or every episode of the show, off your Trakt history: for a mistaken tap. */
    fun unmarkWatched() = action {
        history.removeTitle(type, route.tmdbId)
        local.update { it.copy(watched = false, next = null) }
        // Continue watching, stats and history catch up in the background.
        sync.syncNow()
        TitleMessage.MarkedUnwatched
    }

    private suspend fun keepOnWatchlist() {
        val traktId = local.value.traktId ?: repository.traktId(type, route.tmdbId) ?: return
        val details = local.value.details
        watchlist.keep(
            WatchedTitle(
                type = type.traktType,
                traktId = traktId,
                tmdbId = route.tmdbId,
                title = details?.title ?: route.title,
                year = details?.year?.toIntOrNull(),
                posterPath = details?.posterUrl?.substringAfterLast("/")?.let { "/$it" },
            ),
        )
    }

    private fun action(block: suspend () -> TitleMessage) {
        if (local.value.busy) return
        local.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                events.send(TitleEvent.Message(block()))
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                events.send(TitleEvent.Error(e.message))
            } finally {
                local.update { it.copy(busy = false) }
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
