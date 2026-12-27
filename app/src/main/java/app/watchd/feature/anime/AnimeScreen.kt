package app.watchd.feature.anime

import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.common.Countdown
import app.watchd.core.common.Season
import app.watchd.core.data.anime.ANIME_GENRES
import app.watchd.core.data.anime.AnimeShelf
import app.watchd.core.data.anime.MangaShelf
import app.watchd.core.data.anime.TrendWindow
import app.watchd.core.designsystem.component.EditorialHeader
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.GenreTiles
import app.watchd.core.designsystem.component.GlassIconButton
import app.watchd.core.designsystem.component.HeroCarousel
import app.watchd.core.designsystem.component.HeroItem
import app.watchd.core.designsystem.component.LocalFloatingNavInset
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.RankedItem
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.ShelfHeader
import app.watchd.core.designsystem.component.animeCoverKey
import app.watchd.core.designsystem.component.countdownLabel
import app.watchd.core.designsystem.component.headerKey
import app.watchd.core.designsystem.component.sharedPoster
import app.watchd.core.designsystem.component.shelf
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.designsystem.icon.WatchdSymbols
import app.watchd.core.model.AnimeItem
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.QuickTarget
import app.watchd.feature.quick.quickTarget
import java.time.Instant
import kotlinx.coroutines.delay

private const val HERO_COUNT = 8
private const val TICK_MS = 60_000L

@Composable
fun AnimeScreen(
    onOpenAnime: (id: Long, title: String, coverUrl: String?) -> Unit,
    onOpenBrowse: (shelf: AnimeShelf?, genre: String?, search: Boolean) -> Unit,
    onOpenMangaBrowse: (shelf: MangaShelf?, genre: String?, search: Boolean) -> Unit,
    onOpenSchedule: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AnimeViewModel = hiltViewModel(),
    mangaViewModel: MangaViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val mangaState by mangaViewModel.state.collectAsStateWithLifecycle()
    val showManga by viewModel.showManga.collectAsStateWithLifecycle()
    var mangaSelected by rememberSaveable { mutableStateOf(false) }
    val manga = showManga && mangaSelected
    LaunchedEffect(manga) { if (manga) mangaViewModel.start() }
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(TICK_MS)
            now = Instant.now()
        }
    }
    // One list for both sides, like Movies & TV: the header and the toggle stay where they are, so the
    // toggle animates and only the shelves below it change.
    PullToReload(onRefresh = {
        if (manga) mangaViewModel.refresh() else viewModel.refresh()
    }, dataKey = if (manga) mangaState else state, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = LocalFloatingNavInset.current + 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                Crossfade(manga, animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(), label = "header") {
                    if (it) MangaHeader(onOpenMangaBrowse) else AnimeHeader(state, onOpenSchedule, onOpenBrowse)
                }
            }
            if (showManga) {
                item(key = "kind") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 4.dp)) {
                        PillToggle(
                            options = listOf(stringResource(R.string.tab_anime), stringResource(R.string.tab_manga)),
                            selectedIndex = if (manga) 1 else 0,
                            onSelect = { mangaSelected = it == 1 },
                            icons = listOf(WatchdSymbols.Tomoe, TagSymbols.MenuBook),
                        )
                    }
                }
            }
            if (manga) {
                mangaContent(mangaState, onOpenAnime, onOpenMangaBrowse, mangaViewModel::refresh)
            } else {
                animeContent(
                    state,
                    now,
                    onOpenAnime,
                    onOpenBrowse,
                    onOpenSchedule,
                    viewModel::setTopWindow,
                    viewModel::refresh,
                )
            }
        }
    }
}

/** The Anime tab's content, without the view model (also used by screenshot tests). */
@Composable
internal fun AnimeHome(
    state: AnimeHomeState,
    now: Instant,
    onOpenAnime: (id: Long, title: String, coverUrl: String?) -> Unit,
    onOpenBrowse: (shelf: AnimeShelf?, genre: String?, search: Boolean) -> Unit,
    onOpenSchedule: () -> Unit,
    onTopWindow: (TrendWindow) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = LocalFloatingNavInset.current + 24.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item(key = "header") { AnimeHeader(state, onOpenSchedule, onOpenBrowse) }
        animeContent(state, now, onOpenAnime, onOpenBrowse, onOpenSchedule, onTopWindow, onRetry)
    }
}

@Composable
private fun AnimeHeader(
    state: AnimeHomeState,
    onOpenSchedule: () -> Unit,
    onOpenBrowse: (shelf: AnimeShelf?, genre: String?, search: Boolean) -> Unit,
) {
    EditorialHeader(
        eyebrow = stringResource(
            R.string.anime_season_format,
            seasonName(state.season.season),
            state.season.year,
        ),
        title = stringResource(R.string.tab_anime),
    ) {
        GlassIconButton(
            Symbols.CalendarMonth,
            stringResource(R.string.anime_schedule),
            onClick = onOpenSchedule,
        )
        GlassIconButton(
            Symbols.Tune,
            stringResource(R.string.browse_filters),
            onClick = { onOpenBrowse(null, null, false) },
        )
        GlassIconButton(
            Symbols.Search,
            stringResource(R.string.anime_search_hint),
            onClick = { onOpenBrowse(null, null, true) },
        )
    }
}

/** Everything below the header and the Anime/Manga toggle. */
private fun LazyListScope.animeContent(
    state: AnimeHomeState,
    now: Instant,
    onOpenAnime: (id: Long, title: String, coverUrl: String?) -> Unit,
    onOpenBrowse: (shelf: AnimeShelf?, genre: String?, search: Boolean) -> Unit,
    onOpenSchedule: () -> Unit,
    onTopWindow: (TrendWindow) -> Unit,
    onRetry: () -> Unit,
) {
    val open: (AnimeItem) -> Unit = { onOpenAnime(it.aniListId, it.title, it.coverUrl) }
    val shelves = state.shelves
    if (state.allFailed) {
        item(key = "error") { ErrorState(null, onRetry, Modifier.padding(top = 48.dp)) }
        return
    }
    item(key = "hero-header") {
        ShelfHeader(
            title = stringResource(R.string.anime_shelf_trending),
            onSeeAll = { onOpenBrowse(AnimeShelf.TrendingNow, null, false) },
            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
        )
    }
    item(key = "hero") {
        val trending = shelves.getValue(AnimeShelf.TrendingNow)
        HeroCarousel(
            items = trending.items.take(HERO_COUNT).map { it.toHero(open) },
            loading = trending.loading,
        )
    }
    animeHighlights(state, now, open, onOpenAnime, onOpenSchedule, onTopWindow)
    shelf(
        key = "for-you",
        title = { stringResource(R.string.discover_for_you) },
        subtitle = { stringResource(R.string.discover_for_you_body) },
        items = state.recommended.items,
        loading = state.recommended.loading,
        itemKey = { "for-you-${it.aniListId}" },
    ) { _, item, itemModifier -> AnimeCard(item, now, open, itemModifier, origin = "for-you") }
    AnimeShelf.entries.filter { it != AnimeShelf.TrendingNow }.forEach { shelf ->
        val rail = shelves.getValue(shelf)
        shelf(
            key = shelf.name,
            title = { stringResource(shelf.title()) },
            items = rail.items,
            loading = rail.loading,
            itemKey = { "${shelf.name}-${it.aniListId}" },
            onSeeAll = { onOpenBrowse(shelf, null, false) },
        ) { _, item, itemModifier -> AnimeCard(item, now, open, itemModifier, origin = shelf.name) }
    }
    item(key = "genres-header") {
        ShelfHeader(stringResource(R.string.discover_genres), Modifier.padding(top = 24.dp, bottom = 10.dp))
    }
    item(key = "genres") {
        GenreTiles(ANIME_GENRES.map { genre -> genre to { onOpenBrowse(null, genre, false) } })
    }
}

/** Top 10 with its time window, and the episodes airing next. */
private fun LazyListScope.animeHighlights(
    state: AnimeHomeState,
    now: Instant,
    open: (AnimeItem) -> Unit,
    onOpenAnime: (id: Long, title: String, coverUrl: String?) -> Unit,
    onOpenSchedule: () -> Unit,
    onTopWindow: (TrendWindow) -> Unit,
) {
    shelf(
        key = "top",
        title = { stringResource(R.string.anime_top_10) },
        items = state.top.items,
        loading = state.top.loading,
        itemKey = { "top-${it.aniListId}" },
        trailing = {
            PillToggle(
                options = TrendWindow.entries.map { stringResource(it.label()) },
                selectedIndex = state.topWindow.ordinal,
                onSelect = { onTopWindow(TrendWindow.entries[it]) },
                segmentWidth = 64.dp,
            )
        },
    ) { index, item, _ ->
        RankedItem(rank = index + 1) { AnimeCard(item, now, open, it, origin = "top") }
    }
    shelf(
        key = "airing",
        title = { stringResource(R.string.anime_airing_next) },
        subtitle = { stringResource(R.string.anime_airing_next_body) },
        items = state.airingNext.items,
        loading = state.airingNext.loading,
        itemKey = { "airing-${it.scheduleId}" },
        onSeeAll = onOpenSchedule,
    ) { _, entry, itemModifier ->
        val shared = sharedPoster(animeCoverKey(entry.anime.id), "airing")
        PosterCard(
            title = entry.anime.title,
            posterUrl = entry.anime.coverUrl,
            subtitle = stringResource(R.string.anime_episode_short, entry.episode),
            onClick = { shared.click { onOpenAnime(entry.anime.id, entry.anime.title, entry.anime.coverUrl) } },
            onLongClick = LocalQuickActions.current.let { quick ->
                { quick(QuickTarget.Anime(entry.anime.id, entry.anime.title, entry.anime.coverUrl)) }
            },
            imageModifier = shared.modifier,
            badge = { CountdownBadge(countdownLabel(Countdown.between(now, entry.airingAt))) },
            modifier = itemModifier,
        )
    }
}

internal fun AnimeItem.toHero(open: (AnimeItem) -> Unit) = HeroItem(
    key = aniListId,
    title = title,
    imageUrl = bannerUrl ?: coverUrl,
    caption = listOfNotNull(studio, genres.take(2).joinToString(" · ").ifEmpty { null }).joinToString(" · "),
    rating = score?.let { "$it%" },
    onClick = { open(this) },
    sharedKey = headerKey("anime", aniListId),
)

/** An anime poster: studio underneath, AniList score, and a countdown when an episode is coming. */
@Composable
internal fun AnimeCard(
    item: AnimeItem,
    now: Instant,
    onOpen: (AnimeItem) -> Unit,
    modifier: Modifier = Modifier,
    origin: String = "",
) {
    val airing = item.nextAiringAt
    val episode = item.nextEpisode
    // Each rail passes its own origin: the same anime can sit in several rails at once.
    val shared = sharedPoster(animeCoverKey(item.aniListId), origin)
    PosterCard(
        title = item.title,
        posterUrl = item.coverUrl,
        subtitle = item.studio ?: item.genres.firstOrNull(),
        rating = item.score?.let { "$it%" },
        onClick = { shared.click { onOpen(item) } },
        onLongClick = LocalQuickActions.current.let { quick -> { quick(item.quickTarget()) } },
        imageModifier = shared.modifier,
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
        modifier = modifier,
    )
}

@Composable
internal fun CountdownBadge(text: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}

@StringRes
internal fun AnimeShelf.title(): Int = when (this) {
    AnimeShelf.TrendingNow -> R.string.anime_shelf_trending
    AnimeShelf.ThisSeason -> R.string.anime_this_season
    AnimeShelf.NextSeason -> R.string.anime_shelf_next_season
    AnimeShelf.Upcoming -> R.string.anime_shelf_upcoming
    AnimeShelf.AllTimePopular -> R.string.anime_shelf_all_time
    AnimeShelf.TopRated -> R.string.anime_shelf_top_rated
    AnimeShelf.TopMovies -> R.string.anime_shelf_top_movies
}

@StringRes
private fun TrendWindow.label(): Int = when (this) {
    TrendWindow.Today -> R.string.window_today
    TrendWindow.Week -> R.string.window_week
    TrendWindow.Month -> R.string.window_month
}

@Composable
internal fun seasonName(season: Season): String = stringResource(
    when (season) {
        Season.WINTER -> R.string.season_winter
        Season.SPRING -> R.string.season_spring
        Season.SUMMER -> R.string.season_summer
        Season.FALL -> R.string.season_fall
    },
)
