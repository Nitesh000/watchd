package app.watchd.feature.quick

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.anime.AniListLibrary
import app.watchd.core.data.anime.ListEntry
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.progress.WatchedTitle
import app.watchd.core.data.progress.WatchlistKeeper
import app.watchd.core.data.title.TitleRepository
import app.watchd.core.data.title.traktType
import app.watchd.core.data.watchlist.WatchlistRepository
import app.watchd.core.database.ProgressDao
import app.watchd.core.database.WatchlistEntity
import app.watchd.core.model.MediaType
import app.watchd.core.sync.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QuickState(
    val target: QuickTarget? = null,
    val traktSignedIn: Boolean = false,
    val aniListSignedIn: Boolean = false,
    val onWatchlist: Boolean = false,
    /** Plays of the movie, or watched episodes of the show, in your local Trakt history. */
    val watchedCount: Int = 0,
    /** The AniList entry, once loaded; null while loading or when not signed in. */
    val entry: ListEntry? = null,
    val loadingEntry: Boolean = false,
    val busy: Boolean = false,
)

enum class QuickMessage {
    AddedToWatchlist,
    RemovedFromWatchlist,
    MarkedWatched,
    MarkedSeriesWatched,
    MarkedUnwatched,
    StatusSaved,
    ProgressSaved,
}

sealed interface QuickEvent {
    data class Done(val message: QuickMessage, val title: String) : QuickEvent
    data class Failed(val message: String?) : QuickEvent
}

/** Runs the long-press shortcuts: the same Trakt and AniList calls the title pages make. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class QuickActionsViewModel @Inject constructor(
    private val titles: TitleRepository,
    private val auth: TraktAuthRepository,
    private val dao: ProgressDao,
    private val library: AniListLibrary,
    private val watchlist: WatchlistKeeper,
    private val planned: WatchlistRepository,
    private val sync: SyncScheduler,
    private val clock: Clock,
    private val history: HistoryRepository,
) : ViewModel() {
    private val local = MutableStateFlow(QuickState())
    private var entryJob: Job? = null
    private val events = Channel<QuickEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    private val onWatchlist = local.flatMapLatest { s ->
        val target = s.target as? QuickTarget.Title
        if (target == null) flowOf(false) else dao.isOnWatchlist(target.type.traktType, target.tmdbId)
    }

    private val watchedCount = local.flatMapLatest { s ->
        val target = s.target as? QuickTarget.Title
        if (target == null) flowOf(0) else history.watchedCount(target.type, target.tmdbId)
    }

    val state: StateFlow<QuickState> = combine(local, auth.session, onWatchlist, watchedCount) {
            s,
            session,
            listed,
            n,
        ->
        s.copy(traktSignedIn = session != null, onWatchlist = listed, watchedCount = n)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), QuickState())

    fun open(target: QuickTarget) {
        val signedIn = library.signedIn
        local.value = QuickState(target = target, aniListSignedIn = signedIn)
        entryJob?.cancel()
        if (target is QuickTarget.Anime && signedIn) {
            local.update { it.copy(loadingEntry = true) }
            entryJob = viewModelScope.launch {
                val entry = try {
                    library.entry(target.aniListId)
                } catch (e: CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    events.send(QuickEvent.Failed(e.message))
                    null
                }
                local.update { it.copy(entry = entry, loadingEntry = false) }
            }
        }
    }

    fun close() {
        entryJob?.cancel()
        local.value = QuickState()
    }

    fun toggleWatchlist() {
        val target = local.value.target as? QuickTarget.Title ?: return
        val listed = state.value.onWatchlist
        run(target.title) {
            if (listed) {
                titles.removeFromWatchlist(target.type, target.tmdbId)
                dao.removeFromWatchlist(target.type.traktType, target.tmdbId)
                QuickMessage.RemovedFromWatchlist
            } else {
                titles.addToWatchlist(target.type, target.tmdbId)
                titles.traktId(target.type, target.tmdbId)?.let { traktId ->
                    dao.insertWatchlist(
                        listOf(
                            WatchlistEntity(
                                type = target.type.traktType,
                                traktId = traktId,
                                title = target.title,
                                year = target.subtitle?.take(YEAR_LENGTH)?.toIntOrNull(),
                                tmdbId = target.tmdbId,
                                posterPath = target.imageUrl?.substringAfterLast("/")?.let { "/$it" },
                                listedAt = clock.instant().toString(),
                            ),
                        ),
                    )
                }
                QuickMessage.AddedToWatchlist
            }
        }
    }

    /** Movies get a watch now; shows get every aired episode (the sheet asks for a second tap first). */
    fun markWatched() {
        val target = local.value.target as? QuickTarget.Title ?: return
        run(target.title) {
            if (target.type ==
                MediaType.Movie
            ) {
                titles.markMovieWatched(target.tmdbId)
            } else {
                titles.markShowWatched(target.tmdbId)
            }
            titles.traktId(target.type, target.tmdbId)?.let { traktId ->
                watchlist.keep(
                    WatchedTitle(
                        type = target.type.traktType,
                        traktId = traktId,
                        tmdbId = target.tmdbId,
                        title = target.title,
                        year = target.subtitle?.take(YEAR_LENGTH)?.toIntOrNull(),
                        posterPath = target.imageUrl?.substringAfterLast("/")?.let { "/$it" },
                    ),
                )
            }
            sync.syncNow()
            if (target.type == MediaType.Movie) QuickMessage.MarkedWatched else QuickMessage.MarkedSeriesWatched
        }
    }

    /** Takes the movie, or every episode of the show, off your Trakt history (a mistaken mark). */
    fun unmarkWatched() {
        val target = local.value.target as? QuickTarget.Title ?: return
        run(target.title) {
            history.removeTitle(target.type, target.tmdbId)
            sync.syncNow()
            QuickMessage.MarkedUnwatched
        }
    }

    fun setStatus(status: ListStatus) {
        val target = local.value.target ?: return
        val entry = local.value.entry ?: return
        val progress = if (status == ListStatus.Completed) entry.total ?: entry.progress else entry.progress
        run(target.title) {
            val saved = library.save(entry, status, progress, entry.score)
            local.update { it.copy(entry = saved) }
            planned.applyAniListStatus(saved, target.title, target.imageUrl)
            QuickMessage.StatusSaved
        }
    }

    /** One more episode (or chapter); starts the entry as Watching when it isn't on a list yet. */
    fun addOne() {
        val target = local.value.target ?: return
        val entry = local.value.entry ?: return
        val next = entry.progress + 1
        val status = when {
            entry.total != null && next >= entry.total -> ListStatus.Completed
            entry.status == null || entry.status == ListStatus.Planning -> ListStatus.Current
            else -> entry.status
        }
        run(target.title) {
            val saved = library.save(entry, status, next, entry.score)
            local.update { it.copy(entry = saved) }
            planned.applyAniListStatus(saved, target.title, target.imageUrl)
            QuickMessage.ProgressSaved
        }
    }

    private fun run(title: String, block: suspend () -> QuickMessage) {
        if (local.value.busy) return
        local.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                events.send(QuickEvent.Done(block(), title))
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                events.send(QuickEvent.Failed(e.message))
            } finally {
                local.update { it.copy(busy = false) }
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT = 5_000L
        const val YEAR_LENGTH = 4
    }
}
