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
import app.watchd.core.designsystem.component.PinnedHeader
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.ProgressStyle
import app.watchd.core.designsystem.component.ScheduleDayHeader
import app.watchd.core.designsystem.component.ScheduleRow
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SelectedDayDock
import app.watchd.core.designsystem.component.WatchSource
import app.watchd.core.designsystem.component.WatchSourceRow
import app.watchd.core.designsystem.component.groupedShape
import app.watchd.core.designsystem.component.providerSearchUrl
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

    @Test
    fun scheduleScrolled() {
        val today = LocalDate.of(2026, 12, 24)
        val anime = Fixtures.anime("season").take(8)
        compose.setContent {
            AppFrame {
                val behavior = rememberHeaderScrollBehavior()
                // As if the list had scrolled up under the header.
                androidx.compose.runtime.SideEffect {
                    behavior.state.heightOffsetLimit = -200f
                    behavior.state.heightOffset = -200f
                    behavior.state.contentOffset = -400f
                }
                androidx.compose.foundation.layout.Box {
                    Column(
                        Modifier.padding(horizontal = ScreenGutter).padding(top = 60.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        anime.forEachIndexed { index, item ->
                            ScheduleRow(
                                title = item.title,
                                posterUrl = item.coverUrl,
                                episode = "Episode ${index + 3}",
                                time = "${17 + index / 2}:00",
                                status = "in ${index}h",
                                shape = groupedShape(index, anime.size),
                                onClick = {},
                            )
                        }
                    }
                    PinnedHeader(behavior) {
                        BrowseTopBar("Airing schedule", {}, behavior, scrim = false)
                        DayStrip(
                            days = (0L until 14L).map(today::plusDays),
                            selected = today,
                            counts = (0L until 14L).associate { today.plusDays(it) to (it.toInt() * 3 % 11 + 4) },
                            onSelect = {},
                        )
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/schedule_scrolled.png")
    }

    @Test
    fun scheduleDocked() {
        val today = LocalDate.of(2026, 12, 24)
        val anime = Fixtures.anime("season").take(9)
        compose.setContent {
            AppFrame {
                val behavior = rememberHeaderScrollBehavior()
                // Scrolled far enough that the header has tucked away and the day docks.
                androidx.compose.runtime.SideEffect {
                    behavior.state.heightOffsetLimit = -600f
                    behavior.state.heightOffset = -600f
                    behavior.state.contentOffset = -900f
                }
                androidx.compose.foundation.layout.Box {
                    Column(
                        Modifier.padding(horizontal = ScreenGutter).padding(top = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        anime.forEachIndexed { index, item ->
                            ScheduleRow(
                                title = item.title,
                                posterUrl = item.coverUrl,
                                episode = "Episode ${index + 3}",
                                time = "${17 + index / 2}:00",
                                status = "in ${index}h",
                                shape = groupedShape(index, anime.size),
                                onClick = {},
                            )
                        }
                    }
                    SelectedDayDock(
                        behavior,
                        today,
                        9,
                        Modifier.align(androidx.compose.ui.Alignment.TopEnd).padding(top = 40.dp, end = 16.dp),
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/schedule_docked.png")
    }

    @Test
    fun noPosterCards() {
        val titles = listOf("Clybourne Park", "Raven", "Speed the Plow", "Barracuda", "8 Mile", "Ōkami")
        compose.setContent {
            AppFrame {
                Column(Modifier.padding(ScreenGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    titles.chunked(2).forEach { pair ->
                        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEachIndexed { index, title ->
                                PosterCard(
                                    title = title,
                                    posterUrl = null,
                                    onClick = {},
                                    subtitle = if (index == 1) "Karl" else null,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/no_poster_cards.png")
    }

    @Test
    fun whereToWatch() {
        compose.setContent {
            AppFrame {
                Column(Modifier.padding(vertical = 16.dp)) {
                    WatchSourceRow(
                        sources = listOf("Netflix", "Amazon Prime Video", "Apple TV", "Crunchyroll").map {
                            WatchSource(key = it, name = it, url = providerSearchUrl(it, "Frieren"))
                        },
                        onOpenUrl = {},
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/where_to_watch.png")
    }
}
