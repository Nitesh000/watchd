package app.watchd.feature.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.icon.Symbols
import coil3.compose.AsyncImage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val SKELETON_ROWS = 6

/** The next two weeks of episodes for the shows you watch and the anime on your AniList. */
@Composable
fun CalendarScreen(
    onBack: () -> Unit,
    onOpenAiring: (Airing) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val days by viewModel.days.collectAsStateWithLifecycle()
    val scrollBehavior = rememberHeaderScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { BrowseTopBar(stringResource(R.string.calendar_title), onBack, scrollBehavior) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = ScreenGutter,
                end = ScreenGutter,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            val all = days
            when {
                all == null -> items(SKELETON_ROWS) {
                    SkeletonBox(Modifier.fillMaxWidth().height(80.dp), shape = MaterialTheme.shapes.large)
                }
                all.isEmpty() -> item(key = "empty") {
                    MessageState(
                        title = stringResource(R.string.calendar_empty),
                        body = stringResource(R.string.calendar_empty_body),
                        icon = Symbols.CalendarMonth,
                    )
                }
                else -> all.forEach { day ->
                    item(key = "day:${day.date}") { DayLabel(day.date) }
                    items(day.airings, key = { it.key }) { airing -> AiringRow(airing) { onOpenAiring(airing) } }
                }
            }
        }
    }
}

@Composable
private fun DayLabel(date: LocalDate) {
    val today = LocalDate.now(ZoneId.systemDefault())
    val label = when (date) {
        today -> stringResource(R.string.history_today)
        today.plusDays(1) -> stringResource(R.string.calendar_tomorrow)
        today.minusDays(1) -> stringResource(R.string.history_yesterday)
        else -> date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(currentLocale()))
    }
    Text(
        label,
        style = MaterialTheme.typography.titleMedium,
        color = if (date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 2.dp),
    )
}

@Composable
private fun AiringRow(airing: Airing, onClick: () -> Unit) {
    val aired = airing.airsAt.isBefore(Instant.now())
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                AsyncImage(
                    model = airing.posterUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 44.dp, height = 66.dp).clip(MaterialTheme.shapes.medium),
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    airing.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val number = if (airing.season != null) {
                    stringResource(R.string.history_episode, airing.season, airing.episode)
                } else {
                    stringResource(R.string.calendar_episode, airing.episode)
                }
                Text(
                    listOfNotNull(number, airing.episodeTitle).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 8.dp)) {
                Text(
                    airing.airsAt.atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(currentLocale())),
                    style = MaterialTheme.typography.labelLarge,
                )
                if (aired) {
                    Text(
                        stringResource(R.string.calendar_out),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
