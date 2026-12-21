package app.watchd.screenshots

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.feature.share.ShareCard
import app.watchd.feature.share.ShareImages
import app.watchd.feature.share.ShareLabels
import app.watchd.feature.share.ShareTemplate
import app.watchd.feature.share.ShareText
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every share template with a long title, at story and square size. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1440dp-h1920dp-mdpi", application = android.app.Application::class)
class ShareTemplatesTest {
    @get:Rule val compose = createComposeRule()

    private val text = ShareText(
        title = "The Lord of the Rings: The Return of the King",
        kicker = "Just finished",
        year = "2003",
        meta = "2003 · 3h 21m · Adventure",
        genres = listOf("Adventure", "Fantasy", "Action"),
        rating = "8.9",
        ratingValue = 8.9,
        tagline = "The eye of the enemy is moving.",
        credit = "Peter Jackson",
        date = "21 Dec 2026",
        statLines = listOf("Runtime" to "3h 21m", "Rating" to "8.9", "Year" to "2003"),
        brand = "WATCHD",
        labels = ShareLabels("Admit one", "Date", "Score", "Total", "Play"),
    )

    private fun bitmap(w: Int, h: Int, a: Int, b: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply {
            shader =
                LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), a, b, Shader.TileMode.CLAMP)
        }
        Canvas(bmp).drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        return bmp
    }

    private fun render(templates: List<ShareTemplate>, height: Int, name: String) {
        val images = ShareImages(
            poster = bitmap(200, 300, 0xFF3A7BD5.toInt(), 0xFF00D2FF.toInt()),
            backdrop = bitmap(640, 360, 0xFF5B2C6F.toInt(), 0xFFE67E22.toInt()),
            accent = Color(0xFFFF6B35),
        )
        compose.setContent {
            Row {
                templates.forEach { ShareCard(it, text, images, Modifier.size(360.dp, height.dp)) }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    private val all = ShareTemplate.entries

    @Test fun story1() = render(all.subList(0, 4), 640, "share_story_1")

    @Test fun story2() = render(all.subList(4, 8), 640, "share_story_2")

    @Test fun story3() = render(all.subList(8, 12), 640, "share_story_3")

    @Test fun square1() = render(all.subList(0, 4), 360, "share_square_1")

    @Test fun square2() = render(all.subList(4, 8), 360, "share_square_2")

    @Test fun square3() = render(all.subList(8, 12), 360, "share_square_3")
}
