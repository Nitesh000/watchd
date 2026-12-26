package app.watchd.feature.episodes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.core.data.anime.AniListEpisodeSync
import app.watchd.core.data.anime.ListEntry
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.comments.CommentTarget
import app.watchd.core.data.episodes.Episode
import app.watchd.core.data.episodes.EpisodeRepository
import app.watchd.core.data.episodes.WatchedEpisodes
import app.watchd.core.data.progress.WatchedTitle
import app.watchd.core.data.ratings.RatingTarget
import app.watchd.core.data.ratings.RatingsRepository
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
    val refreshing: Boolean = false,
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
    val progress: WatchedEpisodes = WatchedEpisodes.Empty,
    val earlierPrompt: EarlierPrompt? = null,
    /** Your Trakt rating, 0 to 10; null when signed out or not loaded yet. */
    val myRating: Int? = null,
    /** Your AniList entry, when opened from an anime and you're signed in to AniList. */
    val aniList: ListEntry? = null,
) {
    /** Watched on Trakt, or covered by your AniList progress. */
    val isWatched: Boolean get() = watched || (route.season to route.episode) in aniListKeys

    private val aniListKeys: Set<Pair<Int, Int>> get() =
        aniList?.let { entry -> route.aniListLink?.watchedKeys(entry.progress) }.orEmpty()

    /** Trakt progress plus AniList's, for "mark earlier episodes" and the next episode. */
    val allProgress: WatchedEpisodes get() = progress.with(aniListKeys, watched = true)

    val canMark: Boolean get() = (signedIn && showTraktId != null) || aniList != null

    val commentTarget: CommentTarget? get() = showTraktId?.let {
        CommentTarget.Episode(it, route.season, route.episode)
    }
    val hideDetails: Boolean get() = spoilerSafe && !isWatched

    /** The next aired episode, so the page can step forward without going back to the season. */
    val next: Pair<Int, Int>? get() = progress.nextAfter(route.season, route.episode)
}

@HiltViewModel
class EpisodeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: EpisodeRepository,
    private val settings: SettingsRepository,
    private val auth: TraktAuthRepository,
    private val ratingsRepo: RatingsRepository,
    private val aniListSync: AniListEpisodeSync,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<EpisodeRoute>()
    private val local = MutableStateFlow(EpisodeUiState(route))

    val state: StateFlow<EpisodeUiState> = combine(local, settings.settings, auth.session) { s, userSettings, session ->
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
                val episode = repository.season(route.showTmdbId, route.season, fresh).episodes.first {
                    it.number ==
                        route.episode
                }
                local.update { it.copy(episode = episode, loading = false, refreshing = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                local.update {
                    it.copy(loading = false, refreshing = false, error = if (it.episode == null) e.message else null)
                }
            }
        }
        route.aniListLink?.let { link ->
            viewModelScope.launch {
                val entry = aniListSync.entry(link)
                local.update { it.copy(aniList = entry ?: it.aniList) }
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
                launch {
                    val mine = runCatching { ratingsRepo.mine(ratingTarget(traktId)) }.getOrNull()
                    local.update { it.copy(myRating = mine) }
                }
                val specials = settings.settings.first().showSpecials
                val progress = runCatching { repository.watched(traktId, specials) }.getOrNull()
                local.update {
                    it.copy(
                        watched = progress?.contains(route.season to route.episode) == true,
                        watchStateKnown = progress != null,
                        progress = progress ?: WatchedEpisodes.Empty,
                    )
                }
            } else {
                local.update { it.copy(watchStateKnown = true) }
            }
        }
    }

    private fun ratingTarget(showTraktId: Long) = RatingTarget.Episode(showTraktId, route.season, route.episode)

    /** Rates this episode 1–10 on Trakt (0 removes the rating); the stars update straight away. */
    fun rate(rating: Int) {
        val traktId = local.value.showTraktId ?: return
        val before = local.value.myRating
        local.update { it.copy(myRating = rating) }
        viewModelScope.launch {
            val ok = runCatching { ratingsRepo.rate(ratingTarget(traktId), rating) }.isSuccess
            if (!ok) local.update { it.copy(myRating = before) }
        }
    }

    /** Unticks, or ticks; with unwatched aired episodes before this one it asks first ([answerEarlier]). */
    fun toggleWatched() {
        val s = local.value
        if ((s.showTraktId == null && s.aniList == null) || s.pending) return
        val key = route.season to route.episode
        val earlier = if (s.isWatched) emptyList() else s.allProgress.earlierUnwatched(route.season, route.episode)
        if (earlier.isEmpty()) {
            setWatched(setOf(key), !s.isWatched)
        } else {
            local.update { it.copy(earlierPrompt = EarlierPrompt(key, earlier)) }
        }
    }

    fun answerEarlier(includeEarlier: Boolean) {
        val prompt = local.value.earlierPrompt ?: return
        local.update { it.copy(earlierPrompt = null) }
        setWatched(
            if (includeEarlier) (prompt.earlier + prompt.target).toSet() else setOf(prompt.target),
            watched = true,
        )
    }

    fun dismissEarlier() = local.update { it.copy(earlierPrompt = null) }

    /** Marks [keys] on Trakt (when signed in) and moves your AniList progress to match (when linked). */
    private fun setWatched(keys: Set<Pair<Int, Int>>, watched: Boolean) {
        val traktId = local.value.showTraktId?.takeIf { auth.session.value != null }
        val entry = local.value.aniList
        val link = route.aniListLink.takeIf { entry != null }
        if (traktId == null && link == null) return
        val before = local.value
        local.update {
            it.copy(
                watched = watched,
                pending = true,
                progress = it.progress.with(keys, watched),
                aniList = entry.afterMark(link, keys, watched),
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
            local.update {
                it.copy(
                    pending = false,
                    watched = if (outcome.traktFailed) before.watched else it.watched,
                    progress = if (outcome.traktFailed) before.progress else it.progress,
                    aniList = outcome.aniList,
                )
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
