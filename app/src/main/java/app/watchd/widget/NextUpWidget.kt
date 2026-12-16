package app.watchd.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.watchd.R
import app.watchd.core.common.episodeCode
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.navigation.DeepLink
import kotlinx.coroutines.flow.first

/** The next episode of the most recently watched show, with a tick to mark it watched. */
class NextUpWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val item = context.widgetGraph().progressDao().upNextOnce().firstOrNull()
        val poster = item?.let { context.widgetBitmap(TmdbApi.poster(it.posterPath)) }
        provideContent {
            GlanceTheme {
                WidgetSurface {
                    if (item == null) {
                        WidgetMessage(context.getString(R.string.widget_nothing_up_next))
                    } else {
                        NextUp(
                            title = item.showTitle,
                            subtitle = listOfNotNull(
                                episodeCode(item.season, item.number),
                                item.episodeTitle,
                            ).joinToString(" · "),
                            poster = poster,
                            open = DeepLink.intent(
                                context,
                                item.showTmdbId?.let { DeepLink.Title(MediaType.Tv, it, item.showTitle) }
                                    ?: DeepLink.Continue,
                            ),
                            showTraktId = item.showTraktId,
                            tickLabel = context.getString(R.string.continue_mark_watched),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NextUp(
    title: String,
    subtitle: String,
    poster: Bitmap?,
    open: android.content.Intent,
    showTraktId: Long,
    tickLabel: String,
) {
    Row(GlanceModifier.clickable(actionStartActivity(open)), verticalAlignment = Alignment.CenterVertically) {
        if (poster != null) {
            Image(
                provider = ImageProvider(poster),
                contentDescription = null,
                modifier = GlanceModifier.width(56.dp).fillMaxHeight().cornerRadius(12.dp),
            )
            Spacer(GlanceModifier.width(12.dp))
        }
        Column(GlanceModifier.defaultWeight()) {
            Text(
                title,
                maxLines = 2,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp),
            )
            Text(
                subtitle,
                maxLines = 2,
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
            )
        }
        CircleIconButton(
            imageProvider = ImageProvider(R.drawable.ic_widget_check),
            contentDescription = tickLabel,
            onClick = actionRunCallback<MarkWatchedAction>(actionParametersOf(MarkWatchedAction.SHOW to showTraktId)),
        )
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
