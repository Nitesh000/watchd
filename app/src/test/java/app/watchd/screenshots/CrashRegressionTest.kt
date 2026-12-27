package app.watchd.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.data.watchlist.WatchKind
import app.watchd.core.data.watchlist.WatchlistEntry
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.ScheduleRow
import app.watchd.core.designsystem.component.ScheduleTopBar
import app.watchd.core.designsystem.component.SelectedDayDock
import app.watchd.core.designsystem.component.groupedShape
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.feature.lists.icon
import app.watchd.feature.watchlist.WatchlistActions
import app.watchd.feature.watchlist.WatchlistFilter
import app.watchd.feature.watchlist.WatchlistGrid
import app.watchd.feature.watchlist.WatchlistUiState
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Instant
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screens that crashed on a phone: drive them hard and make sure they keep drawing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class CrashRegressionTest {
    @get:Rule val compose = createComposeRule()

    private val kinds = listOf(WatchKind.Movie, WatchKind.Show, WatchKind.Anime, WatchKind.Manga)

    private val everything = (1..600).map { i ->
        WatchlistEntry(
            kind = kinds[i % kinds.size],
            id = i.toLong(),
            title = "Title number $i with a long name that wraps",
            posterUrl = null,
            year = "20${10 + i % 15}",
            addedAt = Instant.ofEpochSecond(i * 1_000L),
            status = WatchStatus.entries[i % WatchStatus.entries.size],
        )
    }

    @Test
    fun watchlistScrollsAndSwitchesLists() {
        var status by mutableStateOf(WatchStatus.Planning)
        compose.setContent {
            AppFrame {
                val entries = everything.filter { it.status == status }
                Box(Modifier.testTag("grid")) {
                    WatchlistGrid(
                        state = WatchlistUiState(
                            entries = entries,
                            status = status,
                            statusCounts = WatchStatus.entries.associateWith { s ->
                                everything.count { it.status == s } *
                                    7
                            },
                            filters = WatchlistFilter.entries,
                            counts = WatchlistFilter.entries.associateWith { 1234 },
                            traktFull = true,
                        ),
                        padding = PaddingValues(top = 24.dp),
                        onOpen = {},
                        actions = WatchlistActions(onStatus = { status = it }),
                    )
                }
            }
        }
        WatchStatus.entries.forEach { next ->
            compose.runOnIdle { status = next }
            repeat(4) {
                compose.onNodeWithTag("grid").performTouchInput { swipeUp() }
                compose.mainClock.advanceTimeBy(FRAMES)
            }
            repeat(4) {
                compose.onNodeWithTag("grid").performTouchInput { swipeDown() }
                compose.mainClock.advanceTimeBy(FRAMES)
            }
        }
        compose.onRoot().captureRoboImage("screenshots/crash_watchlist.png")
    }

    @Test
    fun scheduleHeaderSurvivesScrollingUpAndDown() {
        val today = LocalDate.of(2026, 12, 27)
        val days = (0L until 14L).map(today::plusDays)
        compose.setContent {
            AppFrame {
                val behavior = rememberHeaderScrollBehavior()
                var selected by remember { mutableStateOf(today) }
                Scaffold(
                    modifier = Modifier.nestedScroll(behavior.nestedScrollConnection),
                    containerColor = Color.Transparent,
                    topBar = {
                        ScheduleTopBar("Schedule", {}, behavior, days, selected, days.associateWith { 6 }, {
                            selected =
                                it
                        })
                    },
                ) { padding ->
                    Box(Modifier.fillMaxSize()) {
                        LazyColumn(Modifier.fillMaxSize().testTag("list"), contentPadding = padding) {
                            items((1..60).toList(), key = { it }) { i ->
                                ScheduleRow(
                                    title = "Show $i",
                                    posterUrl = null,
                                    episode = "S1 · E$i",
                                    time = "21:00",
                                    status = "in ${i}h",
                                    shape = groupedShape(i - 1, 60),
                                    onClick = {},
                                )
                            }
                        }
                        SelectedDayDock(behavior, selected, 6)
                    }
                }
            }
        }
        repeat(12) {
            compose.onNodeWithTag("list").performTouchInput { swipeUp() }
            // A few frames in: the corner spring is mid-flight when the direction flips.
            compose.mainClock.advanceTimeBy(SHORT)
            compose.onNodeWithTag("list").performTouchInput { swipeDown() }
            compose.mainClock.advanceTimeBy(SHORT)
        }
        compose.mainClock.advanceTimeBy(FRAMES * 4)
        compose.onRoot().captureRoboImage("screenshots/crash_schedule.png")
    }

    /**
     * The 0.6.22 crash on a phone: a full-width grid item gives the toggle min = max width, and when
     * its buttons don't fit, Material's overflow measured the menu with max < min.
     */
    @Test
    @Config(qualifiers = "w300dp-h700dp-xxhdpi")
    fun listToggleThatDoesNotFitInAGridRow() {
        val statuses = WatchStatus.entries
        compose.setContent {
            AppFrame {
                var selected by remember { mutableIntStateOf(0) }
                LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxSize().testTag("grid")) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        PillToggle(
                            options = statuses.map { "${it.name} 12345" },
                            selectedIndex = selected,
                            onSelect = { selected = it },
                            icons = statuses.map { it.icon() },
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        PillToggle(
                            options = statuses.map { "${it.name} 12345" },
                            selectedIndex = selected,
                            onSelect = { selected = it },
                            fill = true,
                        )
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(FRAMES)
        compose.onRoot().captureRoboImage("screenshots/crash_toggle_overflow.png")
    }

    private companion object {
        const val FRAMES = 400L
        const val SHORT = 120L
    }
}
