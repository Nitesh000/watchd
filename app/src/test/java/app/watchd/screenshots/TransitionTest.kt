package app.watchd.screenshots

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import app.watchd.core.data.settings.ThemeMode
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

@Serializable internal data object TransitionBelow

@Serializable internal data object TransitionAbove

/** Frames of the app's push and back transitions, with the same specs and page wrapper as the NavHost. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class TransitionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun pushAndBack() {
        lateinit var nav: NavHostController
        compose.setContent { Host { nav = it } }
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { nav.navigate(TransitionAbove) }
        frames("push")
        compose.runOnUiThread { nav.popBackStack() }
        frames("back")
    }

    /** A predictive back swipe from the left edge: frames mid-gesture, then after letting go. */
    @Test
    fun backGesture() {
        lateinit var nav: NavHostController
        compose.setContent { Host { nav = it } }
        compose.runOnUiThread { nav.navigate(TransitionAbove) }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        val dispatcher = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread { dispatcher.dispatchOnBackStarted(back(0f)) }
        compose.mainClock.advanceTimeBy(FRAME_MS)
        GESTURE.forEach { progress ->
            compose.runOnUiThread { dispatcher.dispatchOnBackProgressed(back(progress)) }
            compose.mainClock.advanceTimeBy(FRAME_MS * 3)
            compose.onRoot().captureRoboImage("screenshots/gesture_${(progress * 100).toInt()}.png")
        }
        compose.runOnUiThread { dispatcher.onBackPressed() }
        var t = 0L
        listOf(32L, 80L, 140L, 240L).forEach { at ->
            compose.mainClock.advanceTimeBy(at - t)
            t = at
            compose.onRoot().captureRoboImage("screenshots/gesture_release_$at.png")
        }
    }

    private fun back(progress: Float) = BackEventCompat(
        touchX = 40f + progress * 600f,
        touchY = 1200f,
        progress = progress,
        swipeEdge = BackEventCompat.EDGE_LEFT,
    )

    private fun frames(name: String) {
        compose.mainClock.advanceTimeByFrame()
        var t = 0L
        FRAME_TIMES.forEach { at ->
            compose.mainClock.advanceTimeBy(at - t)
            t = at
            compose.onRoot().captureRoboImage("screenshots/transition_${name}_$at.png")
        }
    }

    private companion object {
        val FRAME_TIMES = listOf(0L, 80L, 160L, 240L, 330L, 480L)
        val GESTURE = listOf(0.1f, 0.3f, 0.5f, 0.8f)
        const val FRAME_MS = 16L
    }
}

/** The app's NavHost setup with two sample pages. */
@androidx.compose.runtime.Composable
private fun Host(onNav: (NavHostController) -> Unit) {
    WatchdTheme(themeMode = ThemeMode.Dark, dynamicColor = false) {
        val nav = rememberNavController()
        onNav(nav)
        NavHost(
            navController = nav,
            startDestination = TransitionBelow,
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
            enterTransition = enter,
            exitTransition = exit,
            popEnterTransition = popEnter,
            popExitTransition = popExit,
            predictivePopEnterTransition = predictivePopEnter,
            predictivePopExitTransition = predictivePopExit,
        ) {
            destination<TransitionBelow> { Page("Profile", MaterialTheme.colorScheme.primary) }
            destination<TransitionAbove> { Page("Stats", MaterialTheme.colorScheme.tertiary) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.compose.runtime.Composable
private fun Page(title: String, accent: Color) {
    Scaffold(containerColor = Color.Transparent, topBar = { TopAppBar(title = { Text(title) }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("$title page", style = MaterialTheme.typography.headlineMedium, color = accent)
            repeat(8) { Text("Row ${it + 1} of the $title page", style = MaterialTheme.typography.bodyLarge) }
        }
    }
}
