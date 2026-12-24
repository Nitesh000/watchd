package app.watchd.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.CatalogItem
import app.watchd.core.designsystem.component.FloatingNavBar
import app.watchd.core.designsystem.component.FloatingNavReservedSpace
import app.watchd.core.designsystem.component.hideOnScroll
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.component.rememberNavScrollBehavior
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The shared scroll behaviour: a browse header with search and the floating nav, before and after
 * scrolling down. Run with: ./gradlew recordRoborazziDebug -Pscreenshots
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class ScrollChromeTest {
    @get:Rule val compose = createComposeRule()

    private val titles = (1..30).map { "Wednesday $it" }

    @Test
    fun headerAndNavHideOnScroll() {
        compose.setContent {
            AppFrame {
                val header = rememberHeaderScrollBehavior()
                val nav = rememberNavScrollBehavior()
                Box(Modifier.fillMaxSize().nestedScroll(nav.nestedScrollConnection)) {
                    Scaffold(
                        modifier = Modifier.nestedScroll(header.nestedScrollConnection),
                        containerColor = Color.Transparent,
                        topBar = {
                            BrowseTopBar(
                                title = "Browse all shows",
                                onBack = {},
                                scrollBehavior = header,
                                onOpenFilters = {},
                                search = "",
                                onSearchChange = {},
                                searchHint = "Search shows",
                            )
                        },
                    ) { padding ->
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = padding.calculateTopPadding(),
                                bottom = FloatingNavReservedSpace + 24.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxSize().testTag("grid"),
                        ) {
                            items(titles) { title ->
                                // Every third title has no poster: the themed fallback, title once.
                                val i = title.substringAfter(' ').toInt()
                                CatalogItem(
                                    title = title,
                                    posterUrl = if (i % 3 == 0) null else "https://image.tmdb.org/t/p/w342/s-$i.jpg",
                                    onClick = {},
                                    subtitle = "2022 · Show",
                                )
                            }
                        }
                    }
                    FloatingNavBar(
                        NAV_ITEMS,
                        selectedIndex = 1,
                        onSelect = {},
                        modifier = Modifier.align(Alignment.BottomCenter).hideOnScroll(nav),
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/scroll_chrome_top.png")
        compose.onNodeWithTag("grid").performTouchInput { swipeUp(startY = centerY + 300f, endY = centerY - 300f) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/scroll_chrome_scrolled.png")
    }
}
