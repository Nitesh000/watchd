package app.watchd.feature.episodes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.core.data.anime.AniListEpisodeSync
import app.watchd.core.data.anime.ListEntry
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.episodes.EpisodeRepository
import app.watchd.core.data.episodes.SeasonDetails
import app.watchd.core.data.episodes.WatchedEpisodes
import app.watchd.core.data.progress.WatchedTitle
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
    val refreshing: Boolean = false,
    val season: SeasonDetails? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val signedIn: Boolean = false,
    val showTraktId: Long? = null,
    val watched: WatchedEpisodes = WatchedEpisodes.Empty,
    val spoilerSafe: Boolean = false,
    val pending: Set<Int> = emptySet(),
    val earlierPrompt: EarlierPrompt? = null,
    /** Your AniList entry, when this season was opened from an anime and you're signed in to AniList. */
    val aniList: ListEntry? = null,
) {
    /** Trakt's watched episodes plus the ones your AniList progress covers. */
    val allWatched: WatchedEpisodes get() {
        val entry = aniList ?: return watched
        val link = route.aniListLink ?: return watched
        return watched.with(link.watchedKeys(entry.progress), watched = true)
    }

    fun isWatched(episode: Int) = (route.season to episode) in allWatched
    val canTrack: Boolean get() = (signedIn && showTraktId != null) || aniList != null
}

@HiltViewModel
class SeasonViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: EpisodeRepository,
    private val settings: SettingsRepository,
    private val auth: TraktAuthRepository,
    private val aniListSync: AniListEpisodeSync,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<SeasonRoute>()
    private val local = MutableStateFlow(SeasonUiState(route))

    val state: StateFlow<SeasonUiState> = combine(local, settings.settings, auth.session) { s, userSettings, session ->
        s.copy(spoilerSafe = userSettings.spoilerSafe, signedIn = session != null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), local.value)

    init {
        load()
    }

    /** Pull to refresh: TMDB (skipping the cache) and your Trakt state. */
    fun refresh() {
        if (local.value.refreshing) return
        local.update { it.copy(refreshing = true) }
        load(fresh = true)
    }

    fun load(fresh: Boolean = false) {
        local.update { it.copy(loading = !fresh, error = null) }
        viewModelScope.launch {
            try {
                val season = repository.season(route.showTmdbId, route.season, fresh)
                local.update { it.copy(season = season, loading = false, refreshing = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                local.update {
                    it.copy(loading = false, refreshing = false, error = if (it.season == null) e.message else null)
                }
            }
        }
        route.aniListLink?.let { link ->
            viewModelScope.launch {
                val entry = aniListSync.entry(link)
                local.update { it.copy(aniList = entry ?: it.aniList) }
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

    /** Ticking an episode with unwatched ones before it asks first (see [answerEarlier]). */
    fun toggle(episode: Int) {
        val s = local.value
        val key = route.season to episode
        if (s.isWatched(episode)) {
            setWatched(setOf(key), watched = false)
            return
        }
        val earlier = s.allWatched.earlierUnwatched(route.season, episode)
        if (earlier.isEmpty()) {
            setWatched(setOf(key), watched = true)
        } else {
            local.update { it.copy(earlierPrompt = EarlierPrompt(key, earlier)) }
        }
    }

    /** Marks the prompted episode, and the earlier ones too when [includeEarlier]. */
    fun answerEarlier(includeEarlier: Boolean) {
        val prompt = local.value.earlierPrompt ?: return
        local.update { it.copy(earlierPrompt = null) }
        setWatched(
            if (includeEarlier) (prompt.earlier + prompt.target).toSet() else setOf(prompt.target),
            watched = true,
        )
    }

    fun dismissEarlier() = local.update { it.copy(earlierPrompt = null) }

    fun markAll() {
        val episodes = local.value.season?.episodes?.map { it.number }.orEmpty()
        setWatched(episodes.filterNot { local.value.isWatched(it) }.map { route.season to it }.toSet(), watched = true)
    }

    /** Marks [keys] on Trakt (when signed in) and moves your AniList progress to match (when linked). */
    private fun setWatched(keys: Set<Pair<Int, Int>>, watched: Boolean) {
        val traktId = local.value.showTraktId?.takeIf { auth.session.value != null }
        val entry = local.value.aniList
        val link = route.aniListLink.takeIf { entry != null }
        if (keys.isEmpty() || (traktId == null && link == null)) return
        val here = keys.filter { it.first == route.season }.map { it.second }.toSet()
        // Optimistic: flip immediately, roll back on failure.
        local.update { s ->
            s.copy(
                watched = s.watched.with(keys, watched),
                aniList = entry.afterMark(link, keys, watched),
                pending = s.pending + here,
            )
        }
        viewModelScope.launch {
            val outcome = markBoth(
                keys,
                watched,
                traktId,
                { id -> WatchedTitle("show", id, route.showTmdbId, route.showTitle) },
                entry,
                link,
                repository,
                aniListSync,
                route.showTitle,
            )
            local.update { s ->
                s.copy(
                    watched = if (outcome.traktFailed) s.watched.with(keys, !watched) else s.watched,
                    aniList = outcome.aniList,
                    pending = s.pending - here,
                )
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
