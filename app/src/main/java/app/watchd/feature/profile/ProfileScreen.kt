package app.watchd.feature.profile

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.stats.StatsSummary
import app.watchd.core.designsystem.component.LocalFloatingNavInset
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.model.MediaItem
import app.watchd.feature.settings.AniListAccountViewModel
import coil3.compose.AsyncImage
import java.text.NumberFormat
import kotlinx.coroutines.flow.distinctUntilChanged

private val BANNER_HEIGHT = 196.dp
private val AVATAR_SIZE = 104.dp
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
    viewModel: ProfileViewModel = hiltViewModel(),
    aniList: AniListAccountViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val aniListSession by aniList.session.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + LocalFloatingNavInset.current

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(bottom = bottom + 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            item(key = "header") { ProfileHeader(state, onOpenSettings) }
            if (aniList.configured) {
                item(key = "anilist") {
                    val session = aniListSession
                    AniListCard(
                        name = session?.name,
                        avatarUrl = session?.avatarUrl,
                        signedIn = session != null,
                        onClick = { if (session != null) onOpenLibrary() else aniList.signIn(context) },
                    )
                }
            }
            when {
                !state.configured -> item(key = "unconfigured") {
                    MessageState(
                        title = stringResource(R.string.profile_sign_in_title),
                        body = stringResource(R.string.trakt_not_configured),
                        icon = Icons.Rounded.Person,
                    )
                }
                !state.signedIn -> item(key = "signin") {
                    MessageState(
                        title = stringResource(R.string.profile_sign_in_title),
                        body = stringResource(R.string.profile_sign_in_body),
                        icon = Icons.Rounded.Person,
                        actionLabel = stringResource(R.string.continue_sign_in_action),
                        onAction = { openCustomTab(context, viewModel.authorizeUrl()) },
                    )
                }
                else -> {
                    state.summary?.let { summary -> item(key = "stats") { StatTiles(summary) } }
                    item(key = "statsAction") {
                        FilledTonalButton(onClick = onOpenStats, modifier = Modifier.padding(horizontal = 20.dp)) {
                            Icon(Icons.Rounded.BarChart, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.profile_stats_action))
                        }
                    }
                    posterRow("shows", R.string.profile_shows_row, state.showCount, state.shows, viewModel, onOpenTitle)
                    posterRow(
                        "movies",
                        R.string.profile_movies_row,
                        state.movieCount,
                        state.movies,
                        viewModel,
                        onOpenTitle,
                    )
                    posterRow(
                        "watchlist",
                        R.string.profile_watchlist_row,
                        state.watchlist.size,
                        state.watchlist,
                        viewModel,
                        onOpenTitle,
                    )
                    if (state.shows.isEmpty() && state.movies.isEmpty() && state.watchlist.isEmpty()) {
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

@Composable
private fun ProfileHeader(state: ProfileUiState, onOpenSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth()) {
        // Gradient banner: ember into plum, fading into the background.
        Box(
            Modifier
                .fillMaxWidth()
                .height(BANNER_HEIGHT)
                .background(
                    Brush.linearGradient(
                        listOf(
                            colors.primary.copy(alpha = 0.85f),
                            colors.tertiary.copy(alpha = 0.55f),
                            colors.secondary.copy(alpha = 0.45f),
                        ),
                    ),
                )
                .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to colors.background)),
        )
        IconButton(
            onClick = onOpenSettings,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.35f),
                contentColor = Color.White,
            ),
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp),
        ) {
            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.tab_settings))
        }
        Column(Modifier.padding(top = BANNER_HEIGHT - AVATAR_SIZE / 2).padding(horizontal = 20.dp)) {
            Surface(
                shape = CircleShape,
                color = colors.surfaceContainerHigh,
                border = BorderStroke(4.dp, colors.background),
                modifier = Modifier.size(AVATAR_SIZE),
            ) {
                if (state.avatarUrl != null) {
                    AsyncImage(
                        model = state.avatarUrl,
                        contentDescription = stringResource(R.string.profile_avatar),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(48.dp))
                    }
                }
            }
            val name = state.displayName ?: state.username
            if (name != null) {
                Text(
                    name,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            state.username?.let {
                Text("@$it", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StatTiles(summary: StatsSummary) {
    val tiles = listOf(
        stringResource(R.string.profile_watch_time) to formatWatchTime(summary.totalMinutes),
        stringResource(R.string.profile_episodes) to formatCount(summary.episodes),
        stringResource(R.string.profile_movies) to formatCount(summary.movies),
        stringResource(R.string.profile_streak) to
            pluralStringResource(R.plurals.profile_streak_days, summary.currentStreakDays, summary.currentStreakDays),
        stringResource(R.string.profile_this_month) to formatWatchTime(summary.thisMonthMinutes),
    )
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(tiles, key = { it.first }) { (label, value) ->
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.width(168.dp),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        label.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        value,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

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

private fun LazyListScope.posterRow(
    key: String,
    title: Int,
    count: Int,
    titles: List<ProfileTitle>,
    viewModel: ProfileViewModel,
    onOpenTitle: (MediaItem) -> Unit,
) {
    if (titles.isEmpty()) return
    item(key = key) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    formatCount(count),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val listState = rememberLazyListState()
            // Look up posters for what's on screen, plus a few ahead.
            LaunchedEffect(listState, titles) {
                snapshotFlow { listState.firstVisibleItemIndex }
                    .distinctUntilChanged()
                    .collect { first -> viewModel.loadPosters(titles.drop(first).take(PREFETCH)) }
            }
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(titles, key = { "${it.item.type}:${it.item.tmdbId}" }) { entry ->
                    PosterCard(
                        title = entry.item.title,
                        posterUrl = entry.item.posterUrl,
                        onClick = { onOpenTitle(entry.item) },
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

/** Opens the AniList lists, or starts AniList sign-in when signed out. */
@Composable
private fun AniListCard(name: String?, avatarUrl: String?, signedIn: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = Color.Transparent,
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
    ) {
        Row(
            Modifier
                .background(
                    Brush.linearGradient(listOf(ANILIST_BLUE.copy(alpha = 0.55f), ANILIST_BLUE.copy(alpha = 0.12f))),
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp),
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(
                    stringResource(if (signedIn) R.string.profile_anilist_lists else R.string.anilist_account),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    when {
                        !signedIn -> stringResource(R.string.anilist_account_summary)
                        name != null -> stringResource(R.string.settings_signed_in_as, name)
                        else -> stringResource(R.string.profile_anilist_lists_summary)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
        }
    }
}

/** AniList's brand blue, as a tint for its card. */
private val ANILIST_BLUE = Color(0xFF02A9FF)
