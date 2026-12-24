package app.watchd.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import coil3.compose.AsyncImage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

/*
 * The pieces both schedules share (the movies & TV calendar and the anime airing schedule), so
 * they look and behave the same: a strip of day pills, a day heading and one row per episode,
 * grouped per day into one rounded shape.
 */

/** Corners for item [index] of [count] in a grouped list: round outside, tight inside. */
fun groupedShape(index: Int, count: Int): Shape {
    val outer = 24.dp
    val inner = 6.dp
    return RoundedCornerShape(
        topStart = if (index == 0) outer else inner,
        topEnd = if (index == 0) outer else inner,
        bottomStart = if (index == count - 1) outer else inner,
        bottomEnd = if (index == count - 1) outer else inner,
    )
}

/**
 * Day pills for a schedule: weekday, date and how many episodes air. The selected day fills with
 * the theme's primary colour and its corners round further, on a spring.
 */
@Composable
fun DayStrip(
    days: List<LocalDate>,
    selected: LocalDate,
    counts: Map<LocalDate, Int>,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = currentLocale()
    val listState = rememberLazyListState()
    LaunchedEffect(selected) {
        val index = days.indexOf(selected)
        if (index >= 0) listState.animateScrollToItem((index - 2).coerceAtLeast(0))
    }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = ScreenGutter),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        items(days, key = { it.toEpochDay() }) { day ->
            val isSelected = day == selected
            val colors = MaterialTheme.colorScheme
            val container by animateColorAsState(
                if (isSelected) colors.primary else colors.surfaceContainerHigh,
                label = "dayContainer",
            )
            val corner by animateDpAsState(
                if (isSelected) 24.dp else 14.dp,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
                label = "dayCorner",
            )
            val content = if (isSelected) colors.onPrimary else colors.onSurface
            Surface(
                onClick = { onSelect(day) },
                selected = isSelected,
                shape = RoundedCornerShape(corner),
                color = container,
                contentColor = content,
                modifier = Modifier.width(DAY_PILL_WIDTH).height(68.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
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
                        counts[day]?.takeIf { it > 0 }?.toString().orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = content.copy(alpha = COUNT_ALPHA),
                    )
                }
            }
        }
    }
}

/** "Today", "Tomorrow" or the full date, in the theme's primary colour for today. */
@Composable
fun ScheduleDayHeader(date: LocalDate, today: LocalDate, modifier: Modifier = Modifier) {
    val label = when (date) {
        today -> stringResource(R.string.day_today)
        today.plusDays(1) -> stringResource(R.string.day_tomorrow)
        else -> date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(currentLocale()))
    }
    Text(
        label,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = if (date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(start = 4.dp, top = 12.dp, bottom = 6.dp),
    )
}

/**
 * One episode in a schedule: poster, title, episode line, and the air time with a status under it
 * ("in 3h", "Out"), highlighted in the theme's primary colour.
 */
@Composable
fun ScheduleRow(
    title: String,
    posterUrl: String?,
    episode: String,
    time: String,
    status: String?,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    posterModifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = shape, color = colors.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = colors.surfaceContainerHighest,
                modifier = posterModifier.width(48.dp).aspectRatio(POSTER_ASPECT_RATIO),
            ) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.clip(MaterialTheme.shapes.medium),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    episode,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 6.dp)) {
                Text(time, style = MaterialTheme.typography.titleSmall)
                if (status != null) {
                    Text(status, style = MaterialTheme.typography.labelSmall, color = colors.primary)
                }
            }
        }
    }
}

private val DAY_PILL_WIDTH = 52.dp
private const val COUNT_ALPHA = 0.7f
