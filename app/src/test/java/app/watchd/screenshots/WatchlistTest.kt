package app.watchd.screenshots

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.data.watchlist.WatchKind
import app.watchd.core.data.watchlist.WatchlistEntry
import app.watchd.feature.watchlist.WatchlistActions
import app.watchd.feature.watchlist.WatchlistFilter
import app.watchd.feature.watchlist.WatchlistGrid
import app.watchd.feature.watchlist.WatchlistUiState
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The watchlist page with Trakt and AniList titles together. Run with: ./gradlew recordRoborazziDebug -Pscreenshots */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class WatchlistTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun watchlist() {
        val anime = Fixtures.anime("upcoming").take(4).map {
            WatchlistEntry(WatchKind.Anime, it.aniListId, it.title, it.coverUrl, "2027", null)
        }
        val tmdb = listOf(
            WatchlistEntry(WatchKind.Movie, 1, "Clybourne Park", null, "2026", null),
            WatchlistEntry(WatchKind.Show, 2, "Severance", null, "2022", null),
        )
        val entries = tmdb + anime
        val filters = listOf(WatchlistFilter.All, WatchlistFilter.Movies, WatchlistFilter.Shows, WatchlistFilter.Anime)
        compose.setContent {
            AppFrame {
                WatchlistGrid(
                    state = WatchlistUiState(
                        entries = entries,
                        filters = filters,
                        statusCounts = mapOf(
                            WatchStatus.Planning to 6,
                            WatchStatus.Watching to 3,
                            WatchStatus.Completed to 112,
                        ),
                        counts = mapOf(
                            WatchlistFilter.All to 6,
                            WatchlistFilter.Movies to 1,
                            WatchlistFilter.Shows to 1,
                            WatchlistFilter.Anime to 4,
                        ),
                    ),
                    padding = PaddingValues(top = 24.dp),
                    onOpen = {},
                    actions = WatchlistActions(),
                )
            }
        }
        compose.onRoot().captureRoboImage("screenshots/watchlist.png")
    }
}
