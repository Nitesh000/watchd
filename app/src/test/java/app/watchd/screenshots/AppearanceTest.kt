package app.watchd.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.appicon.AppIcon
import app.watchd.core.data.settings.ColorPalette
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.designsystem.theme.WatchdTheme
import app.watchd.feature.settings.AppIconGrid
import app.watchd.feature.settings.IconPreview
import app.watchd.feature.settings.PalettePicker
import app.watchd.feature.title.YourRating
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Palettes and app icons. Run with: ./gradlew recordRoborazziDebug -Pscreenshots */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class AppearanceTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun appearancePickers() {
        compose.setContent {
            AppFrame {
                Column {
                    PalettePicker(ColorPalette.Catppuccin, wallpaper = false, amoled = false, onWallpaper = {
                    }, onPalette = {})
                    AppIconGrid(AppIcon.Holiday, onSelect = {})
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/appearance_pickers.png")
    }

    @Test
    fun yourRating() {
        compose.setContent {
            AppFrame {
                Column(
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.padding(vertical = 24.dp),
                ) {
                    YourRating(7, onRate = {})
                    YourRating(0, onRate = {})
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/your_rating.png")
    }

    @Test
    fun palettesDark() = palettes(ThemeMode.Dark, "palettes_dark")

    @Test
    fun palettesLight() = palettes(ThemeMode.Light, "palettes_light")

    @OptIn(ExperimentalLayoutApi::class)
    private fun palettes(mode: ThemeMode, name: String) {
        compose.setContent {
            FlowRow(maxItemsInEachRow = 2) {
                ColorPalette.entries.forEach { palette ->
                    WatchdTheme(themeMode = mode, dynamicColor = false, palette = palette) { Sample(palette.name) }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test
    fun appIconsLarge() {
        compose.setContent {
            WatchdTheme(themeMode = ThemeMode.Dark, dynamicColor = false) {
                FlowRow(
                    Modifier.background(MaterialTheme.colorScheme.background).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppIcon.entries.forEach { icon ->
                        IconPreview(icon, 0.dp, Modifier.size(120.dp), shape = RoundedCornerShape(32.dp))
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/app_icons.png")
    }
}

@Composable
private fun Sample(name: String) {
    Column(
        Modifier.width(205.dp).background(MaterialTheme.colorScheme.background).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp)) {
                Text("Up next", style = MaterialTheme.typography.labelLarge)
                Text(
                    "S2 · E5",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = {}) { Text("Watch") }
            FilledTonalButton(onClick = {}) { Text("List") }
        }
        AssistChip(onClick = {}, label = { Text("Drama") })
    }
}
