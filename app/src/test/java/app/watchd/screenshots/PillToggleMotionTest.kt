package app.watchd.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.designsystem.theme.MotionLevel
import app.watchd.core.designsystem.theme.WatchdTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Frames of switching an icon toggle: the row's width must not change while the widths move. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class PillToggleMotionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun switching() = switch(MotionLevel.Subtle, "toggle")

    @Test
    fun switchingBouncy() = switch(MotionLevel.Bouncy, "toggle_bouncy")

    private fun switch(motion: MotionLevel, name: String) {
        var selected by mutableIntStateOf(0)
        val widths = mutableListOf<Int>()
        compose.setContent {
            WatchdTheme(themeMode = ThemeMode.Dark, dynamicColor = false, motion = motion) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.padding(16.dp)) {
                        PillToggle(
                            options = listOf("Anime", "Manga"),
                            selectedIndex = selected,
                            onSelect = { selected = it },
                            icons = listOf(Symbols.AutoAwesome, TagSymbols.MenuBook),
                            modifier = Modifier.onSizeChanged { widths += it.width },
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onRoot().captureRoboImage("screenshots/${name}_0_start.png")
        selected = 1
        for (frame in 1..4) {
            compose.mainClock.advanceTimeBy(60)
            compose.onRoot().captureRoboImage("screenshots/${name}_${frame}_mid.png")
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("screenshots/${name}_5_end.png")
        assertEquals("row width changed while switching: $widths", 1, widths.distinct().size)
    }
}
