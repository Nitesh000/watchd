package app.watchd.feature.anime

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.core.data.anime.AniListVotes
import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.animemap.AnimeMapping
import app.watchd.core.data.animemap.AnimeMappingRepository
import app.watchd.core.model.AnimeCharacter
import app.watchd.core.model.AnimeDetails
import app.watchd.core.model.AnimeRef
import app.watchd.core.model.RecommendationVote
import app.watchd.navigation.AnimeDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AnimeDetailUiState(
    val route: AnimeDetailRoute,
    val details: AnimeDetails? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    /** Null while the mapping is loading, or when there is none. */
    val mapping: AnimeMapping? = null,
    val mappingChecked: Boolean = false,
    val showSpoilerTags: Boolean = false,
)

@HiltViewModel
class AnimeDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: AnimeRepository,
    private val mappings: AnimeMappingRepository,
    private val votes: AniListVotes,
) : ViewModel() {
    /** Hearts and recommendation votes need an AniList sign-in. */
    val canVote: Boolean get() = votes.canVote
    private val busy = mutableSetOf<String>()
    private val route = savedStateHandle.toRoute<AnimeDetailRoute>()
    private val _state = MutableStateFlow(AnimeDetailUiState(route))
    val state: StateFlow<AnimeDetailUiState> = _state.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            val mapping = runCatching { mappings.mappingFor(route.aniListId) }.getOrNull()
                ?.takeIf { it.tmdbTvId != null || it.tmdbMovieId != null }
            _state.update { it.copy(mapping = mapping, mappingChecked = true) }
        }
    }

    /** Pull to refresh. AniList's API is POST, so nothing is served from the HTTP cache. */
    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        load(fresh = true)
    }

    fun load(fresh: Boolean = false) {
        _state.update { it.copy(loading = !fresh, error = null) }
        viewModelScope.launch {
            try {
                val details = repository.details(route.aniListId)
                _state.update { it.copy(details = details, loading = false, refreshing = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                _state.update {
                    it.copy(loading = false, refreshing = false, error = if (it.details == null) e.message else null)
                }
            }
        }
    }

    fun toggleSpoilerTags() = _state.update { it.copy(showSpoilerTags = !it.showSpoilerTags) }

    /** Hearts or un-hearts a character, showing the change straight away and undoing it if AniList refuses. */
    fun toggleFavourite(character: AnimeCharacter) {
        val key = "c${character.id}"
        if (!busy.add(key)) return
        val before = currentCharacter(character.id) ?: character
        setCharacter(before.toggled())
        viewModelScope.launch {
            if (runCatching { votes.toggleCharacter(before.id) }.isFailure) setCharacter(before)
            busy.remove(key)
        }
    }

    /** Votes a recommendation up or down; voting the same way again takes the vote back. */
    fun rate(ref: AnimeRef, up: Boolean) {
        val key = "r${ref.id}"
        if (!busy.add(key)) return
        val before = currentRef(ref.id)?.vote ?: ref.vote ?: RecommendationVote(0, 0)
        val wanted = nextVote(before.mine, up)
        setVote(ref.id, RecommendationVote(before.rating - before.mine + wanted, wanted))
        viewModelScope.launch {
            val saved = runCatching { votes.rate(route.aniListId, ref.id, wanted) }.getOrNull()
            setVote(ref.id, saved ?: before)
            busy.remove(key)
        }
    }

    private fun currentCharacter(id: Long) = _state.value.details?.characters?.firstOrNull { it.id == id }

    private fun currentRef(id: Long) = _state.value.details?.recommendations?.firstOrNull { it.id == id }

    private fun setCharacter(character: AnimeCharacter) = _state.update { state ->
        val details = state.details ?: return@update state
        state.copy(
            details = details.copy(
                characters = details.characters.map {
                    if (it.id ==
                        character.id
                    ) {
                        character
                    } else {
                        it
                    }
                },
            ),
        )
    }

    private fun setVote(id: Long, vote: RecommendationVote) = _state.update { state ->
        val details = state.details ?: return@update state
        state.copy(
            details = details.copy(
                recommendations = details.recommendations.map { if (it.id == id) it.copy(vote = vote) else it },
            ),
        )
    }
}

private fun AnimeCharacter.toggled() = copy(
    favourite = !favourite,
    favourites = favourites?.let { if (favourite) it - 1 else it + 1 },
)

/** The vote after tapping up ([up]) or down when [mine] is the current one: tapping it again clears it. */
internal fun nextVote(mine: Int, up: Boolean): Int {
    val tapped = if (up) 1 else -1
    return if (mine == tapped) 0 else tapped
}
