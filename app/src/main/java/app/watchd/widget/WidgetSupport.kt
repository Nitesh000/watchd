package app.watchd.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.watchd.R
import app.watchd.core.data.progress.ProgressRepository
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.data.settings.UserSettings
import app.watchd.core.data.stats.ActivityDays
import app.watchd.core.database.HistoryDao
import app.watchd.core.database.ProgressDao
import app.watchd.core.sync.SyncHook
import app.watchd.core.sync.SyncScheduler
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** Glance widgets aren't Hilt components, so they reach the graph through this entry point. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun progressDao(): ProgressDao
    fun historyDao(): HistoryDao
    fun progressRepository(): ProgressRepository
    fun settingsRepository(): SettingsRepository
    fun clock(): Clock
    fun activityDays(): ActivityDays
    fun syncScheduler(): SyncScheduler
}

internal fun Context.widgetGraph(): WidgetEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, WidgetEntryPoint::class.java)

/** Loads a small software bitmap for a widget. RemoteViews can't hold hardware bitmaps. */
internal suspend fun Context.widgetBitmap(url: String?, widthPx: Int = 240, heightPx: Int = 360): Bitmap? {
    if (url == null) return null
    val request = ImageRequest.Builder(this).data(url).size(widthPx, heightPx).allowHardware(false).build()
    val result = SingletonImageLoader.get(this).execute(request) as? SuccessResult ?: return null
    return result.image.toBitmap()
}

/** Posters for the urls shown, loaded once each and kept while the widget is on screen. */
@Composable
internal fun rememberPosters(
    urls: List<String?>,
    widthPx: Int = 160,
    heightPx: Int = 240,
    corner: Float = POSTER_CORNER,
): Map<String, Bitmap> {
    val context = LocalContext.current
    val wanted = remember(urls) { urls.filterNotNull().distinct() }
    val posters by produceState(emptyMap<String, Bitmap>(), wanted) {
        value = wanted.mapNotNull { url ->
            context.widgetBitmap(url, widthPx, heightPx)?.let { url to it.roundedCorners(corner) }
        }.toMap()
    }
    return posters
}

/** The widget's settings, live, so a theme change shows at once. */
@Composable
internal fun rememberLook(initial: UserSettings): WidgetLook {
    val context = LocalContext.current
    val flow = remember { context.widgetGraph().settingsRepository().settings }
    val settings by flow.collectAsState(initial)
    return remember(settings) { settings.widgetLook(context) }
}

/** The rounded ground every widget sits on. */
@Composable
internal fun WidgetSurface(
    modifier: GlanceModifier = GlanceModifier,
    padding: Int = 12,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            .appWidgetBackground()
            .rounded(WIDGET_RADIUS, GlanceTheme.colors.background)
            .padding(padding.dp),
    ) { content() }
}

/** A tonal badge with the widget's icon, its title and an optional action button. */
@Composable
internal fun WidgetHeader(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, size = 30)
        Spacer(GlanceModifier.width(10.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(
                title,
                maxLines = 1,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp),
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                )
            }
        }
        action?.invoke()
    }
}

@Composable
internal fun IconBadge(@DrawableRes icon: Int, size: Int = 30, filled: Boolean = true) {
    Box(
        GlanceModifier.size(size.dp)
            .rounded(FULL, if (filled) GlanceTheme.colors.primary else GlanceTheme.colors.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            ImageProvider(icon),
            contentDescription = null,
            modifier = GlanceModifier.size((size * ICON_SCALE).toInt().dp),
            colorFilter = ColorFilter.tint(
                if (filled) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onPrimaryContainer,
            ),
        )
    }
}

/** A round button: filled for the main action, tonal for the rest. */
@Composable
internal fun WidgetButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: Action,
    filled: Boolean = false,
    size: Int = 40,
) {
    CircleIconButton(
        imageProvider = ImageProvider(icon),
        contentDescription = label,
        onClick = onClick,
        modifier = GlanceModifier.size(size.dp),
        backgroundColor = if (filled) GlanceTheme.colors.primary else GlanceTheme.colors.secondaryContainer,
        contentColor = if (filled) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onSecondaryContainer,
    )
}

/** A raised card inside a widget. */
@Composable
internal fun WidgetCard(modifier: GlanceModifier = GlanceModifier, content: @Composable () -> Unit) {
    Box(
        modifier.fillMaxWidth().rounded(CARD_RADIUS, GlanceTheme.colors.surfaceVariant).padding(8.dp),
    ) { content() }
}

/** An empty state: a big tonal icon and one line. */
@Composable
internal fun WidgetEmpty(@DrawableRes icon: Int, text: String, modifier: GlanceModifier = GlanceModifier) {
    Column(
        modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon, size = 44, filled = false)
        Spacer(GlanceModifier.height(8.dp))
        Text(
            text,
            maxLines = 2,
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

@Composable
internal fun WidgetMessage(text: String) {
    Text(text, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant))
}

/** Syncs now and redraws every widget from the fresh cache. */
class RefreshWidgetsAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        runCatching { context.widgetGraph().syncScheduler().syncNow() }
        WidgetUpdater(context).updateAll()
    }
}

/** Steps a widget's carousel (the countdown's next airing, the next poster pick). */
class StepWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply { this[OFFSET] = (this[OFFSET] ?: 0) + 1 }
        }
        val widget: GlanceAppWidget = when (parameters[WIDGET]) {
            COUNTDOWN -> CountdownWidget()
            else -> PosterPickWidget()
        }
        widget.update(context, glanceId)
    }

    companion object {
        val WIDGET = ActionParameters.Key<String>("widget")
        val OFFSET: Preferences.Key<Int> = intPreferencesKey("offset")
        const val COUNTDOWN = "countdown"
        const val PICK = "pick"
    }
}

/** Refreshes every widget after a background sync. */
@Singleton
class WidgetUpdater @Inject constructor(@ApplicationContext private val context: Context) : SyncHook {
    override suspend fun afterSync() = updateAll()

    suspend fun updateAll() {
        listOf(
            NextUpWidget(),
            UpcomingWidget(),
            CountdownWidget(),
            StatsWidget(),
            AiringTodayWidget(),
            PosterPickWidget(),
        ).forEach { runCatching { it.updateAll(context) } }
    }
}

/**
 * A rounded background in [color]. Glance's cornerRadius only clips on Android 12+, so the fill
 * is a drawn rounded shape (round everywhere) and cornerRadius still clips content where it can.
 */
internal fun GlanceModifier.rounded(radius: Int, color: ColorProvider): GlanceModifier =
    cornerRadius(if (radius >= FULL) PILL_CLIP.dp else radius.dp)
        .background(ImageProvider(roundShape(radius)), colorFilter = ColorFilter.tint(color))

@DrawableRes
private fun roundShape(radius: Int): Int = when {
    radius >= FULL -> R.drawable.widget_round_full
    radius >= WIDGET_RADIUS -> R.drawable.widget_round_24
    radius >= CARD_RADIUS -> R.drawable.widget_round_16
    radius >= BADGE_RADIUS -> R.drawable.widget_round_14
    radius >= PILL_RADIUS -> R.drawable.widget_round_12
    else -> R.drawable.widget_round_10
}

/**
 * A bitmap with its corners cut round, for posters: images can't be clipped by the widget host
 * before Android 12. [fraction] is the radius as a share of the width.
 */
internal fun Bitmap.roundedCorners(
    fraction: Float,
    aspect: Float = POSTER_ASPECT,
): Bitmap = cropTo(aspect).round(fraction)

/** Center-crops to width / height = [aspect], so a Crop scale in the widget cuts nothing (corners stay round). */
internal fun Bitmap.cropTo(aspect: Float): Bitmap {
    val current = width.toFloat() / height
    return when {
        current > aspect + ASPECT_SLACK -> {
            val w = (height * aspect).toInt()
            Bitmap.createBitmap(this, (width - w) / 2, 0, w, height)
        }
        current < aspect - ASPECT_SLACK -> {
            val h = (width / aspect).toInt()
            Bitmap.createBitmap(this, 0, (height - h) / 2, width, h)
        }
        else -> this
    }
}

private fun Bitmap.round(fraction: Float): Bitmap {
    if (fraction <= 0f) return this
    val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        shader =
            android.graphics.BitmapShader(
                this@round,
                android.graphics.Shader.TileMode.CLAMP,
                android.graphics.Shader.TileMode.CLAMP,
            )
    }
    val radius = width * fraction
    android.graphics.Canvas(out).drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, paint)
    return out
}

private const val POSTER_ASPECT = 2f / 3f
private const val ASPECT_SLACK = 0.01f

internal const val WIDGET_RADIUS = 24
internal const val FULL = 999
internal const val BADGE_RADIUS = 14
internal const val PILL_RADIUS = 12
private const val PILL_CLIP = 200
internal const val CARD_RADIUS = 16
private const val ICON_SCALE = 0.56f

/** Thumbnail corners: 10dp on a 40dp-wide poster. */
private const val POSTER_CORNER = 0.25f
