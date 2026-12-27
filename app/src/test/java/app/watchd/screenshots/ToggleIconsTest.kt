package app.watchd.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.designsystem.icon.WatchdSymbols
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Continue's and the Watchlist's filters with each option selected: centred labels, the tab icons. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class ToggleIconsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun filters() {
        val continueOptions = listOf("All", "Movies & TV", "Anime")
        val continueIcons = listOf(TagSymbols.Apps, WatchdSymbols.Television, WatchdSymbols.Tomoe)
        val listOptions = listOf("All 40", "Movies 12", "Shows 9", "Anime 19")
        val listIcons = listOf(TagSymbols.Apps, Symbols.Movie, WatchdSymbols.Television, WatchdSymbols.Tomoe)
        compose.setContent {
            AppFrame {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    continueOptions.indices.forEach { i -> PillToggle(continueOptions, i, {}, icons = continueIcons) }
                    listOptions.indices.forEach { i -> PillToggle(listOptions, i, {}, icons = listIcons) }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("screenshots/toggle_icons.png")
    }
}
