package app.watchd.feature.episodes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.comments.CommentTarget
import app.watchd.core.data.episodes.Episode
import app.watchd.core.data.episodes.EpisodeRepository
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.model.RatingDistribution
import app.watchd.navigation.EpisodeRoute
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

data class EpisodeUiState(
    val route: EpisodeRoute,
    val episode: Episode? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val signedIn: Boolean = false,
    val showTraktId: Long? = null,
    val watched: Boolean = false,
    val watchStateKnown: Boolean = false,
    val ratings: RatingDistribution? = null,
    val spoilerSafe: Boolean = false,
    val pending: Boolean = false,
) {
    val commentTarget: CommentTarget? get() = showTraktId?.let {
        CommentTarget.Episode(it, route.season, route.episode)
    }
    val hideDetails: Boolean get() = spoilerSafe && !watched
}

@HiltViewModel
class EpisodeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: EpisodeRepository,
    private val settings: SettingsRepository,
    private val auth: TraktAuthRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<EpisodeRoute>()
    private val local = MutableStateFlow(EpisodeUiState(route))

    val state: StateFlow<EpisodeUiState> = combine(local, settings.settings, auth.session) { s, userSettings, session ->
        s.copy(spoilerSafe = userSettings.spoilerSafe, signedIn = session != null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), local.value)

    init {
        load()
    }

    fun load() {
        local.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val episode = repository.season(route.showTmdbId, route.season).episodes.first {
                    it.number ==
                        route.episode
                }
                local.update { it.copy(episode = episode, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                local.update { it.copy(loading = false, error = e.message) }
            }
        }
        if (!auth.isConfigured) return
        viewModelScope.launch {
            val traktId = runCatching { repository.showTraktId(route.showTmdbId) }.getOrNull() ?: return@launch
            local.update { it.copy(showTraktId = traktId) }
            launch {
                val ratings = runCatching { repository.ratings(traktId, route.season, route.episode) }.getOrNull()
                local.update { it.copy(ratings = ratings) }
            }
            if (auth.session.value != null) {
                val specials = settings.settings.first().showSpecials
                val watched = runCatching {
                    (route.season to route.episode) in repository.watched(traktId, specials)
                }.getOrNull()
                local.update { it.copy(watched = watched == true, watchStateKnown = watched != null) }
            } else {
                local.update { it.copy(watchStateKnown = true) }
            }
        }
    }

    fun toggleWatched() {
        val s = local.value
        val traktId = s.showTraktId ?: return
        if (s.pending) return
        val target = !s.watched
        local.update { it.copy(watched = target, pending = true) }
        viewModelScope.launch {
            val ok = runCatching {
                repository.setWatched(traktId, route.season, listOf(route.episode), target)
            }.isSuccess
            local.update { it.copy(watched = if (ok) target else !target, pending = false) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
