package app.watchd.feature.profile

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.stats.StatsSummary
import app.watchd.core.data.watchlist.WatchlistEntry
import app.watchd.core.designsystem.component.LocalDisplayPrefs
import app.watchd.core.designsystem.component.LocalFloatingNavInset
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.ShelfHeader
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.posterKey
import app.watchd.core.designsystem.component.sharedPoster
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.MediaItem
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.quickTarget
import app.watchd.feature.settings.AniListAccountViewModel
import app.watchd.feature.watchlist.watchlistRail
import java.text.NumberFormat
import kotlinx.coroutines.flow.distinctUntilChanged

private val POSTER_WIDTH = 116.dp
private const val MINUTES_PER_HOUR = 60
private const val HOURS_PER_DAY = 24
private const val DAYS_PER_MONTH = 30

@Composable
fun ProfileScreen(
    onOpenTitle: (MediaItem) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStats: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenLibrary: () -> Unit = {},
    onOpenList: (ProfileList) -> Unit = {},
    onOpenCommunity: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenWatchlist: () -> Unit = {},
    onOpenWatchlistEntry: (WatchlistEntry) -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel(),
    aniList: AniListAccountViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val aniListSession by aniList.session.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + LocalFloatingNavInset.current
    var choosing by rememberSaveable { mutableStateOf(false) }
    if (choosing && state.accounts.canChoose) {
        ChooseProfileSheet(
            accounts = state.accounts,
            onChoose = { identity ->
                viewModel.showOnProfile(identity)
                choosing = false
            },
            onDismiss = { choosing = false },
        )
    }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        PullToReload(
            onRefresh = viewModel::refresh,
            dataKey = state,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = bottom + 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                item(key = "header") {
                    ProfileHeader(state.accounts, onOpenSettings = onOpenSettings, onChoose = { choosing = true })
                }
                item(key = "actions") {
                    ProfileActions(
                        showStats = state.signedIn,
                        aniListConfigured = aniList.configured && LocalDisplayPrefs.current.anime,
                        aniListSignedIn = aniListSession != null,
                        onOpenStats = onOpenStats,
                        onOpenLibrary = onOpenLibrary,
                        onOpenCommunity = onOpenCommunity,
                        onOpenHistory = onOpenHistory,
                        onOpenCalendar = onOpenCalendar,
                        onConnectAniList = { aniList.signIn(context) },
                    )
                }
                // Your watchlist comes first: it's what you came back for.
                if (state.signedIn || aniListSession != null) {
                    watchlistRail(state.planned, POSTER_WIDTH, onOpenWatchlistEntry, onOpenWatchlist)
                }
                when {
                    !state.configured -> item(key = "unconfigured") {
                        MessageState(
                            title = stringResource(R.string.profile_sign_in_title),
                            body = stringResource(R.string.trakt_not_configured),
                            icon = Symbols.Person,
                        )
                    }
                    !state.signedIn -> item(key = "signin") {
                        MessageState(
                            title = stringResource(R.string.profile_sign_in_title),
                            body = stringResource(R.string.profile_sign_in_body),
                            icon = Symbols.Person,
                            actionLabel = stringResource(R.string.continue_sign_in_action),
                            onAction = { openCustomTab(context, viewModel.authorizeUrl()) },
                        )
                    }
                    else -> {
                        state.summary?.let { summary -> item(key = "stats") { StatTiles(summary) } }
                        val rows = ProfileRows(viewModel, onOpenTitle, onOpenList)
                        posterRow(ProfileList.Shows, state.showCount, state.shows, rows)
                        posterRow(ProfileList.Movies, state.movieCount, state.movies, rows)
                        if (state.shows.isEmpty() && state.movies.isEmpty() && state.planned.isEmpty()) {
                            item(key = "empty") {
                                Text(
                                    stringResource(R.string.profile_nothing_yet),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StatTiles(summary: StatsSummary) {
    val tiles = listOf(
        stringResource(R.string.profile_watch_time) to formatWatchTime(summary.totalMinutes),
        stringResource(R.string.profile_episodes) to formatCount(summary.episodes),
        stringResource(R.string.profile_movies) to formatCount(summary.movies),
        stringResource(R.string.profile_this_month) to formatWatchTime(summary.thisMonthMinutes),
    )
    val colors = MaterialTheme.colorScheme
    val tints = listOf(
        colors.primaryContainer to colors.onPrimaryContainer,
        colors.secondaryContainer to colors.onSecondaryContainer,
        colors.tertiaryContainer to colors.onTertiaryContainer,
    )
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(tiles, key = { _, tile -> tile.first }) { index, (label, value) ->
            val (container, content) = tints[index % tints.size]
            // Tiles size to their value so long watch times never get cut off.
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = container,
                contentColor = content,
                modifier = Modifier.widthIn(min = STAT_TILE_MIN_WIDTH),
            ) {
                Column(
                    Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = content.copy(alpha = LABEL_ALPHA),
                        softWrap = false,
                    )
                    Text(
                        value,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

private val STAT_TILE_MIN_WIDTH = 132.dp
private const val LABEL_ALPHA = 0.8f

@Composable
private fun formatWatchTime(minutes: Long): String {
    val totalHours = minutes / MINUTES_PER_HOUR
    val days = totalHours / HOURS_PER_DAY
    return when {
        days >= DAYS_PER_MONTH -> stringResource(
            R.string.profile_duration_months,
            days / DAYS_PER_MONTH,
            days % DAYS_PER_MONTH,
            totalHours % HOURS_PER_DAY,
        )
        days > 0 -> stringResource(R.string.profile_duration_days, days, totalHours % HOURS_PER_DAY)
        else -> stringResource(R.string.profile_duration_hours, totalHours, minutes % MINUTES_PER_HOUR)
    }
}

private class ProfileRows(
    val viewModel: ProfileViewModel,
    val onOpenTitle: (MediaItem) -> Unit,
    val onOpenList: (ProfileList) -> Unit,
)

private fun LazyListScope.posterRow(list: ProfileList, count: Int, titles: List<ProfileTitle>, rows: ProfileRows) {
    if (titles.isEmpty()) return
    item(key = list.name) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ShelfHeader(
                title = stringResource(list.title),
                subtitle = pluralStringResource(R.plurals.profile_row_count, count, formatCount(count)),
                onSeeAll = { rows.onOpenList(list) },
            )
            val listState = rememberLazyListState()
            // Look up posters for what's on screen, plus a few ahead.
            LaunchedEffect(listState, titles) {
                snapshotFlow { listState.firstVisibleItemIndex }
                    .distinctUntilChanged()
                    .collect { first -> rows.viewModel.loadPosters(titles.drop(first).take(PREFETCH)) }
            }
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(titles, key = { "${it.item.type}:${it.item.tmdbId}" }) { entry ->
                    val shared = sharedPoster(posterKey(entry.item.type.name, entry.item.tmdbId), list.name)
                    PosterCard(
                        title = entry.item.title,
                        posterUrl = entry.item.posterUrl,
                        onClick = { shared.click { rows.onOpenTitle(entry.item) } },
                        onLongClick = LocalQuickActions.current.let { quick -> { quick(entry.item.quickTarget()) } },
                        imageModifier = shared.modifier,
                        subtitle = if (entry.count > 0) {
                            pluralStringResource(R.plurals.profile_episodes_watched, entry.count, entry.count)
                        } else {
                            entry.item.year
                        },
                        modifier = Modifier.width(POSTER_WIDTH),
                    )
                }
            }
        }
    }
}

private const val PREFETCH = 8

@Composable
private fun formatCount(value: Int): String = NumberFormat.getIntegerInstance(currentLocale()).format(value)

private fun openCustomTab(context: Context, uri: Uri) {
    CustomTabsIntent.Builder().build().launchUrl(context, uri)
}
