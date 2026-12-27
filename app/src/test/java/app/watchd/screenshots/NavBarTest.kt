package app.watchd.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.designsystem.component.FloatingNavBar
import app.watchd.core.designsystem.theme.WatchdTheme
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The bottom bar with each tab selected in turn. Run with: ./gradlew recordRoborazziDebug -Pscreenshots */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class NavBarTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun everyTabSelected() {
        compose.setContent {
            WatchdTheme(themeMode = ThemeMode.Dark, dynamicColor = false) {
                Column(Modifier.background(MaterialTheme.colorScheme.background)) {
                    NAV_ITEMS.indices.forEach { selected ->
                        Box(Modifier.fillMaxWidth().height(104.dp)) {
                            FloatingNavBar(NAV_ITEMS, selected, onSelect = {})
                        }
                    }
                }
            }
        }
        captureScreenRoboImage("screenshots/nav_bar.png")
    }
}
