package app.watchd.feature.credits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import androidx.paging.LoadState
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import app.watchd.R
import app.watchd.core.data.credits.CompanyProfile
import app.watchd.core.data.credits.CompanyRepository
import app.watchd.core.data.credits.CompanySorts
import app.watchd.core.data.credits.WorksPagingSource
import app.watchd.core.data.credits.sourceUrl
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.ListSearchField
import app.watchd.core.designsystem.component.ListToolButtons
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.WatchdPullToRefresh
import app.watchd.core.designsystem.component.catalogCells
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.model.AnimeItem
import app.watchd.core.model.Company
import app.watchd.core.model.CompanyKind
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.model.WorksSort
import app.watchd.core.model.titleMatches
import app.watchd.feature.anime.animeResults
import app.watchd.feature.movies.MediaGrid
import app.watchd.navigation.CompanyRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class CompanyViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: CompanyRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    val route = savedStateHandle.toRoute<CompanyRoute>()
    val kind: CompanyKind = runCatching { CompanyKind.valueOf(route.kind) }.getOrDefault(CompanyKind.TmdbCompany)

    /** Null while loading; if it can't load, just the name, so the page still works. */
    private val _profile = MutableStateFlow<CompanyProfile?>(null)
    val profile: StateFlow<CompanyProfile?> = _profile.asStateFlow()

    init {
        loadProfile()
    }

    fun loadProfile() {
        viewModelScope.launch {
            _profile.value = runCatching { repository.profile(kind, route.id) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrElse { _profile.value ?: fallbackProfile() }
        }
    }

    private fun fallbackProfile() = CompanyProfile(
        name = route.name,
        logoUrl = null,
        description = null,
        headquarters = null,
        country = null,
        homepage = null,
        parent = null,
        favourites = null,
        animationStudio = kind == CompanyKind.AniListStudio,
        sourceUrl = sourceUrl(kind, route.id),
    )

    /** A company makes movies and shows; a network only shows. */
    private val _type = MutableStateFlow(if (kind == CompanyKind.TmdbNetwork) MediaType.Tv else MediaType.Movie)
    val type: StateFlow<MediaType> = _type.asStateFlow()

    fun setType(type: MediaType) {
        _type.value = type
    }

    private val _tools = MutableStateFlow(WorksTools())

    /** The folded-away search and the sort order. */
    val tools: StateFlow<WorksTools> = _tools.asStateFlow()

    fun toggleSearch() = _tools.update { it.copy(searchOpen = !it.searchOpen, query = "") }

    fun setQuery(query: String) = _tools.update { it.copy(query = query) }

    fun setSort(sort: WorksSort) = _tools.update { it.copy(sort = sort) }

    /** What the lists load by: the sort, and the search once typing pauses. */
    @OptIn(FlowPreview::class)
    private val listing: Flow<Pair<WorksSort, String>> = _tools
        .map { it.sort to it.query.trim() }
        .distinctUntilChanged()
        .debounce { (_, query) -> if (query.isEmpty()) 0 else SEARCH_DEBOUNCE_MS }

    @OptIn(ExperimentalCoroutinesApi::class)
    val titles: Flow<PagingData<MediaItem>> = combine(_type, listing, ::Pair).flatMapLatest { (type, list) ->
        val (sort, query) = list
        Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false)) {
            WorksPagingSource({ "${it.type}-${it.tmdbId}" }, matcher(query) { it.title }) { page ->
                val adult = !settings.settings.first().hideAdult
                repository.tmdbWorks(route.id, type, kind == CompanyKind.TmdbNetwork, page, adult, sort)
            }
        }.flow
    }.cachedIn(viewModelScope)

    @OptIn(ExperimentalCoroutinesApi::class)
    val anime: Flow<PagingData<AnimeItem>> = listing.flatMapLatest { (sort, query) ->
        Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false)) {
            WorksPagingSource({ it.aniListId }, matcher(query) { it.title }) { page ->
                repository.studioWorks(route.id, page, !settings.settings.first().hideAdult, sort)
            }
        }.flow
    }.cachedIn(viewModelScope)

    private fun <T> matcher(query: String, title: (T) -> String): ((T) -> Boolean)? =
        query.takeIf { it.isNotEmpty() }?.let { q -> { item: T -> titleMatches(title(item), q) } }

    private companion object {
        const val PAGE_SIZE = 20
        const val SEARCH_DEBOUNCE_MS = 400L
    }
}

/** The search and sort state of a studio's or company's titles. */
data class WorksTools(
    val searchOpen: Boolean = false,
    val query: String = "",
    val sort: WorksSort = WorksSort.Newest,
)

/** Everything a studio, production company or network has made. */
@Composable
fun CompanyScreen(
    onBack: () -> Unit,
    onOpenTitle: (MediaItem) -> Unit,
    onOpenAnime: (AnimeItem) -> Unit,
    onOpenCompany: (Company) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CompanyViewModel = hiltViewModel(),
) {
    val scrollBehavior = rememberHeaderScrollBehavior()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val tools by viewModel.tools.collectAsStateWithLifecycle()
    val type by viewModel.type.collectAsStateWithLifecycle()
    val header: LazyGridScope.() -> Unit = {
        item(key = "profile", span = { GridItemSpan(maxLineSpan) }) {
            CompanyHeader(profile, viewModel.kind, onOpenCompany)
        }
        item(key = "tools", span = { GridItemSpan(maxLineSpan) }) {
            WorksToolbar(
                tools = tools,
                name = viewModel.route.name,
                onToggleSearch = viewModel::toggleSearch,
                onQuery = viewModel::setQuery,
                onSort = viewModel::setSort,
                // A company makes movies and shows; a network and a studio, one kind.
                typeToggle = if (viewModel.kind == CompanyKind.TmdbCompany) {
                    { TypeToggle(type, viewModel::setType) }
                } else {
                    null
                },
            )
        }
    }
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        topBar = { BrowseTopBar(viewModel.route.name, onBack, scrollBehavior) },
    ) { padding ->
        if (viewModel.kind == CompanyKind.AniListStudio) {
            StudioWorks(viewModel.anime.collectAsLazyPagingItems(), padding, header, onOpenAnime)
        } else {
            TmdbWorks(viewModel.titles.collectAsLazyPagingItems(), padding, header, onOpenTitle)
        }
    }
}

@Composable
private fun TmdbWorks(
    results: LazyPagingItems<MediaItem>,
    padding: PaddingValues,
    header: LazyGridScope.() -> Unit,
    onOpenTitle: (MediaItem) -> Unit,
) {
    Refreshable(results) {
        MediaGrid(results = results, padding = padding, onOpenTitle = onOpenTitle, header = header)
    }
}

/** "Titles", the search and sort icons, the search field when open, and the movies or shows toggle. */
@Composable
@Suppress("LongParameterList")
private fun WorksToolbar(
    tools: WorksTools,
    name: String,
    onToggleSearch: () -> Unit,
    onQuery: (String) -> Unit,
    onSort: (WorksSort) -> Unit,
    typeToggle: (@Composable () -> Unit)?,
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.works_heading),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            ListToolButtons(
                searchOpen = tools.searchOpen,
                onToggleSearch = onToggleSearch,
                sort = tools.sort,
                sorts = CompanySorts,
                onSort = onSort,
            )
        }
        ListSearchField(
            visible = tools.searchOpen,
            query = tools.query,
            onQueryChange = onQuery,
            hint = stringResource(R.string.list_search_hint, name),
        )
        if (typeToggle != null) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp)) { typeToggle() }
        }
    }
}

@Composable
private fun TypeToggle(type: MediaType, onType: (MediaType) -> Unit) {
    val types = listOf(MediaType.Movie, MediaType.Tv)
    PillToggle(
        options = listOf(stringResource(R.string.movies_type_movies), stringResource(R.string.movies_type_tv)),
        selectedIndex = types.indexOf(type),
        onSelect = { onType(types[it]) },
    )
}

@Composable
private fun StudioWorks(
    results: LazyPagingItems<AnimeItem>,
    padding: PaddingValues,
    header: LazyGridScope.() -> Unit,
    onOpen: (AnimeItem) -> Unit,
) {
    val now = remember { Instant.now() }
    Refreshable(results) {
        LazyVerticalGrid(
            columns = catalogCells(),
            contentPadding = PaddingValues(
                start = ScreenGutter - 4.dp,
                end = ScreenGutter - 4.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            header()
            animeResults(results, now, onOpen)
        }
    }
}

/** Pull down to load the list again. */
@Composable
internal fun <T : Any> Refreshable(results: LazyPagingItems<T>, content: @Composable () -> Unit) {
    WatchdPullToRefresh(
        isRefreshing = results.loadState.refresh is LoadState.Loading && results.itemCount > 0,
        onRefresh = results::refresh,
        modifier = Modifier.fillMaxSize(),
    ) { content() }
}
