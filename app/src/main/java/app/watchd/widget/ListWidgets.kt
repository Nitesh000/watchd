package app.watchd.widget

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import app.watchd.R
import app.watchd.core.common.Countdown
import app.watchd.core.common.LocalTime
import app.watchd.core.common.episodeCode
import app.watchd.core.database.UpcomingEntity
import app.watchd.core.designsystem.component.format
import app.watchd.core.model.MediaType
import app.watchd.navigation.DeepLink
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle as DayStyle
import kotlinx.coroutines.flow.first

/** A row prepared outside composition, so widgets render plain strings. */
internal data class AiringRow(
    val id: Long,
    val title: String,
    val episode: String,
    /** The badge on the left: a weekday over a date, or just a time. */
    val badgeTop: String?,
    val badge: String,
    val countdown: String,
    val open: Intent,
)

internal fun UpcomingEntity.toRow(context: Context, now: Instant, withDay: Boolean): AiringRow {
    val zone = ZoneId.systemDefault()
    val at = (LocalTime.parse(firstAired) ?: now).atZone(zone)
    val locale = context.resources.configuration.locales[0]
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(at)
    val link = showTmdbId?.let { DeepLink.Title(MediaType.Tv, it, showTitle) } ?: DeepLink.Continue
    return AiringRow(
        id = episodeTraktId,
        title = showTitle,
        episode = if (withDay) "${episodeCode(season, number)} · $time" else episodeCode(season, number),
        badgeTop = if (withDay) at.dayOfWeek.getDisplayName(DayStyle.SHORT, locale).uppercase(locale) else null,
        badge = if (withDay) at.dayOfMonth.toString() else time,
        countdown = Countdown.between(now, at.toInstant()).format(context.resources),
        open = DeepLink.intent(context, link),
    )
}

/** A list of airings under a header, each a card with a date or time badge and a countdown. */
@Composable
internal fun AiringContent(
    @DrawableRes icon: Int,
    header: String,
    rows: List<AiringRow>,
    empty: String,
    openAll: Intent,
    scroll: Boolean = true,
) {
    val context = LocalContext.current
    WidgetSurface {
        Column {
            WidgetHeader(
                icon,
                header,
                if (rows.isEmpty()) {
                    null
                } else {
                    context.resources.getQuantityString(
                        R.plurals.widget_episodes_count,
                        rows.size,
                        rows.size,
                    )
                },
                action = {
                    WidgetButton(
                        R.drawable.ic_widget_calendar_month,
                        context.getString(R.string.widget_open_calendar),
                        actionStartActivity(openAll),
                    )
                },
            )
            Spacer(GlanceModifier.height(8.dp))
            if (rows.isEmpty()) {
                WidgetEmpty(R.drawable.ic_widget_today, empty)
            } else {
                val card = @Composable { row: AiringRow ->
                    Column {
                        WidgetCard(GlanceModifier.clickable(actionStartActivity(row.open))) { AiringLine(row) }
                        Spacer(GlanceModifier.height(6.dp))
                    }
                }
                if (scroll) {
                    // A scrolling list on the home screen, every airing in it.
                    LazyColumn { items(rows, itemId = { it.id }) { card(it) } }
                } else {
                    // Previews can't draw a launcher's scrolling list: as many as fit.
                    val fit = ((LocalSize.current.height.value - HEADER_HEIGHT) / ROW_HEIGHT).toInt().coerceAtLeast(1)
                    rows.take(fit).forEach { card(it) }
                }
            }
        }
    }
}

@Composable
private fun AiringLine(row: AiringRow) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            GlanceModifier.size(width = BADGE_WIDTH.dp, height = 44.dp)
                .rounded(BADGE_RADIUS, GlanceTheme.colors.tertiaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                row.badgeTop?.let {
                    Text(
                        it,
                        style = TextStyle(
                            color = GlanceTheme.colors.onTertiaryContainer,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
                Text(
                    row.badge,
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.onTertiaryContainer,
                        fontSize = if (row.badgeTop != null) 17.sp else 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }
        Spacer(GlanceModifier.width(10.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(
                row.title,
                maxLines = 1,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp),
            )
            Text(
                row.episode,
                maxLines = 1,
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
            )
        }
        Spacer(GlanceModifier.width(8.dp))
        Box(
            GlanceModifier.rounded(FULL, GlanceTheme.colors.primaryContainer)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                row.countdown,
                maxLines = 1,
                style = TextStyle(
                    color = GlanceTheme.colors.onPrimaryContainer,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                ),
            )
        }
    }
}

/** Airings in the next seven days, with local date and time. */
class UpcomingWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = context.widgetGraph()
        val settings = graph.settingsRepository().settings.first()
        val start = graph.clock().instant()
        val initial = graph.progressDao().upcomingOnce(start.toString())
        provideContent {
            val flow = remember { graph.progressDao().upcoming(start.toString()) }
            val items by flow.collectAsState(initial)
            val now = graph.clock().instant()
            val week = now.plus(Duration.ofDays(WEEK_DAYS))
            val rows = items
                .filter { (LocalTime.parse(it.firstAired) ?: now).let { at -> at.isAfter(now) && at.isBefore(week) } }
                .map { it.toRow(context, now, withDay = true) }
            WatchdWidgetTheme(rememberLook(settings)) {
                AiringContent(
                    R.drawable.ic_widget_calendar_month,
                    context.getString(R.string.widget_upcoming),
                    rows,
                    context.getString(R.string.widget_nothing_upcoming),
                    DeepLink.intent(context, DeepLink.Calendar),
                )
            }
        }
    }
}

/** Episodes and anime airing today, in the phone's time zone. */
class AiringTodayWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = context.widgetGraph()
        val settings = graph.settingsRepository().settings.first()
        val zone = ZoneId.systemDefault()
        val today = graph.clock().instant().atZone(zone).toLocalDate()
        val start = today.atStartOfDay(zone).toInstant().toString()
        val initial = graph.progressDao().upcomingOnce(start)
        provideContent {
            val flow = remember { graph.progressDao().upcoming(start) }
            val items by flow.collectAsState(initial)
            val now = graph.clock().instant()
            val rows = items
                .filter { LocalTime.parse(it.firstAired)?.atZone(zone)?.toLocalDate() == today }
                .map { it.toRow(context, now, withDay = false) }
            WatchdWidgetTheme(rememberLook(settings)) {
                AiringContent(
                    R.drawable.ic_widget_today,
                    context.getString(R.string.widget_airing_today),
                    rows,
                    context.getString(R.string.widget_nothing_today),
                    DeepLink.intent(context, DeepLink.Calendar),
                )
            }
        }
    }
}

class UpcomingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UpcomingWidget()
}

class AiringTodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AiringTodayWidget()
}

private const val WEEK_DAYS = 7L
private const val BADGE_WIDTH = 52
private const val HEADER_HEIGHT = 62f
private const val ROW_HEIGHT = 66f
