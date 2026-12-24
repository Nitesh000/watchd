package app.watchd.feature.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.common.Countdown
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.ScheduleDayHeader
import app.watchd.core.designsystem.component.ScheduleRow
import app.watchd.core.designsystem.component.ScheduleTopBar
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SelectedDayDock
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.countdownLabel
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.groupedShape
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.icon.Symbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val SKELETON_ROWS = 6

/**
 * The next two weeks of episodes for the shows you watch and the anime on your AniList: a strip of
 * day pills above the picked day's episodes, the same layout as the anime airing schedule.
 */
@Composable
fun CalendarScreen(
    onBack: () -> Unit,
    onOpenAiring: (Airing) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val all by viewModel.days.collectAsStateWithLifecycle()
    val scrollBehavior = rememberHeaderScrollBehavior()
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val byDay = all.orEmpty().associate { it.date to it.airings }
    // Today onwards, plus the earlier days that still have something just out.
    val first = (byDay.keys.minOrNull() ?: today).coerceAtMost(today)
    val days = generateSequence(first) {
        it.plusDays(1)
    }.takeWhile { !it.isAfter(today.plusDays(STRIP_DAYS - 1)) }.toList()
    var selectedDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val selected = LocalDate.ofEpochDay(selectedDay)
    val airings = byDay[selected].orEmpty()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            ScheduleTopBar(
                stringResource(R.string.calendar_title),
                onBack,
                scrollBehavior,
                days,
                selected,
                byDay.mapValues { it.value.size },
                { selectedDay = it.toEpochDay() },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            PullToReload(
                onRefresh = viewModel::refresh,
                dataKey = all,
                modifier = Modifier.fillMaxSize(),
                indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = ScreenGutter,
                        end = ScreenGutter,
                        top = padding.calculateTopPadding(),
                        bottom = padding.calculateBottomPadding() + 32.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "day") { ScheduleDayHeader(selected, today) }
                    when {
                        all == null -> items(SKELETON_ROWS) {
                            SkeletonBox(Modifier.fillMaxWidth().height(80.dp), shape = MaterialTheme.shapes.large)
                        }
                        all.orEmpty().isEmpty() -> item(key = "empty") {
                            MessageState(
                                title = stringResource(R.string.calendar_empty),
                                body = stringResource(R.string.calendar_empty_body),
                                icon = Symbols.CalendarMonth,
                            )
                        }
                        airings.isEmpty() -> item(key = "none") {
                            MessageState(
                                title = stringResource(R.string.anime_schedule_empty_title),
                                body = stringResource(R.string.anime_schedule_empty_body),
                                icon = Symbols.CalendarMonth,
                            )
                        }
                        else -> itemsIndexed(airings, key = { _, airing -> airing.key }) { index, airing ->
                            AiringRow(airing, groupedShape(index, airings.size)) { onOpenAiring(airing) }
                        }
                    }
                }
            }
            SelectedDayDock(
                scrollBehavior,
                selected,
                airings.size,
                Modifier.align(Alignment.TopEnd).padding(top = padding.calculateTopPadding() + 8.dp, end = 16.dp),
            )
        }
    }
}

@Composable
private fun AiringRow(airing: Airing, shape: Shape, onClick: () -> Unit) {
    val now = Instant.now()
    val number = if (airing.season != null) {
        stringResource(R.string.history_episode, airing.season, airing.episode)
    } else {
        stringResource(R.string.calendar_episode, airing.episode)
    }
    ScheduleRow(
        title = airing.title,
        posterUrl = airing.posterUrl,
        episode = listOfNotNull(number, airing.episodeTitle).joinToString(" · "),
        time = airing.airsAt.atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(currentLocale())),
        status = if (airing.airsAt.isAfter(now)) {
            countdownLabel(Countdown.between(now, airing.airsAt))
        } else {
            stringResource(R.string.calendar_out)
        },
        shape = shape,
        onClick = onClick,
    )
}

private const val STRIP_DAYS = 14L
