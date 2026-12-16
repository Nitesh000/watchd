package app.watchd.feature.continuewatching

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.progress.ProgressRepository
import app.watchd.core.data.settings.SettingsRepository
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
)

sealed interface ContinueEvent {
    data class MarkedWatched(val item: UpNextEntity) : ContinueEvent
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
) : ViewModel() {
    private val transient = MutableStateFlow(Transient())
    private val events = Channel<ContinueEvent>(Channel.BUFFERED)
    val eventFlow: Flow<ContinueEvent> = events.receiveAsFlow()

    val state: StateFlow<ContinueUiState> = combine(
        auth.session.map { it != null }.distinctUntilChanged(),
        progress.upNext(),
        progress.upcoming(),
        progress.watchlist(),
        combine(settings.settings, transient, ::Pair),
    ) { signedIn, upNext, upcoming, watchlist, (userSettings, t) ->
        ContinueUiState(
            configured = auth.isConfigured,
            signedIn = signedIn,
            refreshing = t.refreshing,
            firstLoad = t.firstLoad,
            upcoming = upcoming,
            upNext = upNext,
            watchlist = watchlist,
            spoilerSafe = userSettings.spoilerSafe,
            marking = t.marking,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        ContinueUiState(configured = auth.isConfigured),
    )

    init {
        // Refresh whenever the user becomes signed in (app start, or right after OAuth).
        viewModelScope.launch {
            auth.session.map { it != null }.distinctUntilChanged().collect { signedIn ->
                if (signedIn) refresh() else transient.update { Transient() }
            }
        }
    }

    fun authorizeUrl(): Uri = auth.authorizeUrl()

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

    fun undoMarkWatched(item: UpNextEntity) {
        viewModelScope.launch {
            runCatching { progress.unmarkWatched(item) }.onFailure { events.send(ContinueEvent.Error(it.message)) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
