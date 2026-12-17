package app.watchd.screenshots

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
import androidx.compose.ui.test.junit4.createComposeRule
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
    @get:Rule val compose = createComposeRule()

    @Test
    fun pushAndBack() {
        lateinit var nav: NavHostController
        compose.setContent {
            WatchdTheme(themeMode = ThemeMode.Dark, dynamicColor = false) {
                nav = rememberNavController()
                NavHost(
                    navController = nav,
                    startDestination = TransitionBelow,
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                    enterTransition = enter,
                    exitTransition = exit,
                    popEnterTransition = popEnter,
                    popExitTransition = popExit,
                ) {
                    destination<TransitionBelow> { Page("Profile", MaterialTheme.colorScheme.primary) }
                    destination<TransitionAbove> { Page("Stats", MaterialTheme.colorScheme.tertiary) }
                }
            }
        }
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { nav.navigate(TransitionAbove) }
        frames("push")
        compose.runOnUiThread { nav.popBackStack() }
        frames("back")
    }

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
