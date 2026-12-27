package app.watchd.feature.section

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.title.TitleRepository
import app.watchd.core.model.AnimeDetails
import app.watchd.core.model.MediaType
import app.watchd.core.model.TitleDetails
import app.watchd.navigation.SECTION_ANILIST
import app.watchd.navigation.SectionRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The page the row belongs to: a TMDB movie or show, or an AniList anime or manga. */
sealed interface SectionSource {
    data class Title(val details: TitleDetails) : SectionSource
    data class Anime(val details: AnimeDetails) : SectionSource
}

data class SectionUiState(
    val route: SectionRoute,
    val source: SectionSource? = null,
    val loading: Boolean = true,
    val error: String? = null,
) {
    val section: DetailSection get() = DetailSection.valueOf(route.section)
}

/**
 * One row of a detail page in full. The page was just open, so this reads the same details again
 * from cache: TMDB's HTTP cache, or the AniList pages kept in memory. No new request, usually.
 */
@HiltViewModel
class SectionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val titles: TitleRepository,
    private val anime: AnimeRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<SectionRoute>()
    private val _state = MutableStateFlow(SectionUiState(route))
    val state: StateFlow<SectionUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val source = if (route.source == SECTION_ANILIST) {
                    SectionSource.Anime(anime.recentDetails(route.id))
                } else {
                    SectionSource.Title(titles.details(MediaType.valueOf(route.source), route.id))
                }
                _state.update { it.copy(source = source, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }
}
