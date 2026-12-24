package app.watchd.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.watchd.R
import app.watchd.core.common.episodeCode
import app.watchd.core.database.UpNextEntity
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.navigation.DeepLink
import kotlinx.coroutines.flow.first

/** One show in the Up next widget, ready to draw. */
internal data class NextUpRow(
    val showTraktId: Long,
    val title: String,
    val episode: String,
    val left: Int,
    val progress: Float,
    val posterUrl: String?,
    val open: Intent,
)

internal fun UpNextEntity.toRow(context: Context): NextUpRow = NextUpRow(
    showTraktId = showTraktId,
    title = showTitle,
    episode = listOfNotNull(episodeCode(season, number), episodeTitle).joinToString(" · "),
    left = (aired - completed).coerceAtLeast(0),
    progress = if (aired > 0) completed.toFloat() / aired else 0f,
    posterUrl = TmdbApi.poster(posterPath),
    open = DeepLink.intent(
        context,
        showTmdbId?.let {
            DeepLink.Title(MediaType.Tv, it, showTitle)
        } ?: DeepLink.Continue,
    ),
)

/** Your next episodes, each with its progress and a tick to mark it watched right there. */
class NextUpWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(COMPACT, MEDIUM, TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = context.widgetGraph()
        val initial = graph.progressDao().upNextOnce()
        val settings = graph.settingsRepository().settings.first()
        provideContent {
            val flow = remember { graph.progressDao().upNext() }
            val items by flow.collectAsState(initial)
            val rows = remember(items) { items.map { it.toRow(context) } }
            val posters = rememberPosters(rows.take(MAX_ROWS).map { it.posterUrl })
            WatchdWidgetTheme(rememberLook(settings)) {
                NextUpContent(rows, posters, DeepLink.intent(context, DeepLink.Continue))
            }
        }
    }

    internal companion object {
        val COMPACT = DpSize(180.dp, 80.dp)
        val MEDIUM = DpSize(250.dp, 150.dp)
        val TALL = DpSize(250.dp, 260.dp)

        /** Posters loaded for the list; shows further down scroll in with their placeholder. */
        const val MAX_ROWS = 12
    }
}

@Composable
internal fun NextUpContent(
    rows: List<NextUpRow>,
    posters: Map<String, Bitmap>,
    openApp: Intent,
    scroll: Boolean = true,
) {
    val context = androidx.glance.LocalContext.current
    val size = LocalSize.current
    WidgetSurface {
        when {
            rows.isEmpty() -> WidgetEmpty(
                R.drawable.ic_widget_live_tv,
                context.getString(R.string.widget_nothing_up_next),
                GlanceModifier.clickable(actionStartActivity(openApp)),
            )
            size.height < NextUpWidget.MEDIUM.height -> NextUpHero(rows.first(), posters)
            else -> Column {
                WidgetHeader(
                    R.drawable.ic_widget_live_tv,
                    context.getString(R.string.widget_up_next),
                    context.resources.getQuantityString(R.plurals.widget_shows_count, rows.size, rows.size),
                    action = {
                        WidgetButton(
                            R.drawable.ic_widget_refresh,
                            context.getString(R.string.widget_refresh),
                            actionRunCallback<RefreshWidgetsAction>(),
                        )
                    },
                )
                val card = @Composable { row: NextUpRow ->
                    Column {
                        Spacer(GlanceModifier.height(8.dp))
                        WidgetCard { NextUpLine(row, posters[row.posterUrl], posterWidth = 40) }
                    }
                }
                if (scroll) {
                    // Scrolls through every show on the home screen.
                    LazyColumn { items(rows, itemId = { it.showTraktId }) { card(it) } }
                } else {
                    // Previews can't draw a launcher's scrolling list: as many as fit.
                    val fit = ((size.height.value - HEADER_HEIGHT) / ROW_HEIGHT).toInt().coerceAtLeast(1)
                    rows.take(fit).forEach { card(it) }
                }
            }
        }
    }
}

/** The single-row size: the next show, big, with its tick. */
@Composable
private fun NextUpHero(row: NextUpRow, posters: Map<String, Bitmap>) {
    NextUpLine(row, posters[row.posterUrl], posterWidth = 46)
}

@Composable
private fun NextUpLine(row: NextUpRow, poster: Bitmap?, posterWidth: Int) {
    val context = androidx.glance.LocalContext.current
    Row(
        GlanceModifier.fillMaxWidth().clickable(actionStartActivity(row.open)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Poster(poster, posterWidth)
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
            Spacer(GlanceModifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = row.progress,
                    modifier = GlanceModifier.defaultWeight().height(6.dp).cornerRadius(3.dp),
                    color = GlanceTheme.colors.primary,
                    backgroundColor = GlanceTheme.colors.secondaryContainer,
                )
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    context.getString(R.string.widget_left, row.left),
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                    ),
                )
            }
        }
        Spacer(GlanceModifier.width(10.dp))
        WidgetButton(
            R.drawable.ic_widget_check,
            context.getString(R.string.continue_mark_watched),
            actionRunCallback<MarkWatchedAction>(actionParametersOf(MarkWatchedAction.SHOW to row.showTraktId)),
            filled = true,
            size = 44,
        )
    }
}

/** A poster thumbnail, or a tonal block with a TV glyph when there's no art. */
@Composable
internal fun Poster(poster: Bitmap?, width: Int) {
    val height = width * POSTER_RATIO
    if (poster != null) {
        Image(
            ImageProvider(poster),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = GlanceModifier.width(width.dp).height(height.dp).cornerRadius(10.dp),
        )
    } else {
        Box(
            GlanceModifier.width(width.dp).height(height.dp).rounded(10, GlanceTheme.colors.tertiaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                ImageProvider(R.drawable.ic_widget_live_tv),
                contentDescription = null,
                modifier = GlanceModifier.size((width / 2).dp),
                colorFilter = androidx.glance.ColorFilter.tint(GlanceTheme.colors.onTertiaryContainer),
            )
        }
    }
}

class MarkWatchedAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val showId = parameters[SHOW] ?: return
        val graph = context.widgetGraph()
        val item = graph.progressDao().upNextOnce().firstOrNull { it.showTraktId == showId } ?: return
        runCatching {
            graph.progressRepository().markWatched(item, graph.settingsRepository().settings.first().showSpecials)
        }
        NextUpWidget().updateAll(context)
    }

    companion object {
        val SHOW = ActionParameters.Key<Long>("show_trakt_id")
    }
}

class NextUpWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextUpWidget()
}

private const val POSTER_RATIO = 1.5f
private const val HEADER_HEIGHT = 64f
private const val ROW_HEIGHT = 84f
