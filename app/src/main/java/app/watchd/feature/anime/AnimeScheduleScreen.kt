package app.watchd.feature.anime

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.ScheduleTopBar
import app.watchd.core.designsystem.component.SelectedDayDock
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimeScheduleScreen(
    onBack: () -> Unit,
    onOpenAnime: (id: Long, title: String, coverUrl: String?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AnimeScheduleViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = rememberHeaderScrollBehavior()
    val entries = state.byDay[state.selected].orEmpty()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            ScheduleTopBar(
                stringResource(R.string.anime_schedule),
                onBack,
                scrollBehavior,
                state.days,
                state.selected,
                state.byDay.mapValues { it.value.size },
                viewModel::select,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            PullToReload(
                onRefresh = viewModel::refresh,
                dataKey = state,
                modifier = Modifier.fillMaxSize(),
                indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(
                        top = padding.calculateTopPadding(),
                        bottom =
                        padding.calculateBottomPadding() + 24.dp,
                    ),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        state.error != null && entries.isEmpty() -> item { ErrorState(state.error, viewModel::retry) }
                        !state.loading && entries.isEmpty() -> item {
                            MessageState(
                                title = stringResource(R.string.anime_schedule_empty_title),
                                body = stringResource(R.string.anime_schedule_empty_body),
                            )
                        }
                        else -> airingList(state.selected, entries, state.loading, Instant.now()) {
                            onOpenAnime(it.anime.id, it.anime.title, it.anime.coverUrl)
                        }
                    }
                }
            }
            SelectedDayDock(
                scrollBehavior,
                state.selected,
                entries.size,
                Modifier.align(Alignment.TopEnd).padding(top = padding.calculateTopPadding() + 8.dp, end = 16.dp),
            )
        }
    }
}
