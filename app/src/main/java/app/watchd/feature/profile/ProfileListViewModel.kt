package app.watchd.feature.profile

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.R
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.progress.PosterResolver
import app.watchd.core.database.ProgressDao
import app.watchd.core.sync.SyncScheduler
import app.watchd.navigation.ProfileListRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The three Profile rows that open a full list. */
enum class ProfileList(@StringRes val title: Int) {
    Shows(R.string.profile_shows_row),
    Movies(R.string.profile_movies_row),
    Watchlist(R.string.profile_watchlist_row),
}

private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class ProfileListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    history: HistoryRepository,
    progressDao: ProgressDao,
    posters: PosterResolver,
    private val sync: SyncScheduler,
) : ViewModel() {
    /** Pull to refresh: the lists come from the cache, so sync it. */
    fun refresh() = sync.syncNow()

    val list: ProfileList = ProfileList.valueOf(savedStateHandle.toRoute<ProfileListRoute>().list)
    private val posterCache = PosterCache(viewModelScope, posters)

    private val titles: Flow<List<ProfileTitle>> = when (list) {
        ProfileList.Shows -> history.history.map(::latestShows)
        ProfileList.Movies -> history.history.map(::latestMovies)
        ProfileList.Watchlist -> progressDao.watchlist().map { rows ->
            rows.filter { it.tmdbId != null }.map { it.toProfileTitle() }
        }
    }

    /** Null until the first load, so the screen can show skeletons. */
    val items: StateFlow<List<ProfileTitle>?> = combine(titles, posterCache.resolved) { list, images ->
        list.map { it.withPoster(images) }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun loadPosters(titles: List<ProfileTitle>) = posterCache.load(titles)
}
