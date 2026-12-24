package app.watchd.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.watchd.R
import app.watchd.core.common.Countdown
import app.watchd.core.common.LocalTime
import app.watchd.core.common.episodeCode
import app.watchd.core.data.stats.WatchStats
import app.watchd.core.database.UpcomingEntity
import app.watchd.core.designsystem.component.format
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.navigation.DeepLink
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first

private const val MINUTES_PER_HOUR = 60

/** One upcoming airing for the countdown. */
internal data class CountdownItem(
    val title: String,
    val countdown: String,
    val detail: String,
    val posterUrl: String?,
    val open: Intent,
)

internal fun UpcomingEntity.toCountdown(context: Context, now: Instant, poster: String?): CountdownItem {
    val at = LocalTime.parse(firstAired) ?: now
    val link = showTmdbId?.let { DeepLink.Title(MediaType.Tv, it, showTitle) } ?: DeepLink.Continue
    return CountdownItem(
        title = showTitle,
        countdown = Countdown.between(now, at).format(context.resources),
        detail = "${episodeCode(season, number)} · ${LocalTime.dayAndTime(at)}",
        posterUrl = poster,
        open = DeepLink.intent(context, link),
    )
}

/** A big "in 2 days" for your next airings; the arrow steps to the one after. */
class CountdownWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Responsive(setOf(SQUARE, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = context.widgetGraph()
        val settings = graph.settingsRepository().settings.first()
        val start = graph.clock().instant().toString()
        val initial = graph.progressDao().upcomingOnce(start)
        provideContent {
            val flow = remember { graph.progressDao().upcoming(start) }
            val upcoming by flow.collectAsState(initial)
            val now = graph.clock().instant()
            val next = upcoming.filter { (LocalTime.parse(it.firstAired) ?: now).isAfter(now) }.take(CAROUSEL)
            val offset = currentState<Preferences>()[StepWidgetAction.OFFSET] ?: 0
            val pick = next.getOrNull(if (next.isEmpty()) 0 else offset % next.size)
            val posterUrl = posterUrlFor(pick?.showTmdbId)
            val poster = rememberPosters(listOf(posterUrl))[posterUrl]
            WatchdWidgetTheme(rememberLook(settings)) {
                CountdownContent(
                    item = pick?.toCountdown(context, now, posterUrl),
                    position = if (next.size > 1) (offset % next.size) + 1 to next.size else null,
                    poster = poster,
                )
            }
        }
    }

    internal companion object {
        val SQUARE = DpSize(150.dp, 150.dp)
        val WIDE = DpSize(260.dp, 150.dp)
        const val CAROUSEL = 6
    }
}

/** Upcoming rows don't carry a poster, so it comes from the Up next cache when the show is there. */
@Composable
private fun posterUrlFor(showTmdbId: Long?): String? {
    val context = LocalContext.current
    val path by produceState<String?>(null, showTmdbId) {
        value = showTmdbId?.let { context.widgetGraph().progressDao().cachedShowPoster(it) }
    }
    return TmdbApi.poster(path)
}

@Composable
internal fun CountdownContent(item: CountdownItem?, position: Pair<Int, Int>?, poster: Bitmap?) {
    val context = LocalContext.current
    if (item == null) {
        WidgetSurface {
            WidgetEmpty(R.drawable.ic_widget_hourglass_top, context.getString(R.string.widget_nothing_upcoming))
        }
        return
    }
    val wide = LocalSize.current.width >= CountdownWidget.WIDE.width
    // The whole widget is the accent colour: one number, read at a glance.
    Box(
        GlanceModifier.fillMaxSize().appWidgetBackground().rounded(WIDGET_RADIUS, GlanceTheme.colors.primaryContainer)
            .clickable(actionStartActivity(item.open))
            .padding(14.dp),
    ) {
        Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            if (wide) {
                Poster(poster, width = 64)
                Spacer(GlanceModifier.width(14.dp))
            }
            Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        ImageProvider(R.drawable.ic_widget_hourglass_top),
                        contentDescription = null,
                        modifier = GlanceModifier.size(16.dp),
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer),
                    )
                    Spacer(GlanceModifier.width(4.dp))
                    Text(
                        position?.let { (at, of) -> context.getString(R.string.widget_next_of, at, of) }
                            ?: context.getString(R.string.widget_next_airing),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 11.sp),
                    )
                    if (position != null) {
                        WidgetButton(
                            R.drawable.ic_widget_arrow_forward,
                            context.getString(R.string.widget_next),
                            actionRunCallback<StepWidgetAction>(
                                actionParametersOf(StepWidgetAction.WIDGET to StepWidgetAction.COUNTDOWN),
                            ),
                            filled = true,
                            size = 36,
                        )
                    }
                }
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    item.countdown,
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                    ),
                )
                Text(
                    item.title,
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimaryContainer,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                    ),
                )
                Text(
                    item.detail,
                    maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 12.sp),
                )
            }
        }
    }
}

/** One stat tile: a value, what it counts and its accent. */
internal data class StatTile(@DrawableRes val icon: Int, val value: String, val label: String, val tone: Int)

/** Hours this month, titles finished and the current streak, each in its own colour. */
class StatsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = context.widgetGraph()
        val settings = graph.settingsRepository().settings.first()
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
            StatTile(
                R.drawable.ic_widget_schedule,
                hours.toString(),
                context.resources.getQuantityString(R.plurals.widget_hours, hours),
                0,
            ),
            StatTile(
                R.drawable.ic_widget_task_alt,
                summary.finishedThisMonth.toString(),
                context.getString(R.string.widget_finished),
                1,
            ),
            StatTile(
                R.drawable.ic_widget_local_fire_department,
                summary.currentStreakDays.toString(),
                context.resources.getQuantityString(R.plurals.widget_streak_days, summary.currentStreakDays),
                2,
            ),
        )
        provideContent {
            WatchdWidgetTheme(rememberLook(settings)) { StatsContent(tiles, DeepLink.intent(context, DeepLink.Stats)) }
        }
    }
}

@Composable
internal fun StatsContent(tiles: List<StatTile>, open: Intent) {
    val context = LocalContext.current
    val tall = LocalSize.current.height >= STATS_HEADER_MIN.dp
    WidgetSurface(GlanceModifier.clickable(actionStartActivity(open))) {
        Column(GlanceModifier.fillMaxSize()) {
            if (tall) {
                WidgetHeader(R.drawable.ic_widget_local_fire_department, context.getString(R.string.widget_this_month))
                Spacer(GlanceModifier.height(10.dp))
            }
            Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                tiles.forEachIndexed { index, tile ->
                    if (index > 0) Spacer(GlanceModifier.width(8.dp))
                    StatCell(tile, GlanceModifier.defaultWeight().fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun StatCell(tile: StatTile, modifier: GlanceModifier = GlanceModifier) {
    val colors = GlanceTheme.colors
    val (container, content) = when (tile.tone) {
        0 -> colors.primaryContainer to colors.onPrimaryContainer
        1 -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
    Column(
        modifier.rounded(CARD_RADIUS, container).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            ImageProvider(tile.icon),
            contentDescription = null,
            modifier = GlanceModifier.size(18.dp),
            colorFilter = ColorFilter.tint(content),
        )
        Spacer(GlanceModifier.height(4.dp))
        Text(
            tile.value,
            maxLines = 1,
            style = TextStyle(color = content, fontWeight = FontWeight.Bold, fontSize = 24.sp),
        )
        Text(tile.label, maxLines = 1, style = TextStyle(color = content, fontSize = 11.sp))
    }
}

/** One title from the watchlist. */
internal data class PickItem(val title: String, val kind: String, val posterUrl: String?, val open: Intent)

/** A poster from your watchlist: tonight's pick. Shuffle for another; it also moves on every half hour. */
class PosterPickWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = context.widgetGraph()
        val settings = graph.settingsRepository().settings.first()
        val initial = graph.progressDao().watchlistOnce()
        provideContent {
            val flow = remember { graph.progressDao().watchlist() }
            val list by flow.collectAsState(initial)
            val picks = list.filter { it.tmdbId != null }.map { entry ->
                val type = if (entry.type == "movie") MediaType.Movie else MediaType.Tv
                PickItem(
                    title = entry.title,
                    kind = context.getString(
                        if (type ==
                            MediaType.Movie
                        ) {
                            R.string.watchlist_kind_movie
                        } else {
                            R.string.watchlist_kind_show
                        },
                    ),
                    posterUrl = TmdbApi.poster(entry.posterPath, "w500"),
                    open = DeepLink.intent(context, DeepLink.Title(type, entry.tmdbId!!, entry.title)),
                )
            }
            val slot = graph.clock().millis() / ROTATION.toMillis()
            val offset = currentState<Preferences>()[StepWidgetAction.OFFSET] ?: 0
            val pick = picks.takeIf { it.isNotEmpty() }?.let { it[((slot + offset) % it.size).toInt()] }
            // Unrounded here: the content crops it to the widget's own shape first.
            val poster = rememberPosters(listOf(pick?.posterUrl), POSTER_W, POSTER_H, corner = 0f)[pick?.posterUrl]
            WatchdWidgetTheme(rememberLook(settings)) {
                PosterPickContent(pick, poster, canShuffle = picks.size > 1)
            }
        }
    }

    private companion object {
        val ROTATION: Duration = Duration.ofMinutes(30)
        const val POSTER_W = 360
        const val POSTER_H = 540
    }
}

@Composable
internal fun PosterPickContent(pick: PickItem?, poster: Bitmap?, canShuffle: Boolean) {
    val context = LocalContext.current
    if (pick == null) {
        WidgetSurface { WidgetEmpty(R.drawable.ic_widget_bookmark, context.getString(R.string.widget_watchlist_empty)) }
        return
    }
    val white = ColorProvider(Color.White)
    val size = LocalSize.current
    // Cut to the widget's shape, then round to its corners, so the art never pokes past them.
    val art = remember(poster, size) {
        poster?.roundedCorners(WIDGET_RADIUS / size.width.value, aspect = size.width.value / size.height.value)
    }
    Box(
        GlanceModifier.fillMaxSize().appWidgetBackground().rounded(WIDGET_RADIUS, GlanceTheme.colors.tertiaryContainer)
            .clickable(actionStartActivity(pick.open)),
    ) {
        if (art != null) {
            Image(ImageProvider(art), pick.title, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        // A scrim so the title reads on any poster.
        Box(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_scrim))) {}
        Column(GlanceModifier.fillMaxSize().padding(12.dp)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    GlanceModifier.rounded(FULL, GlanceTheme.colors.primary)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        context.getString(R.string.widget_tonight),
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
                Spacer(GlanceModifier.defaultWeight())
                if (canShuffle) {
                    WidgetButton(
                        R.drawable.ic_widget_shuffle,
                        context.getString(R.string.widget_shuffle),
                        actionRunCallback<StepWidgetAction>(
                            actionParametersOf(StepWidgetAction.WIDGET to StepWidgetAction.PICK),
                        ),
                        filled = true,
                        size = 36,
                    )
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            Text(pick.kind, maxLines = 1, style = TextStyle(color = white, fontSize = 11.sp))
            Text(
                pick.title,
                maxLines = 2,
                style = TextStyle(color = white, fontWeight = FontWeight.Bold, fontSize = 16.sp),
            )
        }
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

private const val STATS_HEADER_MIN = 140
