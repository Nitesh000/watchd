package app.watchd.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.data.media.StreamingService
import app.watchd.feature.anime.AnimeFilterPreview
import app.watchd.feature.movies.MediaAdvancedPreview
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The filter sheets with their Advanced sections open. Run with: ./gradlew recordRoborazziDebug -Pscreenshots */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h2400dp-xxhdpi", application = android.app.Application::class)
class AdvancedFiltersTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun animeAdvanced() {
        compose.setContent {
            AppFrame {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { AnimeFilterPreview() }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/filters_anime_advanced.png")
    }

    @Test
    fun tmdbAdvanced() {
        val services = listOf("Netflix", "Prime Video", "Disney Plus", "Max", "Apple TV+", "Hulu", "Crunchyroll")
            .mapIndexed { index, name -> StreamingService(index + 1, name, null) }
        compose.setContent {
            AppFrame { MediaAdvancedPreview(services, Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) }
        }
        compose.onRoot().captureRoboImage("screenshots/filters_tmdb_advanced.png")
    }
}
