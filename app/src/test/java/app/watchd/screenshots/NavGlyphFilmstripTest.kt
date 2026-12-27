package app.watchd.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.designsystem.component.NavGlyphIcon
import app.watchd.core.designsystem.icon.NavGlyph
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The bottom bar's icons part way through their selection animations, big, one row per moment. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w480dp-h200dp-xxhdpi", application = android.app.Application::class)
class NavGlyphFilmstripTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun filmstrip() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            AppFrame {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    NavGlyph.entries.forEach { glyph ->
                        NavGlyphIcon(
                            glyph = glyph,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            contentDescription = glyph.name,
                            animate = true,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                .padding(12.dp)
                                .size(80.dp),
                        )
                    }
                }
            }
        }
        var at = 0L
        listOf(16L, 60L, 110L, 170L, 250L, 400L, 900L).forEach { t ->
            compose.mainClock.advanceTimeBy(t - at)
            at = t
            compose.onRoot().captureRoboImage("screenshots/nav_glyph_$t.png")
        }
    }
}
