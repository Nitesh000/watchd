package app.watchd.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.watchd.R
import app.watchd.core.common.Countdown
import app.watchd.core.common.LocalTime
import app.watchd.core.common.episodeCode
import app.watchd.core.data.stats.WatchStats
import app.watchd.core.designsystem.component.format
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.navigation.DeepLink
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first

private const val MINUTES_PER_HOUR = 60

/** A big "in 2 days" for the next airing among the shows you follow. */
class CountdownWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = context.widgetGraph()
        val now = graph.clock().instant()
        val next = graph.progressDao().upcomingOnce(now.toString()).firstOrNull()
        provideContent {
            GlanceTheme {
                WidgetSurface {
                    if (next == null) {
                        WidgetMessage(context.getString(R.string.widget_nothing_upcoming))
                    } else {
                        val at = LocalTime.parse(next.firstAired) ?: now
                        val link =
                            next.showTmdbId?.let { DeepLink.Title(MediaType.Tv, it, next.showTitle) }
                                ?: DeepLink.Continue
                        Column(
                            GlanceModifier.fillMaxSize().clickable(actionStartActivity(DeepLink.intent(context, link))),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                Countdown.between(now, at).format(context.resources),
                                style = TextStyle(
                                    color = GlanceTheme.colors.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 30.sp,
                                ),
                            )
                            Text(
                                next.showTitle,
                                maxLines = 1,
                                style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Medium),
                            )
                            Text(
                                "${episodeCode(next.season, next.number)} · ${LocalTime.dayAndTime(at)}",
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

/** Hours this month, titles this month and the current streak. */
class StatsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = context.widgetGraph()
        val zone = ZoneId.systemDefault()
        val summary = WatchStats.summary(
            graph.historyDao().all(),
            LocalDate.now(graph.clock().withZone(zone)),
            zone,
            months = 1,
            otherDays = graph.activityDays().aniList.first(),
        )
        val hours = (summary.thisMonthMinutes / MINUTES_PER_HOUR).toInt()
        val tiles = listOf(
            context.resources.getQuantityString(R.plurals.stats_hours, hours, hours) to
                context.getString(R.string.stats_this_month),
            summary.finishedThisMonth.toString() to context.getString(R.string.stats_finished_this_month),
            context.resources.getQuantityString(
                R.plurals.stats_days,
                summary.currentStreakDays,
                summary.currentStreakDays,
            ) to
                context.getString(R.string.stats_streak),
        )
        provideContent {
            GlanceTheme {
                WidgetSurface {
                    Row(
                        GlanceModifier.fillMaxSize().clickable(
                            actionStartActivity(DeepLink.intent(context, DeepLink.Continue)),
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        tiles.forEachIndexed { index, (value, label) ->
                            if (index > 0) Spacer(GlanceModifier.width(8.dp))
                            StatCell(value, label, GlanceModifier.defaultWeight())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: GlanceModifier = GlanceModifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            maxLines = 1,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 20.sp),
        )
        Text(label, maxLines = 2, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp))
    }
}

/** A rotating poster from the watchlist: tonight's pick. It changes every half hour. */
class PosterPickWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = context.widgetGraph()
        val list = graph.progressDao().watchlistOnce().filter { it.tmdbId != null }
        val slot = graph.clock().millis() / ROTATION.toMillis()
        val pick = list.takeIf { it.isNotEmpty() }?.let { it[(slot % it.size).toInt()] }
        val poster = pick?.let { context.widgetBitmap(TmdbApi.poster(it.posterPath, "w500"), POSTER_W, POSTER_H) }
        provideContent {
            GlanceTheme {
                if (pick == null) {
                    WidgetSurface { WidgetMessage(context.getString(R.string.widget_watchlist_empty)) }
                } else {
                    val type = if (pick.type == "movie") MediaType.Movie else MediaType.Tv
                    val link = DeepLink.Title(type, pick.tmdbId!!, pick.title)
                    Box(
                        GlanceModifier.fillMaxSize().cornerRadius(20.dp)
                            .clickable(actionStartActivity(DeepLink.intent(context, link))),
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        if (poster != null) {
                            Image(
                                ImageProvider(poster),
                                pick.title,
                                GlanceModifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        }
                        Column(GlanceModifier.fillMaxWidth().padding(10.dp)) {
                            Text(
                                context.getString(R.string.widget_tonight),
                                style = TextStyle(
                                    color = GlanceTheme.colors.primary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Spacer(GlanceModifier.height(2.dp))
                            Text(
                                pick.title,
                                maxLines = 2,
                                style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        }
    }

    private companion object {
        val ROTATION: Duration = Duration.ofMinutes(30)
        const val POSTER_W = 360
        const val POSTER_H = 540
    }
}

class CountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownWidget()
}

class StatsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StatsWidget()
}

class PosterPickWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PosterPickWidget()
}
