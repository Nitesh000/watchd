package app.watchd.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.watchd.core.data.progress.ProgressRepository
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.data.stats.ActivityDays
import app.watchd.core.database.HistoryDao
import app.watchd.core.database.ProgressDao
import app.watchd.core.sync.SyncHook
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

@Composable
internal fun WidgetSurface(content: @Composable () -> Unit) {
    Box(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(20.dp)
            .background(GlanceTheme.colors.widgetBackground)
            .padding(12.dp),
    ) { content() }
}

@Composable
internal fun WidgetMessage(text: String) {
    Text(text, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant))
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
