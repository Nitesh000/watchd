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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.icon.Symbols
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private const val MINUTES_PER_HOUR = 60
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
            LazyColumn(
                contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 24.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                val summary = state.summary
                when {
                    !state.signedIn && viewModel.aniListSignedIn -> Unit
                    !state.signedIn -> item {
                        MessageState(stringResource(R.string.stats_title), stringResource(R.string.stats_sign_in))
                    }
                    !state.hasHistory && state.syncing -> statsSkeleton()
                    !state.hasHistory && state.error != null -> item {
                        ErrorState(state.error, onRetry = { viewModel.refresh(false) })
                    }
                    !state.hasHistory || summary == null -> item {
                        MessageState(stringResource(R.string.stats_title), stringResource(R.string.stats_empty))
                    }
                    else -> statsContent(state, summary, viewModel::selectYear)
                }
                val aniList = state.aniList
                when {
                    aniList != null -> aniListStats(aniList.anime, aniList.manga, onOpenPerson)
                    viewModel.aniListSignedIn -> statsSkeleton()
                }
            }
        }
    }
}

private fun LazyListScope.statsSkeleton() {
    item {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.stats_syncing), style = MaterialTheme.typography.bodyMedium)
            LinearWavyProgressIndicator(Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(SKELETON_TILES) { SkeletonBox(Modifier.weight(1f).height(84.dp), MaterialTheme.shapes.large) }
            }
            SkeletonBox(Modifier.fillMaxWidth().height(180.dp), MaterialTheme.shapes.large)
        }
    }
}

private fun LazyListScope.statsContent(state: StatsUiState, summary: StatsSummary, onSelectYear: (Int) -> Unit) {
    item(key = "tiles") { Tiles(state, summary) }
    item(key = "monthly") {
        ChartCard(stringResource(R.string.stats_monthly)) {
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
            ChartCard(stringResource(R.string.stats_yearly)) {
                BarChart(
                    values = summary.yearly.map { it.minutes.toFloat() },
                    labels = summary.yearly.map { "'" + (it.year % CENTURY).toString().padStart(2, '0') },
                    valueLabels = summary.yearly.map { "${it.year} · ${hours(it.minutes)}" },
                )
            }
        }
    }
    state.ratings?.let { ratingsChart(it) }
    item(key = "review-header") {
        Text(
            stringResource(R.string.stats_year_in_review),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
        )
    }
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
private fun Tiles(state: StatsUiState, summary: StatsSummary) {
    val totals = state.traktTotals
    val totalMinutes = totals?.let { it.movies.minutes + it.episodes.minutes } ?: summary.totalMinutes
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(stringResource(R.string.stats_total), hours(totalMinutes), Modifier.weight(1f))
            StatTile(
                stringResource(R.string.stats_movies),
                "${totals?.movies?.watched ?: summary.movies}",
                Modifier.weight(1f),
            )
            StatTile(
                stringResource(R.string.stats_episodes),
                "${totals?.episodes?.watched ?: summary.episodes}",
                Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(stringResource(R.string.stats_this_month), hours(summary.thisMonthMinutes), Modifier.weight(1f))
            StatTile(
                stringResource(R.string.stats_finished_this_month),
                "${summary.finishedThisMonth}",
                Modifier.weight(1f),
            )
            StatTile(
                stringResource(R.string.stats_streak),
                pluralStringResource(R.plurals.stats_days, summary.currentStreakDays, summary.currentStreakDays),
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun ChartCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Review(review: YearInReview) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(stringResource(R.string.stats_total), hours(review.minutes), Modifier.weight(1f))
            StatTile(stringResource(R.string.stats_movies), "${review.movies}", Modifier.weight(1f))
            StatTile(stringResource(R.string.stats_shows), "${review.shows}", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                stringResource(R.string.stats_busiest_month),
                review.busiestMonth?.month?.month?.getDisplayName(TextStyle.FULL, currentLocale()) ?: "–",
                Modifier.weight(1f),
            )
            StatTile(
                stringResource(R.string.stats_longest_streak),
                pluralStringResource(R.plurals.stats_days, review.longestStreakDays, review.longestStreakDays),
                Modifier.weight(1f),
            )
        }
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
