package app.watchd.feature.anime

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.common.AnimeSeason
import app.watchd.core.common.Countdown
import app.watchd.core.common.Season
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.PosterSkeleton
import app.watchd.core.designsystem.component.animeCoverKey
import app.watchd.core.designsystem.component.countdownLabel
import app.watchd.core.designsystem.component.sharedElementModifier
import app.watchd.core.designsystem.component.topLevelWindowInsets
import app.watchd.core.designsystem.component.transparentTopBarColors
import app.watchd.core.model.AnimeItem
import java.time.Instant
import kotlinx.coroutines.delay

private const val SKELETON_COUNT = 12
private const val TICK_MS = 60_000L

@Composable
fun AnimeScreen(
    onOpenAnime: (id: Long, title: String, coverUrl: String?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AnimeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(TICK_MS)
            now = Instant.now()
        }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = topLevelWindowInsets(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_anime)) },
                colors = transparentTopBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val contentPadding = PaddingValues(
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 16.dp,
        )
        when (state.view) {
            AnimeView.Seasonal -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = contentPadding.calculateTopPadding(),
                    bottom = contentPadding.calculateBottomPadding(),
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(span = {
                    GridItemSpan(maxLineSpan)
                }, key = "view-toggle") { ViewToggle(state.view, viewModel::setView) }
                item(span = { GridItemSpan(maxLineSpan) }, key = "season-header") {
                    SeasonHeader(state.season, state.isCurrentSeason, viewModel::previousSeason, viewModel::nextSeason)
                }
                when {
                    state.loading -> items(SKELETON_COUNT) { PosterSkeleton() }
                    state.error != null -> item(span = { GridItemSpan(maxLineSpan) }) {
                        ErrorState(state.error, viewModel::retry)
                    }
                    else -> items(state.items, key = { it.aniListId }) { item ->
                        AnimePoster(item, now) { onOpenAnime(item.aniListId, item.title, item.coverUrl) }
                    }
                }
            }
            AnimeView.Airing -> LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
                item(key = "view-toggle") {
                    Box(Modifier.padding(horizontal = 16.dp)) { ViewToggle(state.view, viewModel::setView) }
                }
                val error = state.airingError
                if (error != null && state.airing.isEmpty()) {
                    item(key = "airing-error") { ErrorState(error, viewModel::loadAiring) }
                } else {
                    airingList(state.airing, state.airingLoading, now) { entry ->
                        onOpenAnime(entry.anime.id, entry.anime.title, entry.anime.coverUrl)
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewToggle(selected: AnimeView, onSelect: (AnimeView) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        AnimeView.entries.forEachIndexed { index, view ->
            SegmentedButton(
                selected = view == selected,
                onClick = { onSelect(view) },
                shape = SegmentedButtonDefaults.itemShape(index, AnimeView.entries.size),
            ) {
                Text(
                    stringResource(
                        if (view ==
                            AnimeView.Seasonal
                        ) {
                            R.string.anime_view_seasonal
                        } else {
                            R.string.anime_view_airing
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun SeasonHeader(season: AnimeSeason, isCurrent: Boolean, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
    ) {
        FilledTonalIconButton(onClick = onPrevious) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.anime_previous_season),
            )
        }
        AnimatedContent(
            targetState = season,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "season",
        ) { s ->
            Text(
                text = if (isCurrent) {
                    stringResource(R.string.anime_this_season)
                } else {
                    stringResource(R.string.anime_season_format, seasonName(s.season), s.year)
                },
                style = MaterialTheme.typography.titleLarge,
            )
        }
        FilledTonalIconButton(onClick = onNext) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.anime_next_season),
            )
        }
    }
}

@Composable
private fun seasonName(season: Season): String = stringResource(
    when (season) {
        Season.WINTER -> R.string.season_winter
        Season.SPRING -> R.string.season_spring
        Season.SUMMER -> R.string.season_summer
        Season.FALL -> R.string.season_fall
    },
)

@Composable
private fun AnimePoster(item: AnimeItem, now: Instant, onClick: () -> Unit) {
    val airing = item.nextAiringAt
    val episode = item.nextEpisode
    PosterCard(
        title = item.title,
        posterUrl = item.coverUrl,
        subtitle = item.studio,
        onClick = onClick,
        imageModifier = sharedElementModifier(animeCoverKey(item.aniListId)),
        badge = if (airing != null && episode != null) {
            {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = stringResource(
                            R.string.anime_next_episode,
                            episode,
                            countdownLabel(Countdown.between(now, airing)),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
            }
        } else {
            null
        },
    )
}
