package app.watchd.feature.anime

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import app.watchd.R
import app.watchd.core.common.Countdown
import app.watchd.core.common.Season
import app.watchd.core.data.anime.ANIME_GENRES
import app.watchd.core.data.anime.AnimeCountry
import app.watchd.core.data.anime.AnimeFormat
import app.watchd.core.data.anime.AnimeQuery
import app.watchd.core.data.anime.AnimeSort
import app.watchd.core.data.anime.AnimeSource
import app.watchd.core.data.anime.AnimeStatus
import app.watchd.core.data.anime.FilterTag
import app.watchd.core.data.anime.MangaShelf
import app.watchd.core.designsystem.component.ActiveFilter
import app.watchd.core.designsystem.component.ActiveFilters
import app.watchd.core.designsystem.component.AdvancedFilters
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.CatalogItem
import app.watchd.core.designsystem.component.ChoiceChip
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.FilterSection
import app.watchd.core.designsystem.component.FilterSheet
import app.watchd.core.designsystem.component.MatchToggle
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PosterSkeleton
import app.watchd.core.designsystem.component.RangeFilter
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SwitchLine
import app.watchd.core.designsystem.component.TriState
import app.watchd.core.designsystem.component.TriStateChip
import app.watchd.core.designsystem.component.TriStatePicker
import app.watchd.core.designsystem.component.animeCoverKey
import app.watchd.core.designsystem.component.catalogCells
import app.watchd.core.designsystem.component.compactCount
import app.watchd.core.designsystem.component.countRange
import app.watchd.core.designsystem.component.countdownLabel
import app.watchd.core.designsystem.component.minutesRange
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.component.sharedElementModifier
import app.watchd.core.designsystem.component.yearsRange
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.AnimeItem
import app.watchd.feature.credits.Refreshable
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.quickTarget
import java.time.Instant

private const val SKELETONS = 12
private const val APPEND_SKELETONS = 3
private const val YEARS_SHOWN = 12
private val MIN_SCORES = listOf(60, 70, 80, 90)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimeBrowseScreen(
    onBack: () -> Unit,
    onOpenAnime: (id: Long, title: String, coverUrl: String?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AnimeBrowseViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val hideAdult by viewModel.hideAdult.collectAsStateWithLifecycle(initialValue = true)
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val results = viewModel.results.collectAsLazyPagingItems()
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = rememberHeaderScrollBehavior()
    val now = Instant.now()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            val title = stringResource(
                viewModel.shelf?.title() ?: viewModel.mangaShelf?.title()
                    ?: if (viewModel.manga) R.string.manga_browse_title else R.string.anime_browse_title,
            )
            BrowseTopBar(
                title = title,
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                filterCount = query.activeCount,
                onOpenFilters = { sheetOpen = true },
                search = query.search,
                onSearchChange = viewModel::setSearch,
                // A shelf ("This season", "Trending now") keeps its name in the hint.
                searchHint = if (viewModel.shelf != null || viewModel.mangaShelf != null) {
                    stringResource(R.string.search_in, title)
                } else {
                    stringResource(if (viewModel.manga) R.string.manga_search_hint else R.string.anime_search_hint)
                },
                focusSearch = viewModel.focusSearch,
            )
        },
    ) { padding ->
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
                // No chip row above the results: the filter button's badge counts what's set, and
                // the sheet changes or resets it.
                animeResults(results, now) { onOpenAnime(it.aniListId, it.title, it.coverUrl) }
            }
        }
    }

    if (sheetOpen) {
        FilterSheet(
            title = stringResource(R.string.browse_filters),
            onDismiss = { sheetOpen = false },
            onReset = viewModel::clearFilters,
            resultsLabel = stringResource(R.string.browse_show_results),
        ) {
            AnimeFilterSections(query, viewModel, hideAdult, tags, viewModel.signedIn)
        }
    }
}

internal fun LazyGridScope.animeResults(
    results: LazyPagingItems<AnimeItem>,
    now: Instant,
    onOpen: (AnimeItem) -> Unit,
) {
    when (val refresh = results.loadState.refresh) {
        is LoadState.Loading -> if (results.itemCount == 0) items(SKELETONS) { PosterSkeleton() }
        is LoadState.Error -> if (results.itemCount == 0) {
            item(key = "error", span = {
                GridItemSpan(maxLineSpan)
            }) { ErrorState(refresh.error, results::retry) }
        }
        is LoadState.NotLoading -> if (results.itemCount == 0) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                MessageState(
                    title = stringResource(R.string.browse_empty_title),
                    body = stringResource(R.string.browse_empty_body),
                    icon = Symbols.SearchOff,
                )
            }
        }
    }
    items(results.itemCount, key = results.itemKey { it.aniListId }) { index ->
        results[index]?.let { AnimeCatalogItem(it, now, onOpen) }
    }
    if (results.loadState.append is LoadState.Loading) items(APPEND_SKELETONS) { PosterSkeleton() }
}

@Composable
private fun AnimeCatalogItem(item: AnimeItem, now: Instant, onOpen: (AnimeItem) -> Unit) {
    val airing = item.nextAiringAt
    val episode = item.nextEpisode
    CatalogItem(
        title = item.title,
        posterUrl = item.coverUrl,
        subtitle = item.studio ?: item.genres.firstOrNull(),
        detail = listOfNotNull(
            item.format?.let {
                formatLabel(it)
            },
            item.genres.take(3).joinToString(" · "),
        ).joinToString(" · "),
        rating = item.score?.let { "$it%" },
        onClick = { onOpen(item) },
        imageModifier = sharedElementModifier(animeCoverKey(item.aniListId)),
        onLongClick = LocalQuickActions.current.let { quick -> { quick(item.quickTarget()) } },
        badge = if (airing != null && episode != null) {
            {
                CountdownBadge(
                    stringResource(
                        R.string.anime_next_episode,
                        episode,
                        countdownLabel(Countdown.between(now, airing)),
                    ),
                )
            }
        } else {
            null
        },
    )
}

@Composable
private fun activeFilters(query: AnimeQuery, vm: AnimeFilterActions): List<ActiveFilter> = buildList {
    query.formats.forEach { add(ActiveFilter(stringResource(it.label())) { vm.toggleFormat(it) }) }
    query.status?.let { add(ActiveFilter(stringResource(it.label(query.manga))) { vm.setStatus(null) }) }
    query.season?.let { add(ActiveFilter(seasonName(it)) { vm.setSeason(null) }) }
    query.year?.let { add(ActiveFilter(it.toString()) { vm.setYear(null) }) }
    query.genres.forEach { add(ActiveFilter(it) { vm.removeGenre(it) }) }
    query.excludedGenres.forEach {
        add(ActiveFilter(stringResource(R.string.filter_genre_without, it)) { vm.removeGenre(it) })
    }
    query.minScore?.let {
        add(ActiveFilter(stringResource(R.string.filter_score_at_least, it)) { vm.setMinScore(null) })
    }
    query.country?.let { add(ActiveFilter(stringResource(it.label(query.manga))) { vm.setCountry(null) }) }
}

@Composable
@Suppress("LongMethod")
private fun AnimeFilterSections(
    query: AnimeQuery,
    vm: AnimeFilterActions,
    hideAdult: Boolean,
    tags: List<FilterTag>,
    signedIn: Boolean,
) {
    FilterSection(stringResource(R.string.filter_sort)) {
        AnimeSort.forMedium(query.manga).forEach { sort ->
            ChoiceChip(stringResource(sort.label()), query.sort == sort, { vm.setSort(sort) })
        }
    }
    FilterSection(stringResource(R.string.filter_format)) {
        AnimeFormat.forMedium(query.manga).forEach { format ->
            ChoiceChip(stringResource(format.label()), format in query.formats, { vm.toggleFormat(format) })
        }
    }
    FilterSection(stringResource(R.string.filter_status)) {
        ChoiceChip(stringResource(R.string.filter_any), query.status == null, { vm.setStatus(null) })
        AnimeStatus.entries.forEach { status ->
            ChoiceChip(stringResource(status.label(query.manga)), query.status == status, { vm.setStatus(status) })
        }
    }
    if (!query.manga) {
        FilterSection(stringResource(R.string.filter_season)) {
            ChoiceChip(stringResource(R.string.filter_any), query.season == null, { vm.setSeason(null) })
            Season.entries.forEach { season ->
                ChoiceChip(seasonName(season), query.season == season, { vm.setSeason(season) })
            }
        }
    }
    FilterSection(stringResource(R.string.filter_year)) {
        ChoiceChip(stringResource(R.string.filter_any), query.year == null, { vm.setYear(null) })
        for (year in vm.currentYear + 1 downTo vm.currentYear + 2 - YEARS_SHOWN) {
            ChoiceChip(year.toString(), query.year == year, { vm.setYear(year) })
        }
    }
    FilterSection(stringResource(R.string.filter_genres_tristate)) {
        ANIME_GENRES.filter { !hideAdult || it != "Ecchi" }.forEach { genre ->
            val state = when (genre) {
                in query.genres -> TriState.Included
                in query.excludedGenres -> TriState.Excluded
                else -> TriState.Off
            }
            TriStateChip(genre, state, { vm.toggleGenre(genre) })
        }
    }
    FilterSection(stringResource(R.string.filter_min_score)) {
        ChoiceChip(stringResource(R.string.filter_any), query.minScore == null, { vm.setMinScore(null) })
        MIN_SCORES.forEach { score ->
            ChoiceChip(stringResource(R.string.filter_score_at_least, score), query.minScore == score, {
                vm.setMinScore(score)
            })
        }
    }
    FilterSection(stringResource(R.string.filter_origin)) {
        ChoiceChip(stringResource(R.string.filter_any), query.country == null, { vm.setCountry(null) })
        AnimeCountry.entries.forEach { country ->
            ChoiceChip(stringResource(country.label(query.manga)), query.country == country, {
                vm.setCountry(country)
            })
        }
    }
    AdvancedFilters(
        count = query.advancedCount,
        summary = stringResource(if (query.manga) R.string.filter_advanced_manga else R.string.filter_advanced_anime),
    ) {
        AnimeAdvancedSections(query, vm, tags.filter { !hideAdult || !it.adult }, signedIn)
    }
}

@Composable
@Suppress("LongMethod")
private fun AnimeAdvancedSections(query: AnimeQuery, vm: AnimeFilterActions, tags: List<FilterTag>, signedIn: Boolean) {
    if (tags.isNotEmpty() || query.tags.isNotEmpty() || query.excludedTags.isNotEmpty()) {
        val names = (tags.map { it.name } + query.tags + query.excludedTags).distinct()
        TriStatePicker(
            title = stringResource(R.string.filter_tags_tristate),
            options = names,
            stateOf = { tag ->
                when (tag) {
                    in query.tags -> TriState.Included
                    in query.excludedTags -> TriState.Excluded
                    else -> TriState.Off
                }
            },
            onToggle = vm::toggleTag,
            searchHint = stringResource(R.string.filter_tags_search),
            groups = tags.groupBy({ it.group }, { it.name }),
        )
        if (query.tags.size > 1) MatchToggle(query.anyTag, vm::setAnyTag)
        if (query.tags.isNotEmpty()) {
            SwitchLine(
                stringResource(R.string.filter_strong_tags),
                stringResource(R.string.filter_strong_tags_summary),
                query.strongTags,
                vm::setStrongTags,
            )
        }
    }
    FilterSection(stringResource(R.string.filter_source)) {
        AnimeSource.entries.forEach { source ->
            ChoiceChip(stringResource(source.label()), source in query.sources, { vm.toggleSource(source) })
        }
    }
    RangeFilter(
        title = stringResource(if (query.manga) R.string.filter_chapters else R.string.filter_episodes),
        min = query.lengthMin,
        max = query.lengthMax,
        bounds = if (query.manga) 0..MAX_CHAPTERS else 0..MAX_EPISODES,
        step = if (query.manga) CHAPTER_STEP else 1,
        label = { min, max -> countRange(min, max) },
        onChange = vm::setLength,
    )
    if (!query.manga) {
        RangeFilter(
            title = stringResource(R.string.filter_episode_length),
            min = query.durationMin,
            max = query.durationMax,
            bounds = 0..MAX_DURATION,
            step = DURATION_STEP,
            label = { min, max -> minutesRange(min, max) },
            onChange = vm::setDuration,
        )
    }
    RangeFilter(
        title = stringResource(R.string.filter_years),
        min = query.yearFrom,
        max = query.yearTo,
        bounds = FIRST_YEAR..vm.currentYear + 1,
        step = 1,
        label = { from, to -> yearsRange(from, to) },
        onChange = vm::setYears,
    )
    FilterSection(stringResource(R.string.filter_min_popularity)) {
        ChoiceChip(stringResource(R.string.filter_any), query.minPopularity == null, { vm.setMinPopularity(null) })
        MIN_POPULARITY.forEach { value ->
            ChoiceChip(
                stringResource(R.string.popularity_at_least, compactCount(value)),
                query.minPopularity == value,
                { vm.setMinPopularity(value) },
            )
        }
    }
    if (signedIn) {
        SwitchLine(
            stringResource(R.string.filter_hide_on_list),
            stringResource(R.string.filter_hide_on_list_summary),
            query.hideOnList,
            vm::setHideOnList,
        )
    }
}

/** What the filter sheet can change; the view model implements it. */
internal interface AnimeFilterActions {
    val currentYear: Int
    fun setSort(sort: AnimeSort)
    fun toggleFormat(format: AnimeFormat)
    fun setStatus(status: AnimeStatus?)
    fun setSeason(season: Season?)
    fun setYear(year: Int?)
    fun toggleGenre(genre: String)
    fun removeGenre(genre: String)
    fun setMinScore(score: Int?)
    fun setCountry(country: AnimeCountry?)
    fun toggleTag(tag: String) = Unit
    fun setStrongTags(on: Boolean) = Unit
    fun setAnyTag(any: Boolean) = Unit
    fun toggleSource(source: AnimeSource) = Unit
    fun setLength(min: Int?, max: Int?) = Unit
    fun setDuration(min: Int?, max: Int?) = Unit
    fun setYears(from: Int?, to: Int?) = Unit
    fun setMinPopularity(value: Int?) = Unit
    fun setHideOnList(on: Boolean) = Unit
}

/** The filter sheet's sections with sample selections, for screenshot tests. */
@Composable
internal fun AnimeFilterPreview(modifier: Modifier = Modifier) {
    val query = AnimeQuery(
        sort = AnimeSort.Score,
        formats = setOf(AnimeFormat.Tv, AnimeFormat.Movie),
        status = AnimeStatus.Airing,
        genres = setOf("Action", "Fantasy"),
        excludedGenres = setOf("Horror"),
        minScore = 80,
        year = 2026,
        season = Season.FALL,
        tags = setOf("Time Skip", "Found Family"),
        anyTag = true,
        excludedTags = setOf("Isekai"),
        sources = setOf(AnimeSource.Manga),
        lengthMin = 12,
        lengthMax = 26,
        minPopularity = 10_000,
    )
    val actions = object : AnimeFilterActions {
        override val currentYear = 2026
        override fun setSort(sort: AnimeSort) = Unit
        override fun toggleFormat(format: AnimeFormat) = Unit
        override fun setStatus(status: AnimeStatus?) = Unit
        override fun setSeason(season: Season?) = Unit
        override fun setYear(year: Int?) = Unit
        override fun toggleGenre(genre: String) = Unit
        override fun removeGenre(genre: String) = Unit
        override fun setMinScore(score: Int?) = Unit
        override fun setCountry(country: AnimeCountry?) = Unit
    }
    androidx.compose.foundation.layout.Column(
        modifier.padding(horizontal = ScreenGutter, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        androidx.compose.material3.Text(
            stringResource(R.string.browse_filters),
            style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        )
        ActiveFilters(stringResource(query.sort.label()), activeFilters(query, actions), {}, {})
        AnimeFilterSections(query, actions, hideAdult = true, tags = PREVIEW_TAGS, signedIn = true)
    }
}

/** A results grid from a fixed list, for screenshot tests. */
@Composable
internal fun AnimeGridPreview(items: List<AnimeItem>, modifier: Modifier = Modifier) {
    LazyVerticalGrid(
        columns = catalogCells(),
        contentPadding = PaddingValues(ScreenGutter - 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        items(items.size, key = { items[it].aniListId }) { AnimeCatalogItem(items[it], Instant.EPOCH) {} }
    }
}

@StringRes
internal fun AnimeSort.label(): Int = when (this) {
    AnimeSort.Trending -> R.string.sort_trending
    AnimeSort.Popularity -> R.string.sort_popular
    AnimeSort.Score -> R.string.sort_top_rated
    AnimeSort.Favourites -> R.string.sort_favourites
    AnimeSort.Newest -> R.string.sort_newest
    AnimeSort.Oldest -> R.string.sort_oldest
    AnimeSort.Title -> R.string.sort_title
    AnimeSort.MostEpisodes -> R.string.sort_most_episodes
    AnimeSort.MostChapters -> R.string.sort_most_chapters
    AnimeSort.Longest -> R.string.sort_longest
    AnimeSort.RecentlyUpdated -> R.string.sort_recently_updated
    AnimeSort.RecentlyAdded -> R.string.sort_recently_added
}

@StringRes
private fun AnimeSource.label(): Int = when (this) {
    AnimeSource.Original -> R.string.source_original
    AnimeSource.Manga -> R.string.source_manga
    AnimeSource.LightNovel -> R.string.source_light_novel
    AnimeSource.WebNovel -> R.string.source_web_novel
    AnimeSource.Novel -> R.string.source_novel
    AnimeSource.VisualNovel -> R.string.source_visual_novel
    AnimeSource.VideoGame -> R.string.source_video_game
    AnimeSource.Anime -> R.string.source_anime
    AnimeSource.Comic -> R.string.source_comic
    AnimeSource.Doujinshi -> R.string.source_doujinshi
    AnimeSource.LiveAction -> R.string.source_live_action
    AnimeSource.PictureBook -> R.string.source_picture_book
    AnimeSource.MultimediaProject -> R.string.source_multimedia
    AnimeSource.Other -> R.string.source_other
}

private const val MAX_EPISODES = 100
private const val MAX_CHAPTERS = 500
private const val CHAPTER_STEP = 10
private const val MAX_DURATION = 120
private const val DURATION_STEP = 5
private const val FIRST_YEAR = 1960
private val MIN_POPULARITY = listOf(1_000, 10_000, 50_000, 100_000)

private val PREVIEW_TAGS = listOf(
    FilterTag("Time Skip", "Setting", adult = false),
    FilterTag("Isekai", "Fantasy", adult = false),
    FilterTag("Found Family", "Drama", adult = false),
    FilterTag("Heist", "Action", adult = false),
    FilterTag("Time Loop", "Sci-Fi", adult = false),
)

@StringRes
private fun AnimeFormat.label(): Int = when (this) {
    AnimeFormat.Tv -> R.string.format_tv
    AnimeFormat.TvShort -> R.string.format_tv_short
    AnimeFormat.Movie -> R.string.format_movie
    AnimeFormat.Ova -> R.string.format_ova
    AnimeFormat.Ona -> R.string.format_ona
    AnimeFormat.Special -> R.string.format_special
    AnimeFormat.Music -> R.string.format_music
    AnimeFormat.Manga -> R.string.format_manga
    AnimeFormat.Novel -> R.string.format_novel
    AnimeFormat.OneShot -> R.string.format_one_shot
}

@Composable
private fun formatLabel(aniList: String): String =
    AnimeFormat.entries.firstOrNull { it.aniList == aniList }?.let { stringResource(it.label()) } ?: aniList

@StringRes
private fun AnimeStatus.label(manga: Boolean): Int = when (this) {
    AnimeStatus.Airing -> if (manga) R.string.status_publishing else R.string.status_airing
    AnimeStatus.Finished -> R.string.status_finished
    AnimeStatus.Upcoming -> R.string.status_upcoming
    AnimeStatus.Hiatus -> R.string.status_hiatus
    AnimeStatus.Cancelled -> R.string.status_cancelled
}

@StringRes
private fun AnimeCountry.label(manga: Boolean): Int = when (this) {
    AnimeCountry.Japan -> if (manga) R.string.origin_manga else R.string.origin_japan
    AnimeCountry.China -> if (manga) R.string.origin_manhua else R.string.origin_china
    AnimeCountry.Korea -> if (manga) R.string.origin_manhwa else R.string.origin_korea
    AnimeCountry.Taiwan -> R.string.origin_taiwan
}

@StringRes
internal fun MangaShelf.title(): Int = when (this) {
    MangaShelf.Trending -> R.string.manga_shelf_trending
    MangaShelf.Publishing -> R.string.manga_shelf_publishing
    MangaShelf.AllTimePopular -> R.string.anime_shelf_all_time
    MangaShelf.TopRated -> R.string.anime_shelf_top_rated
    MangaShelf.Manhwa -> R.string.manga_shelf_manhwa
    MangaShelf.LightNovels -> R.string.manga_shelf_novels
}
