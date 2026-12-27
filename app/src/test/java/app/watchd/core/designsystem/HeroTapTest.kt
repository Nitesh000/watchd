package app.watchd.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import app.watchd.core.designsystem.component.HeroCarousel
import app.watchd.core.designsystem.component.HeroItem
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class HeroTapTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `a tap right after a swipe still opens the banner`() {
        val opened = mutableListOf<Int>()
        val items = (0 until 6).map { i -> HeroItem(i, "T$i", null, null, null, { opened += i }) }
        compose.setContent {
            Column { HeroCarousel(items, loading = false, modifier = Modifier.testTag("hero")) }
        }
        compose.waitForIdle()
        val results = mutableListOf<String>()
        for (delay in listOf(100L, 250L, 400L, 600L, 800L, 1000L, 1500L)) {
            compose.mainClock.autoAdvance = false
            compose.onNodeWithTag("hero").performTouchInput { swipeLeft() }
            compose.mainClock.advanceTimeBy(delay)
            opened.clear()
            compose.onNodeWithTag("hero").performTouchInput { click(center) }
            compose.mainClock.advanceTimeBy(500)
            results += "${delay}ms:${opened.size}"
            compose.mainClock.autoAdvance = true
            compose.mainClock.advanceTimeBy(3000)
            compose.waitForIdle()
        }
        // Every tap opens it, however soon after the swipe.
        assertThat(results.all { it.endsWith(":1") }).isTrue()
    }

    @Test fun `a swipe only swipes`() {
        val opened = mutableListOf<Int>()
        val items = (0 until 6).map { i -> HeroItem(i, "T$i", null, null, null, { opened += i }) }
        compose.setContent {
            Column { HeroCarousel(items, loading = false, modifier = Modifier.testTag("hero")) }
        }
        compose.onNodeWithTag("hero").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertThat(opened).isEmpty()
    }
}
