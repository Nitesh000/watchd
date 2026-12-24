package app.watchd.feature.anime

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import java.time.Instant
import java.time.LocalDate
import java.time.format.TextStyle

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
            Column {
                BrowseTopBar(stringResource(R.string.anime_schedule), onBack, scrollBehavior)
                DayPicker(state.days, state.selected, state.byDay.mapValues { it.value.size }, viewModel::select)
            }
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom =
                padding.calculateBottomPadding() + 24.dp,
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.error != null && state.byDay.isEmpty() -> item { ErrorState(state.error, viewModel::load) }
                !state.loading && entries.isEmpty() -> item {
                    MessageState(
                        title = stringResource(R.string.anime_schedule_empty_title),
                        body = stringResource(R.string.anime_schedule_empty_body),
                    )
                }
                else -> airingList(entries, state.loading, Instant.now()) {
                    onOpenAnime(it.anime.id, it.anime.title, it.anime.coverUrl)
                }
            }
        }
    }
}

/** Seven equal day pills that fit the width: no sideways scrolling. */
@Composable
private fun DayPicker(
    days: List<LocalDate>,
    selected: LocalDate,
    counts: Map<LocalDate, Int>,
    onSelect: (LocalDate) -> Unit,
) {
    val locale = currentLocale()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = ScreenGutter - 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        days.forEach { day ->
            val isSelected = day == selected
            val container by animateColorAsState(
                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                label = "dayContainer",
            )
            val content = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            Surface(
                onClick = { onSelect(day) },
                selected = isSelected,
                shape = MaterialTheme.shapes.large,
                color = container,
                contentColor = content,
                modifier = Modifier.weight(1f).height(68.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        day.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        counts[day]?.toString().orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = content.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}
