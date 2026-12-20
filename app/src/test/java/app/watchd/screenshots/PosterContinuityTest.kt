package app.watchd.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.designsystem.component.LocalSharedTransitionScope
import app.watchd.core.designsystem.component.POSTER_ASPECT_RATIO
import app.watchd.core.designsystem.component.claimedSharedKey
import app.watchd.core.designsystem.component.posterKey
import app.watchd.core.designsystem.component.sharedElementModifier
import app.watchd.core.designsystem.component.sharedPoster
import app.watchd.core.designsystem.theme.WatchdTheme
import app.watchd.navigation.destination
import app.watchd.navigation.enter
import app.watchd.navigation.exit
import app.watchd.navigation.popEnter
import app.watchd.navigation.popExit
import app.watchd.navigation.predictivePopEnter
import app.watchd.navigation.predictivePopExit
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.Serializable
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@Serializable internal data object ContinuityRails

@Serializable internal data object ContinuityTitle

/**
 * One title in two rails: tapping it in the second rail must fly that exact poster into the title
 * page (and back), not the copy in the first rail.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class PosterContinuityTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun posterFliesFromTheRailItWasTappedIn() {
        lateinit var nav: NavHostController
        compose.setContent { Host { nav = it } }
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("poster-b").performClick()
        frames("open")
        compose.runOnUiThread { nav.popBackStack() }
        frames("back")
    }

    private fun frames(name: String) {
        compose.mainClock.advanceTimeByFrame()
        var t = 0L
        listOf(0L, 120L, 240L, 480L).forEach { at ->
            compose.mainClock.advanceTimeBy(at - t)
            t = at
            compose.onRoot().captureRoboImage("screenshots/continuity_${name}_$at.png")
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Host(onNav: (NavHostController) -> Unit) {
    WatchdTheme(themeMode = ThemeMode.Dark, dynamicColor = false) {
        val nav = rememberNavController()
        onNav(nav)
        SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                NavHost(
                    navController = nav,
                    startDestination = ContinuityRails,
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                    enterTransition = enter,
                    exitTransition = exit,
                    popEnterTransition = popEnter,
                    popExitTransition = popExit,
                    predictivePopEnterTransition = predictivePopEnter,
                    predictivePopExitTransition = predictivePopExit,
                ) {
                    destination<ContinuityRails> { Rails { nav.navigate(ContinuityTitle) } }
                    destination<ContinuityTitle> { TitlePage() }
                }
            }
        }
    }
}

private val Art = Brush.linearGradient(listOf(Color(0xFFFF6A3D), Color(0xFF8B5CF6)))
private const val KEY_ID = 42L

@Composable
private fun Rails(open: () -> Unit) {
    Column(Modifier.statusBarsPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        listOf("a", "b").forEach { rail ->
            Text("Rail $rail", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val shared = sharedPoster(posterKey("Movie", KEY_ID), rail)
                Surface(
                    onClick = { shared.click(open) },
                    shape = MaterialTheme.shapes.large,
                    modifier = shared.modifier.width(110.dp).aspectRatio(POSTER_ASPECT_RATIO).testTag("poster-$rail"),
                ) { Column(Modifier.fillMaxSize().background(Art)) {} }
                repeat(2) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.width(110.dp).aspectRatio(POSTER_ASPECT_RATIO),
                    ) {}
                }
            }
        }
    }
}

@Composable
private fun TitlePage() {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().height(220.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {}
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(
                shape = MaterialTheme.shapes.large,
                modifier = sharedElementModifier(claimedSharedKey(posterKey("Movie", KEY_ID)))
                    .width(140.dp)
                    .aspectRatio(POSTER_ASPECT_RATIO),
            ) { Column(Modifier.fillMaxSize().background(Art)) {} }
            Text("A title", style = MaterialTheme.typography.headlineSmall)
        }
    }
}
