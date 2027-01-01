package app.watchd.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.stats.StatsSummary
import app.watchd.core.data.stats.YearInReview
import app.watchd.core.designsystem.component.BarChart
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.WatchdProgress
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.designsystem.icon.WatchdSymbols
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 1440
private const val SKELETON_TILES = 3
private const val CENTURY = 100

@Composable
fun StatsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPerson: (StatPerson) -> Unit = {},
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.stats_title)) },
                navigationIcon = {
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = onBack) {
                        Icon(
                            Symbols.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.syncing && state.hasHistory,
            onRefresh = { viewModel.refresh(full = true) },
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        ) {
            StatsBody(
                state = state,
                aniListSignedIn = viewModel.aniListSignedIn,
                actions = StatsActions(
                    onRetry = { viewModel.refresh(false) },
                    onSelectYear = viewModel::selectYear,
                    onOpenPerson = onOpenPerson,
                ),
                bottom = padding.calculateBottomPadding(),
            )
        }
    }
}

/** What the page can show: your Trakt watching, and your AniList anime and manga. */
internal enum class StatsSection { MoviesTv, Anime, Manga }

/** What the page's buttons do. */
internal class StatsActions(
    val onRetry: () -> Unit = {},
    val onSelectYear: (Int) -> Unit = {},
    val onOpenPerson: (StatPerson) -> Unit = {},
)

@Composable
internal fun StatsBody(
    state: StatsUiState,
    aniListSignedIn: Boolean,
    actions: StatsActions,
    modifier: Modifier = Modifier,
    bottom: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val aniList = state.aniList
    val sections = buildList {
        if (state.signedIn || !aniListSignedIn) add(StatsSection.MoviesTv)
        if (aniListSignedIn) add(StatsSection.Anime)
        if ((aniList?.manga?.count ?: 0) > 0) add(StatsSection.Manga)
    }
    var chosen by rememberSaveable { mutableStateOf(sections.first().name) }
    val section = sections.firstOrNull { it.name == chosen } ?: sections.first()
    val labels = sections.map {
        stringResource(
            when (it) {
                StatsSection.MoviesTv -> R.string.tab_movies_tv
                StatsSection.Anime -> R.string.tab_anime
                StatsSection.Manga -> R.string.stats_manga
            },
        )
    }
    LazyColumn(
        contentPadding = PaddingValues(bottom = bottom + 24.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        if (sections.size > 1) {
            item(key = "sections") {
                PillToggle(
                    options = labels,
                    selectedIndex = sections.indexOf(section),
                    onSelect = { chosen = sections[it].name },
                    icons = sections.map { it.icon },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        when (section) {
            StatsSection.MoviesTv -> traktSection(state, actions)
            StatsSection.Anime -> aniList?.anime?.takeIf { it.count > 0 }?.let { animeStats(it, actions.onOpenPerson) }
                ?: if (aniList == null) statsSkeleton() else emptyAniList()
            StatsSection.Manga -> aniList?.manga?.let { mangaStats(it, actions.onOpenPerson) }
        }
    }
}

private val StatsSection.icon
    get() = when (this) {
        StatsSection.MoviesTv -> WatchdSymbols.Television
        StatsSection.Anime -> WatchdSymbols.Tomoe
        StatsSection.Manga -> TagSymbols.MenuBook
    }

private fun LazyListScope.traktSection(state: StatsUiState, actions: StatsActions) {
    val summary = state.summary
    when {
        !state.signedIn -> item {
            MessageState(stringResource(R.string.stats_title), stringResource(R.string.stats_sign_in))
        }
        !state.hasHistory && state.syncing -> statsSkeleton()
        !state.hasHistory && state.error != null -> item {
            ErrorState(state.error, onRetry = actions.onRetry)
        }
        !state.hasHistory || summary == null -> item {
            MessageState(stringResource(R.string.stats_title), stringResource(R.string.stats_empty))
        }
        else -> statsContent(state, summary, actions.onSelectYear)
    }
}

private fun LazyListScope.emptyAniList() {
    item { MessageState(stringResource(R.string.stats_anilist), stringResource(R.string.stats_anilist_empty)) }
}

private fun LazyListScope.statsSkeleton() {
    item {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.stats_syncing), style = MaterialTheme.typography.bodyMedium)
            WatchdProgress(Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(SKELETON_TILES) { SkeletonBox(Modifier.weight(1f).height(84.dp), MaterialTheme.shapes.large) }
            }
            SkeletonBox(Modifier.fillMaxWidth().height(180.dp), MaterialTheme.shapes.large)
        }
    }
}

private fun LazyListScope.statsContent(state: StatsUiState, summary: StatsSummary, onSelectYear: (Int) -> Unit) {
    item(key = "hero") { TraktHero(state, summary) }
    item(key = "tiles") { Tiles(state, summary) }
    item(key = "over-time") { GroupTitle(stringResource(R.string.stats_group_over_time)) }
    item(key = "monthly") {
        StatsCard(stringResource(R.string.stats_monthly)) {
            BarChart(
                values = summary.monthly.map { it.minutes.toFloat() },
                labels = summary.monthly.map { it.month.month.getDisplayName(TextStyle.NARROW, currentLocale()) },
                valueLabels = summary.monthly.map { m ->
                    m.month.format(DateTimeFormatter.ofPattern("MMM yyyy", currentLocale())) + " · " + hours(m.minutes)
                },
            )
        }
    }
    if (summary.yearly.size > 1) {
        item(key = "yearly") {
            StatsCard(stringResource(R.string.stats_yearly)) {
                BarChart(
                    values = summary.yearly.map { it.minutes.toFloat() },
                    labels = summary.yearly.map { "'" + (it.year % CENTURY).toString().padStart(2, '0') },
                    valueLabels = summary.yearly.map { "${it.year} · ${hours(it.minutes)}" },
                )
            }
        }
    }
    state.ratings?.let { ratingsChart(it) }
    item(key = "review-header") { GroupTitle(stringResource(R.string.stats_year_in_review)) }
    item(key = "years") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(summary.years, key = { it }) { year ->
                FilterChip(selected = year == state.selectedYear, onClick = {
                    onSelectYear(year)
                }, label = { Text("$year") })
            }
        }
    }
    state.review?.let { review -> item(key = "review-${review.year}") { Review(review) } }
    item(key = "note") {
        Text(
            stringResource(R.string.stats_runtime_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun hours(minutes: Long): String {
    val h = (minutes / MINUTES_PER_HOUR).toInt()
    return pluralStringResource(R.plurals.stats_hours, h, h)
}

@Composable
private fun hoursGrouped(minutes: Long): String {
    val h = (minutes / MINUTES_PER_HOUR).toInt()
    return pluralStringResource(R.plurals.stats_hours, h, grouped(h))
}

@Composable
private fun TraktHero(state: StatsUiState, summary: StatsSummary) {
    val totals = state.traktTotals
    val minutes = totals?.let { it.movies.minutes + it.episodes.minutes } ?: summary.totalMinutes
    val days = (minutes / MINUTES_PER_DAY).toInt()
    StatHero(
        label = stringResource(R.string.stats_total),
        value = hoursGrouped(minutes),
        caption = if (days > 0) pluralStringResource(R.plurals.stats_days_caption, days, grouped(days)) else null,
    )
}

@Composable
private fun Tiles(state: StatsUiState, summary: StatsSummary) {
    val totals = state.traktTotals
    StatGrid(
        listOf(
            Stat(stringResource(R.string.stats_movies), grouped(totals?.movies?.watched ?: summary.movies)),
            Stat(stringResource(R.string.stats_episodes), grouped(totals?.episodes?.watched ?: summary.episodes)),
            Stat(stringResource(R.string.stats_this_month), hoursGrouped(summary.thisMonthMinutes)),
            Stat(stringResource(R.string.stats_finished_this_month), grouped(summary.finishedThisMonth)),
        ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Review(review: YearInReview) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StatGrid(
            listOf(
                Stat(stringResource(R.string.stats_total), hoursGrouped(review.minutes)),
                Stat(
                    stringResource(R.string.stats_busiest_month),
                    review.busiestMonth?.month?.month?.getDisplayName(TextStyle.FULL, currentLocale()) ?: "–",
                ),
                Stat(stringResource(R.string.stats_movies), grouped(review.movies)),
                Stat(stringResource(R.string.stats_shows), grouped(review.shows)),
                Stat(stringResource(R.string.stats_episodes), grouped(review.episodes)),
            ),
            inset = 0.dp,
        )
        if (review.topShows.isNotEmpty()) {
            Text(stringResource(R.string.stats_top_shows), style = MaterialTheme.typography.titleMedium)
            review.topShows.forEachIndexed { index, show ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        show.title,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        pluralStringResource(R.plurals.stats_episode_count, show.count, show.count),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (review.topGenres.isNotEmpty()) {
            Text(stringResource(R.string.stats_top_genres), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                review.topGenres.forEach { (genre, _) -> AssistChip(onClick = {}, label = { Text(genreName(genre)) }) }
            }
        }
        review.firstWatch?.let { first ->
            Text(stringResource(R.string.stats_first_watch), style = MaterialTheme.typography.titleMedium)
            Text(first.title, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** Trakt genre slugs ("science-fiction") as display names. */
internal fun genreName(slug: String): String = slug.split('-').joinToString(" ").replaceFirstChar { it.uppercase() }
