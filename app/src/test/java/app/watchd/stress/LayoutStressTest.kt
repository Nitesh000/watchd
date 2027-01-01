package app.watchd.stress

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.designsystem.component.DisplayPrefs
import app.watchd.core.designsystem.component.FloatingNavBar
import app.watchd.core.designsystem.component.FloatingNavItem
import app.watchd.core.designsystem.component.LocalDisplayPrefs
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.ToggleWidth
import app.watchd.core.designsystem.icon.NavGlyph
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.theme.WatchdTheme
import app.watchd.core.model.MediaType
import app.watchd.core.model.TitleDetails
import app.watchd.core.network.anilist.AniStatsRoot
import app.watchd.core.network.anilist.AniTypeStats
import app.watchd.feature.lists.icon
import app.watchd.feature.stats.Stat
import app.watchd.feature.stats.StatGrid
import app.watchd.feature.stats.StatHero
import app.watchd.feature.stats.StatsActions
import app.watchd.feature.stats.StatsBody
import app.watchd.feature.stats.StatsUiState
import app.watchd.feature.title.ListAction
import app.watchd.feature.title.TitleActions
import app.watchd.feature.title.WatchedAction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Runs with every build (unlike the screenshot tests). Shared controls are laid out at every
 * phone width we might meet, at large text, with tiny and huge numbers and in both toggle-width
 * modes, then tapped through,
 * so a layout that throws (min above max, a negative corner, a repeated key) fails here instead
 * of on someone's phone. When a crash comes in, add the control and the case that broke it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w700dp-h900dp-xxhdpi", application = android.app.Application::class)
class LayoutStressTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val widths = listOf(280, 320, 360, 411, 600)
    private val fontScales = listOf(1f, 1.3f, 2f)
    private val counts = listOf(0, 7, 312, 99_999)

    private var width by mutableIntStateOf(widths.first())
    private var fontScale by mutableStateOf(fontScales.first())
    private var count by mutableIntStateOf(counts.first())
    private var selected by mutableIntStateOf(0)

    private var toggleWidth by mutableStateOf(ToggleWidth.Steady)

    private data class Case(val mode: ToggleWidth, val width: Int, val fontScale: Float, val count: Int)

    private val cases = ToggleWidth.entries.flatMap { mode ->
        widths.flatMap { w -> fontScales.flatMap { scale -> counts.map { n -> Case(mode, w, scale, n) } } }
    }

    private fun stress(content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            WatchdTheme(themeMode = ThemeMode.Dark, dynamicColor = false) {
                val base = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(base.density, fontScale),
                    LocalDisplayPrefs provides DisplayPrefs(toggleWidth = toggleWidth),
                ) {
                    Box(Modifier.requiredWidth(width.dp)) { content() }
                }
            }
        }
        for (case in cases) {
            toggleWidth = case.mode
            width = case.width
            fontScale = case.fontScale
            count = case.count
            // Every option selected in turn, mid-spring as well as settled.
            for (i in 0 until OPTIONS) {
                selected = i
                compose.mainClock.advanceTimeBy(MID_SPRING_MS)
            }
            compose.mainClock.advanceTimeBy(SETTLE_MS)
        }
    }

    @Test fun listTogglesInGridsAndRows() = stress {
        val statuses = WatchStatus.entries
        val labels = statuses.map { "${it.name} $count" }
        LazyVerticalGrid(GridCells.Fixed(3), Modifier.height(400.dp)) {
            // A full-span grid item hands its child an exact width: the 0.6.22 crash.
            item(span = { GridItemSpan(maxLineSpan) }) {
                PillToggle(labels, selected, { selected = it }, icons = statuses.map { it.icon() })
            }
            item(span = { GridItemSpan(maxLineSpan) }) { PillToggle(labels, selected, { selected = it }, fill = true) }
            item(span = { GridItemSpan(maxLineSpan) }) { PillToggle(labels, selected, { selected = it }) }
            item(span = { GridItemSpan(maxLineSpan) }) {
                PillToggle(labels, selected, {
                    selected = it
                }, Modifier.fillMaxWidth(), icons = statuses.map { it.icon() })
            }
        }
    }

    @Test fun titleActionsForEveryList() = stress {
        Column {
            (listOf<WatchStatus?>(null) + WatchStatus.entries).forEach { status ->
                TitleActions(
                    show,
                    signedIn = true,
                    list = ListAction(status, {}, {}),
                    busy = count == 0,
                    watched = WatchedAction(watched = status == WatchStatus.Completed, onMark = {}, onUnmark = {}),
                )
            }
        }
    }

    @Test fun bottomBarSwitchingTabs() = stress {
        val items = listOf(
            FloatingNavItem("Continue $count", Symbols.PlayCircle, Symbols.PlayCircleFilled, NavGlyph.Play),
            FloatingNavItem("Movies & TV", Symbols.PlayCircle, Symbols.PlayCircleFilled, NavGlyph.Television),
            FloatingNavItem("Anime", Symbols.PlayCircle, Symbols.PlayCircleFilled, NavGlyph.Tomoe),
            FloatingNavItem("Profile", Symbols.AccountCircle, Symbols.AccountCircleFilled, NavGlyph.Person),
        )
        FloatingNavBar(items, selected % items.size, { selected = it })
    }

    @Test fun statTilesWithHugeNumbers() = stress {
        Column {
            StatHero("Days of anime", "$count.5", caption = "$count hours")
            StatGrid((0..selected).map { Stat("Episodes watched this year", "${count * 1000L}") })
            StatsBody(
                StatsUiState(signedIn = false, aniList = AniStatsRoot(anime = AniTypeStats(count = count))),
                aniListSignedIn = true,
                actions = StatsActions(),
            )
        }
    }

    private val show = TitleDetails(
        tmdbId = 1, type = MediaType.Tv, title = "The Mentalist", tagline = null, overview = null,
        posterUrl = null, backdropUrl = null, backdropOriginalUrl = null, year = "2008", runtimeMinutes = null,
        rating = 8.4, voteCount = 1, status = null, genres = emptyList(), keywords = emptyList(),
        seasons = emptyList(), genreIds = emptyList(), cast = emptyList(), crew = emptyList(),
        videos = emptyList(), providers = null, similar = emptyList(), collectionName = null, imdbId = null,
    )

    private companion object {
        const val OPTIONS = 5
        const val MID_SPRING_MS = 48L
        const val SETTLE_MS = 600L
    }
}
