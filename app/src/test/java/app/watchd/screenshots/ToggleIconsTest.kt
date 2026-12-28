package app.watchd.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.designsystem.component.DisplayPrefs
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.ToggleWidth
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.designsystem.icon.WatchdSymbols
import app.watchd.feature.settings.ToggleWidthPicker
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

    @Test fun filters() = filters("toggle_icons", ToggleWidth.Steady)

    @Test fun filtersFitLabel() = filters("toggle_icons_fit", ToggleWidth.Fit)

    private fun filters(name: String, width: ToggleWidth) {
        val continueOptions = listOf("All", "Movies & TV", "Anime")
        val continueIcons = listOf(TagSymbols.Apps, WatchdSymbols.Television, WatchdSymbols.Tomoe)
        val listOptions = listOf("All 40", "Movies 12", "Shows 9", "Anime 19")
        val listIcons = listOf(TagSymbols.Apps, Symbols.Movie, WatchdSymbols.Television, WatchdSymbols.Tomoe)
        compose.setContent {
            AppFrame(prefs = DisplayPrefs(toggleWidth = width)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    continueOptions.indices.forEach { i -> PillToggle(continueOptions, i, {}, icons = continueIcons) }
                    listOptions.indices.forEach { i -> PillToggle(listOptions, i, {}, icons = listIcons) }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test
    fun settingsPicker() {
        compose.setContent {
            AppFrame(prefs = DisplayPrefs(toggleWidth = ToggleWidth.Fit)) {
                ToggleWidthPicker(ToggleWidth.Fit, onSelect = {})
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("screenshots/toggle_width_setting.png")
    }
}
