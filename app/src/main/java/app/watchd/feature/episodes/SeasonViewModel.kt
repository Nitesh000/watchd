package app.watchd.feature.episodes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.episodes.EpisodeRepository
import app.watchd.core.data.episodes.SeasonDetails
import app.watchd.core.data.episodes.WatchedEpisodes
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.navigation.SeasonRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SeasonUiState(
    val route: SeasonRoute,
    val season: SeasonDetails? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val signedIn: Boolean = false,
    val showTraktId: Long? = null,
    val watched: WatchedEpisodes = WatchedEpisodes.Empty,
    val spoilerSafe: Boolean = false,
    val pending: Set<Int> = emptySet(),
) {
    fun isWatched(episode: Int) = (route.season to episode) in watched
    val canTrack: Boolean get() = signedIn && showTraktId != null
}

@HiltViewModel
class SeasonViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: EpisodeRepository,
    private val settings: SettingsRepository,
    private val auth: TraktAuthRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<SeasonRoute>()
    private val local = MutableStateFlow(SeasonUiState(route))

    val state: StateFlow<SeasonUiState> = combine(local, settings.settings, auth.session) { s, userSettings, session ->
        s.copy(spoilerSafe = userSettings.spoilerSafe, signedIn = session != null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), local.value)

    init {
        load()
    }

    fun load() {
        local.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val season = repository.season(route.showTmdbId, route.season)
                local.update { it.copy(season = season, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                local.update { it.copy(loading = false, error = e.message) }
            }
        }
        if (auth.session.value != null) {
            viewModelScope.launch {
                val traktId = runCatching { repository.showTraktId(route.showTmdbId) }.getOrNull() ?: return@launch
                val specials = settings.settings.first().showSpecials
                val watched = runCatching { repository.watched(traktId, specials) }.getOrDefault(WatchedEpisodes.Empty)
                local.update { it.copy(showTraktId = traktId, watched = watched) }
            }
        }
    }

    fun toggle(episode: Int) = setWatched(listOf(episode), !local.value.isWatched(episode))

    fun markAll() {
        val episodes = local.value.season?.episodes?.map { it.number }.orEmpty()
        setWatched(episodes.filterNot { local.value.isWatched(it) }, watched = true)
    }

    private fun setWatched(episodes: List<Int>, watched: Boolean) {
        val traktId = local.value.showTraktId ?: return
        if (episodes.isEmpty()) return
        val keys = episodes.map { route.season to it }.toSet()
        // Optimistic: flip immediately, roll back on failure.
        local.update { s ->
            s.copy(
                watched = WatchedEpisodes(if (watched) s.watched.watched + keys else s.watched.watched - keys),
                pending = s.pending + episodes,
            )
        }
        viewModelScope.launch {
            val result = runCatching { repository.setWatched(traktId, route.season, episodes, watched) }
            local.update { s ->
                val rolledBack = if (result.isFailure) {
                    WatchedEpisodes(if (watched) s.watched.watched - keys else s.watched.watched + keys)
                } else {
                    s.watched
                }
                s.copy(watched = rolledBack, pending = s.pending - episodes.toSet())
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
