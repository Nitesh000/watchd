package app.watchd.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.data.anime.ListEntry
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.model.MediaType
import app.watchd.feature.quick.QuickSheetActions
import app.watchd.feature.quick.QuickSheetContent
import app.watchd.feature.quick.QuickState
import app.watchd.feature.quick.QuickTarget
import app.watchd.feature.quick.quickTarget
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The long-press sheet, as it sits in a bottom sheet. Run with: ./gradlew recordRoborazziDebug -Pscreenshots */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class QuickActionsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun quickActions() {
        val anime = Fixtures.anime("season").first()
        val title = QuickTarget.Title(MediaType.Movie, 283995, "Guardians of the Galaxy Vol. 2", null, "2017")
        compose.setContent {
            AppFrame {
                Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Sheet {
                        QuickSheetContent(
                            QuickState(target = title, traktSignedIn = true, listStatus = WatchStatus.Planning),
                            title,
                            {},
                            {},
                            {},
                            QuickSheetActions(),
                        )
                    }
                    Sheet {
                        val target = anime.quickTarget()
                        QuickSheetContent(
                            QuickState(
                                target = target,
                                aniListSignedIn = true,
                                entry = ListEntry(1, anime.aniListId, ListStatus.Current, 4, 0, 12),
                            ),
                            target,
                            {},
                            {},
                            {},
                            QuickSheetActions(),
                        )
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/quick_actions.png")
    }

    @androidx.compose.runtime.Composable
    private fun Sheet(content: @androidx.compose.runtime.Composable () -> Unit) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) { Column(Modifier.padding(top = 20.dp)) { content() } }
    }
}
