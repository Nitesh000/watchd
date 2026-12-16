package app.watchd.feature.movies

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.PosterSkeleton
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType

private const val SKELETON_COUNT = 12

@Composable
fun MoviesTvScreen(modifier: Modifier = Modifier, viewModel: MoviesTvViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.tab_movies_tv)) }, scrollBehavior = scrollBehavior)
        },
    ) { padding ->
        when (val s = state) {
            MoviesTvUiState.NotConfigured -> MessageState(
                title = stringResource(R.string.tmdb_not_configured_title),
                body = stringResource(R.string.tmdb_not_configured_body),
                icon = Icons.Rounded.Key,
                modifier = Modifier.fillMaxSize(),
            )
            is MoviesTvUiState.Error -> ErrorState(s.message, viewModel::load)
            MoviesTvUiState.Loading -> PosterGrid(padding) {
                items(SKELETON_COUNT) { PosterSkeleton() }
            }
            is MoviesTvUiState.Success -> PosterGrid(padding) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(R.string.movies_trending), style = MaterialTheme.typography.titleMedium)
                }
                items(s.trending, key = { "${it.type}-${it.tmdbId}" }) { item -> MediaPoster(item) }
            }
        }
    }
}

@Composable
private fun PosterGrid(
    padding: PaddingValues,
    content: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 112.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 16.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
        content = content,
    )
}

@Composable
private fun MediaPoster(item: MediaItem) {
    val type = stringResource(if (item.type == MediaType.Movie) R.string.media_movie else R.string.media_tv)
    PosterCard(
        title = item.title,
        posterUrl = item.posterUrl,
        subtitle = listOfNotNull(item.year, type).joinToString(" · "),
        onClick = { /* Title pages arrive in the next milestone. */ },
    )
}
