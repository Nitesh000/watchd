package app.watchd.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.DayStrip
import app.watchd.core.designsystem.component.ProgressStyle
import app.watchd.core.designsystem.component.ScheduleDayHeader
import app.watchd.core.designsystem.component.ScheduleRow
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.groupedShape
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.feature.anime.AnimeGridPreview
import app.watchd.feature.settings.ProgressStylePicker
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The compact search header on an anime shelf, the shared schedule layout and the progress line
 * styles. Run with: ./gradlew recordRoborazziDebug -Pscreenshots
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [36],
    qualifiers = "w411dp-h914dp-xxhdpi",
    application = android.app.Application::class,
)
class BrowseAndScheduleTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun animeShelfSearch() {
        compose.setContent {
            AppFrame {
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        BrowseTopBar(
                            title = "This season",
                            onBack = {},
                            scrollBehavior = rememberHeaderScrollBehavior(),
                            filterCount = 2,
                            onOpenFilters = {},
                            search = "",
                            onSearchChange = {},
                            searchHint = "Search This season",
                        )
                    },
                ) { padding ->
                    AnimeGridPreview(Fixtures.anime("season"), Modifier.padding(top = padding.calculateTopPadding()))
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/browse_anime_shelf.png")
    }

    @Test
    fun schedule() {
        val today = LocalDate.of(2026, 12, 24)
        val anime = Fixtures.anime("season").take(6)
        compose.setContent {
            AppFrame {
                Column {
                    DayStrip(
                        days = (0L until 14L).map(today::plusDays),
                        selected = today,
                        counts = (0L until 14L).associate { today.plusDays(it) to (it.toInt() * 3 % 11 + 4) },
                        onSelect = {},
                    )
                    Column(
                        Modifier.padding(horizontal = ScreenGutter),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        ScheduleDayHeader(today, today)
                        anime.forEachIndexed { index, item ->
                            ScheduleRow(
                                title = item.title,
                                posterUrl = item.coverUrl,
                                episode = "Episode ${index + 3}",
                                time = "${17 + index / 2}:${if (index % 2 == 0) "00" else "30"}",
                                status = if (index < 2) "Out" else "in ${index}h",
                                shape = groupedShape(index, anime.size),
                                onClick = {},
                            )
                        }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/schedule_shared.png")
    }

    @Test
    fun progressStyles() {
        compose.setContent {
            AppFrame {
                Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
                    ProgressStylePicker(ProgressStyle.ThickWavy, onSelect = {})
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/progress_styles.png")
    }
}
