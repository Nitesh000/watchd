package app.watchd.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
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

/** A row prepared outside composition, so widgets render plain strings. */
internal data class AiringRow(val id: Long, val title: String, val detail: String, val link: DeepLink)

internal fun UpcomingEntity.toRow(context: Context, now: Instant, withDay: Boolean): AiringRow {
    val at = LocalTime.parse(firstAired) ?: now
    val time = if (withDay) {
        LocalTime.dayAndTime(at)
    } else {
        java.time.format.DateTimeFormatter.ofLocalizedTime(
            java.time.format.FormatStyle.SHORT,
        ).format(at.atZone(ZoneId.systemDefault()))
    }
    return AiringRow(
        id = episodeTraktId,
        title = showTitle,
        detail = "${episodeCode(season, number)} · $time · ${Countdown.between(now, at).format(context.resources)}",
        link = showTmdbId?.let { DeepLink.Title(MediaType.Tv, it, showTitle) } ?: DeepLink.Continue,
    )
}

@Composable
private fun AiringList(context: Context, header: String, rows: List<AiringRow>, empty: String) {
    WidgetSurface {
        Column {
            Text(
                header,
                style = TextStyle(color = GlanceTheme.colors.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp),
            )
            Spacer(GlanceModifier.height(6.dp))
            if (rows.isEmpty()) {
                WidgetMessage(empty)
            } else {
                LazyColumn {
                    items(rows, itemId = { it.id }) { row ->
                        Column(
                            GlanceModifier.fillMaxWidth().padding(vertical = 4.dp)
                                .clickable(actionStartActivity(DeepLink.intent(context, row.link))),
                        ) {
                            Text(
                                row.title,
                                maxLines = 1,
                                style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Medium),
                            )
                            Text(
                                row.detail,
                                maxLines = 1,
                                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Airings in the next seven days, with local date and time. */
class UpcomingWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = context.widgetGraph()
        val now = graph.clock().instant()
        val week = now.plus(Duration.ofDays(7))
        val rows = graph.progressDao().upcomingOnce(now.toString())
            .filter { (LocalTime.parse(it.firstAired) ?: now).isBefore(week) }
            .map { it.toRow(context, now, withDay = true) }
        provideContent {
            GlanceTheme {
                AiringList(
                    context,
                    context.getString(R.string.widget_upcoming),
                    rows,
                    context.getString(R.string.widget_nothing_upcoming),
                )
            }
        }
    }
}

/** Episodes and anime airing today, in the phone's time zone. */
class AiringTodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = context.widgetGraph()
        val zone = ZoneId.systemDefault()
        val now = graph.clock().instant()
        val today = now.atZone(zone).toLocalDate()
        val start = today.atStartOfDay(zone).toInstant()
        val rows = graph.progressDao().upcomingOnce(start.toString())
            .filter { LocalTime.parse(it.firstAired)?.atZone(zone)?.toLocalDate() == today }
            .map { it.toRow(context, now, withDay = false) }
        provideContent {
            GlanceTheme {
                AiringList(
                    context,
                    context.getString(R.string.widget_airing_today),
                    rows,
                    context.getString(R.string.widget_nothing_today),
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
