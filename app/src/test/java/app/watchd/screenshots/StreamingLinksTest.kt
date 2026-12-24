package app.watchd.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.data.settings.ColorPalette
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.designsystem.theme.WatchdTheme
import app.watchd.core.model.AnimeLink
import app.watchd.feature.anime.Streaming
import coil3.compose.LocalAsyncImagePreviewHandler
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Where to watch chips in light and dark palettes: AniList's white link icons must take the theme's
 * colour. Real icons need -PscreenshotsFetch. Run with: ./gradlew recordRoborazziDebug -Pscreenshots
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class StreamingLinksTest {
    @get:Rule val compose = createComposeRule()

    private val links = listOf(
        "Netflix" to "10-rVGPom8RCiwH",
        "Crunchyroll" to "5-AWN2pVlluCOO",
        "HIDIVE" to "20-3nWxygrjVM5A",
        "Hulu" to "7-rM06PQyWONGC",
    ).map { (site, icon) ->
        AnimeLink(site, "https://example.com/$site", null, "https://s4.anilist.co/file/anilistcdn/link/icon/$icon.png")
    }

    @Test
    fun streamingLinks() {
        compose.setContent {
            CompositionLocalProvider(
                LocalInspectionMode provides true,
                LocalAsyncImagePreviewHandler provides previewImages,
            ) {
                Column {
                    listOf(ColorPalette.Gruvbox, ColorPalette.Catppuccin, ColorPalette.Nord).forEach { palette ->
                        listOf(ThemeMode.Dark, ThemeMode.Light).forEach { mode ->
                            WatchdTheme(themeMode = mode, dynamicColor = false, palette = palette) {
                                Column(
                                    Modifier.background(MaterialTheme.colorScheme.background).padding(vertical = 8.dp),
                                ) {
                                    Streaming(links, onOpenUrl = {})
                                }
                            }
                        }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/streaming_links.png")
    }
}
