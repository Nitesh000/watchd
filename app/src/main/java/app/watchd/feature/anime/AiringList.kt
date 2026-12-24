package app.watchd.feature.anime

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.common.Countdown
import app.watchd.core.designsystem.component.ScheduleDayHeader
import app.watchd.core.designsystem.component.ScheduleRow
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.animeCoverKey
import app.watchd.core.designsystem.component.countdownLabel
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.groupedShape
import app.watchd.core.designsystem.component.sharedPoster
import app.watchd.core.model.AiringEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val SKELETON_ROWS = 8

/** One day of the airing schedule, in the same rows and grouping as the movies & TV calendar. */
internal fun LazyListScope.airingList(
    day: LocalDate,
    entries: List<AiringEntry>,
    loading: Boolean,
    now: Instant,
    onOpen: (AiringEntry) -> Unit,
) {
    val zone = ZoneId.systemDefault()
    item(key = "day-$day") { ScheduleDayHeader(day, LocalDate.now(zone), Modifier.padding(horizontal = ScreenGutter)) }
    if (loading && entries.isEmpty()) {
        items(SKELETON_ROWS) {
            SkeletonBox(
                Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 1.dp).height(80.dp),
                MaterialTheme.shapes.large,
            )
        }
        return
    }
    itemsIndexed(entries, key = { _, entry -> entry.scheduleId }) { index, entry ->
        AiringRow(entry, groupedShape(index, entries.size), now, zone, onOpen)
    }
}

@Composable
private fun AiringRow(entry: AiringEntry, shape: Shape, now: Instant, zone: ZoneId, onOpen: (AiringEntry) -> Unit) {
    val shared = sharedPoster(animeCoverKey(entry.anime.id), "schedule-${entry.scheduleId}")
    ScheduleRow(
        title = entry.anime.title,
        posterUrl = entry.anime.coverUrl,
        episode = stringResource(R.string.episode_number, entry.episode),
        time = entry.airingAt.atZone(zone)
            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(currentLocale())),
        status = if (entry.airingAt.isAfter(now)) {
            countdownLabel(Countdown.between(now, entry.airingAt))
        } else {
            stringResource(R.string.calendar_out)
        },
        shape = shape,
        onClick = { shared.click { onOpen(entry) } },
        posterModifier = shared.modifier,
        modifier = Modifier.padding(horizontal = ScreenGutter, vertical = 1.dp),
    )
}
