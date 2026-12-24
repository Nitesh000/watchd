package app.watchd.screenshots

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import app.watchd.R
import app.watchd.core.data.settings.ColorPalette
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.designsystem.theme.scheme
import app.watchd.widget.AiringContent
import app.watchd.widget.AiringRow
import app.watchd.widget.CountdownContent
import app.watchd.widget.CountdownItem
import app.watchd.widget.NextUpContent
import app.watchd.widget.NextUpRow
import app.watchd.widget.PickItem
import app.watchd.widget.PosterPickContent
import app.watchd.widget.StatTile
import app.watchd.widget.StatsContent
import app.watchd.widget.WatchdWidgetTheme
import app.watchd.widget.WidgetLook
import app.watchd.widget.roundedCorners
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every widget, drawn through Glance's RemoteViews as the launcher would, on a wallpaper-ish
 * backdrop, in dark and light. Run with: ./gradlew recordRoborazziDebug -Pscreenshots
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class WidgetsTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val open = Intent()

    private fun look(dark: Boolean) = WidgetLook(
        ColorPalette.Gruvbox.scheme(false).forWidget(),
        ColorPalette.Gruvbox.scheme(true).forWidget(),
        if (dark) ThemeMode.Dark else ThemeMode.Light,
    )

    private fun androidx.compose.material3.ColorScheme.forWidget() =
        copy(background = surfaceContainer, surfaceVariant = surfaceContainerHighest)

    private fun posters(): List<Bitmap> = File("src/test/resources/screenshots/images").listFiles().orEmpty()
        .sortedBy { it.name }.take(4).mapNotNull { BitmapFactory.decodeFile(it.path) }

    @Test
    fun widgets() {
        val raw = posters()
        // The widgets round their posters as they load them.
        val art = raw.map { it.roundedCorners(0.25f) }
        val pickArt = raw.getOrNull(2)
        val rows = listOf(
            NextUpRow(1, "Severance", "S02E07 · Chikhai Bardo", 3, 0.7f, "a", open),
            NextUpRow(2, "The Bear", "S03E02 · Next", 8, 0.2f, "b", open),
            NextUpRow(3, "Shogun", "S01E09 · Crimson Sky", 1, 0.9f, null, open),
        )
        val posters = buildMap {
            art.getOrNull(0)?.let { put("a", it) }
            art.getOrNull(1)?.let { put("b", it) }
        }
        val airing = listOf(
            AiringRow(1, "Severance", "S02E08 · 9:00 PM", "THU", "26", "in 2 days", open),
            AiringRow(2, "Frieren", "S02E03 · 11:30 AM", "FRI", "27", "in 3 days", open),
            AiringRow(3, "The Last of Us", "S02E04 · 9:00 PM", "SUN", "29", "in 5 days", open),
        )
        val tiles = listOf(
            StatTile(R.drawable.ic_widget_schedule, "42", "hours", 0),
            StatTile(R.drawable.ic_widget_task_alt, "6", "Finished", 1),
            StatTile(R.drawable.ic_widget_local_fire_department, "12", "day streak", 2),
        )
        for (dark in listOf(true, false)) {
            val mode = if (dark) "dark" else "light"
            val l = look(dark)
            render("widget_next_up_$mode", DpSize(320.dp, 300.dp)) {
                WatchdWidgetTheme(l) { NextUpContent(rows, posters, open, scroll = false) }
            }
            render("widget_next_up_small_$mode", DpSize(320.dp, 100.dp)) {
                WatchdWidgetTheme(l) { NextUpContent(rows, posters, open, scroll = false) }
            }
            render("widget_upcoming_$mode", DpSize(320.dp, 280.dp)) {
                WatchdWidgetTheme(l) {
                    AiringContent(R.drawable.ic_widget_calendar_month, "This week", airing, "", open, scroll = false)
                }
            }
            render("widget_countdown_$mode", DpSize(300.dp, 160.dp)) {
                WatchdWidgetTheme(l) {
                    CountdownContent(
                        CountdownItem("Severance", "in 2 days", "S02E08 · Thu 9:00 PM", null, open),
                        1 to 4,
                        art.getOrNull(0),
                    )
                }
            }
            render("widget_stats_$mode", DpSize(320.dp, 170.dp)) { WatchdWidgetTheme(l) { StatsContent(tiles, open) } }
            render("widget_pick_$mode", DpSize(170.dp, 250.dp)) {
                WatchdWidgetTheme(l) {
                    PosterPickContent(
                        PickItem("Dune: Part Two", "Movie", null, open),
                        art.getOrNull(2),
                        canShuffle = true,
                    )
                }
            }
        }
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private fun render(name: String, size: DpSize, content: @Composable () -> Unit) = runBlocking {
        val result = GlanceRemoteViews().compose(context, size) { content() }
        val density = context.resources.displayMetrics.density
        val w = (size.width.value * density).toInt()
        val h = (size.height.value * density).toInt()
        val pad = (16 * density).toInt()
        val view = result.remoteViews.apply(context, FrameLayout(context))
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, w, h)
        val bitmap = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // A wallpaper stand-in behind the widget.
        canvas.drawColor(android.graphics.Color.rgb(0x3A, 0x4A, 0x5E))
        canvas.translate(pad.toFloat(), pad.toFloat())
        view.draw(canvas)
        File("screenshots").mkdirs()
        File("screenshots/$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
