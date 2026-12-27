package app.watchd.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.model.MediaType
import app.watchd.core.model.TitleDetails
import app.watchd.feature.title.ListAction
import app.watchd.feature.title.TitleActions
import app.watchd.feature.title.WatchedAction
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The list button and Mark all watched side by side, for every list and at large text. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class TitleActionsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val show = TitleDetails(
        tmdbId = 1, type = MediaType.Tv, title = "The Mentalist", tagline = null, overview = null,
        posterUrl = null, backdropUrl = null, backdropOriginalUrl = null, year = "2008", runtimeMinutes = null,
        rating = 8.4, voteCount = 1, status = null, genres = emptyList(), keywords = emptyList(),
        seasons = emptyList(), genreIds = emptyList(), cast = emptyList(), crew = emptyList(),
        videos = emptyList(), providers = null, similar = emptyList(), collectionName = null, imdbId = null,
    )

    @Test fun actions() = rows("title_actions", 1f)

    @Test fun actionsLargeText() = rows("title_actions_large_text", 1.3f)

    private fun rows(name: String, fontScale: Float) {
        compose.setContent {
            AppFrame {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        (listOf<WatchStatus?>(null) + WatchStatus.entries).forEach { status ->
                            TitleActions(
                                show,
                                signedIn = true,
                                list = ListAction(status, {}, {}),
                                busy = false,
                                watched = WatchedAction(watched = status == WatchStatus.Completed, onMark = {
                                }, onUnmark = {}),
                            )
                        }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }
}
