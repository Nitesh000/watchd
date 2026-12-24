package app.watchd.feature.anime

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import app.watchd.core.common.AnimeSeason
import app.watchd.core.common.Season
import app.watchd.core.data.anime.AniListLibrary
import app.watchd.core.data.anime.AnimeBrowsePagingSource
import app.watchd.core.data.anime.AnimeCountry
import app.watchd.core.data.anime.AnimeFormat
import app.watchd.core.data.anime.AnimeQuery
import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.anime.AnimeShelf
import app.watchd.core.data.anime.AnimeSort
import app.watchd.core.data.anime.AnimeSource
import app.watchd.core.data.anime.AnimeStatus
import app.watchd.core.data.anime.FilterTag
import app.watchd.core.data.anime.MangaShelf
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.model.AnimeItem
import app.watchd.navigation.AnimeBrowseRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
@HiltViewModel
class AnimeBrowseViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: AnimeRepository,
    settings: SettingsRepository,
    library: AniListLibrary,
    clock: Clock,
) : ViewModel(), AnimeFilterActions {
    private val route = savedStateHandle.toRoute<AnimeBrowseRoute>()
    override val currentYear: Int = LocalDate.now(clock).year
    private val season = AnimeSeason.of(LocalDate.now(clock))

    /** The shelf this screen opened from, for its title. Cleared once the user changes filters. */
    val shelf: AnimeShelf? = route.shelf?.takeUnless { route.manga }
        ?.let { name -> AnimeShelf.entries.firstOrNull { it.name == name } }
    val mangaShelf: MangaShelf? = route.shelf?.takeIf { route.manga }
        ?.let { name -> MangaShelf.entries.firstOrNull { it.name == name } }
    val manga: Boolean = route.manga
    val focusSearch: Boolean = route.search

    private val _query = MutableStateFlow(
        shelf?.query(season) ?: mangaShelf?.query()
            ?: AnimeQuery(
                manga = route.manga,
                genres = setOfNotNull(route.genre),
                tags = setOfNotNull(route.tag),
                search = route.query.orEmpty(),
            ),
    )
    val query: StateFlow<AnimeQuery> = _query.asStateFlow()

    val hideAdult: Flow<Boolean> = settings.settings.map { it.hideAdult }.distinctUntilChanged()

    /** "Hide titles on my lists" needs an AniList sign-in. */
    val signedIn: Boolean = library.signedIn

    private val _tags = MutableStateFlow<List<FilterTag>>(emptyList())
    val tags: StateFlow<List<FilterTag>> = _tags.asStateFlow()

    init {
        viewModelScope.launch { _tags.value = runCatching { repository.tags() }.getOrDefault(emptyList()) }
    }

    val results: Flow<PagingData<AnimeItem>> = combine(
        // Typing shouldn't fire a request per letter; filter taps apply at once.
        _query.debounce { if (it.search.isNotEmpty()) SEARCH_DEBOUNCE_MS else 0L },
        hideAdult,
    ) { query, hide -> query.copy(includeAdult = !hide) }
        .distinctUntilChanged()
        .flatMapLatest { query ->
            Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false)) {
                AnimeBrowsePagingSource(repository, query)
            }.flow
        }
        .cachedIn(viewModelScope)

    fun setSearch(value: String) = update { it.copy(search = value) }
    override fun setSort(sort: AnimeSort) = update { it.copy(sort = sort) }
    override fun toggleFormat(format: AnimeFormat) = update { it.copy(formats = it.formats.toggle(format)) }
    override fun setStatus(status: AnimeStatus?) = update { it.copy(status = status) }
    override fun setSeason(season: Season?) = update {
        it.copy(
            season = season,
            year =
            it.year ?: currentYear.takeIf { season != null },
        )
    }
    override fun setYear(year: Int?) = update {
        it.copy(year = year, season = it.season.takeIf { year != null }, yearFrom = null, yearTo = null)
    }

    /** Off, then included, then excluded, then off again. */
    override fun toggleGenre(genre: String) = update {
        when (genre) {
            in it.genres -> it.copy(genres = it.genres - genre, excludedGenres = it.excludedGenres + genre)
            in it.excludedGenres -> it.copy(excludedGenres = it.excludedGenres - genre)
            else -> it.copy(genres = it.genres + genre)
        }
    }
    override fun removeGenre(genre: String) = update {
        it.copy(genres = it.genres - genre, excludedGenres = it.excludedGenres - genre)
    }
    override fun setMinScore(score: Int?) = update { it.copy(minScore = score) }
    override fun setCountry(country: AnimeCountry?) = update { it.copy(country = country) }

    /** Off, then included, then excluded, then off again. */
    override fun toggleTag(tag: String) = update {
        when (tag) {
            in it.tags -> it.copy(tags = it.tags - tag, excludedTags = it.excludedTags + tag)
            in it.excludedTags -> it.copy(excludedTags = it.excludedTags - tag)
            else -> it.copy(tags = it.tags + tag)
        }
    }
    override fun setAnyTag(any: Boolean) = update { it.copy(anyTag = any) }
    override fun setStrongTags(on: Boolean) = update { it.copy(strongTags = on) }
    override fun toggleSource(source: AnimeSource) = update { it.copy(sources = it.sources.toggle(source)) }
    override fun setLength(min: Int?, max: Int?) = update { it.copy(lengthMin = min, lengthMax = max) }
    override fun setDuration(min: Int?, max: Int?) = update { it.copy(durationMin = min, durationMax = max) }

    /** A window replaces the single year and season. */
    override fun setYears(from: Int?, to: Int?) = update {
        val window = from != null || to != null
        it.copy(
            yearFrom = from,
            yearTo = to,
            year = it.year.takeUnless { window },
            season = it.season.takeUnless { window },
        )
    }
    override fun setMinPopularity(value: Int?) = update { it.copy(minPopularity = value) }
    override fun setHideOnList(on: Boolean) = update { it.copy(hideOnList = on) }
    fun clearFilters() = update { it.cleared() }

    private fun update(block: (AnimeQuery) -> AnimeQuery) = _query.update(block)

    private fun <T> Set<T>.toggle(value: T): Set<T> = if (value in this) this - value else this + value

    private companion object {
        const val PAGE_SIZE = 30
        const val SEARCH_DEBOUNCE_MS = 350L
    }
}
