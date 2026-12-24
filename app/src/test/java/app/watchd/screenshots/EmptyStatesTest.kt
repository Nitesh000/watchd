package app.watchd.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.watchd.R
import app.watchd.core.data.settings.ColorPalette
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.theme.WatchdTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The empty-state illustration in light and dark palettes. Run with: ./gradlew recordRoborazziDebug -Pscreenshots */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w800dp-h1400dp-xxhdpi", application = android.app.Application::class)
class EmptyStatesTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun emptyStates() {
        compose.setContent {
            Column {
                listOf(ColorPalette.Gruvbox, ColorPalette.Catppuccin, ColorPalette.Nord).forEach { palette ->
                    Row {
                        listOf(ThemeMode.Light, ThemeMode.Dark).forEach { mode ->
                            WatchdTheme(themeMode = mode, dynamicColor = false, palette = palette) {
                                MessageState(
                                    title = stringResource(R.string.season_empty_title),
                                    body = stringResource(R.string.season_empty_body),
                                    icon = Symbols.CalendarMonth,
                                    modifier = Modifier.weight(1f).background(MaterialTheme.colorScheme.background),
                                )
                            }
                        }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/empty_states.png")
    }
}
