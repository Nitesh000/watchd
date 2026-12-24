package app.watchd.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.data.social.Activity
import app.watchd.core.data.social.ActivityMedia
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import app.watchd.core.designsystem.theme.WatchdTheme
import app.watchd.feature.social.StoriesRow
import app.watchd.feature.social.StoryActions
import app.watchd.feature.social.StoryPage
import app.watchd.feature.social.groupStories
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The stories row above the Community feed, and a media slide and a status slide of the viewer. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class StoriesScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val now = Instant.now()
    private val actions = StoryActions({}, {}, {}, {}, {})

    private fun activity(id: Long, user: String, media: Boolean) = Activity(
        id = id,
        user = SocialUser(SocialSource.AniList, user, user, null),
        text = if (media) null else "Finally caught up. That finale was worth every week of waiting.",
        media = if (media) ActivityMedia(1, "Sousou no Frieren", null, manga = false) else null,
        status = if (media) "watched episode" else null,
        progress = if (media) "12" else null,
        createdAt = now.minusSeconds(id * 1800),
        likes = 14,
        replies = 3,
        liked = id == 1L,
    )

    @Test
    fun stories() {
        val activities = listOf("mika", "ren", "sora", "aoi", "kai").mapIndexed { i, name ->
            activity(i + 1L, name, media = i % 2 == 0)
        }
        compose.setContent {
            WatchdTheme(themeMode = ThemeMode.Dark, dynamicColor = false) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.padding(16.dp)) {
                        StoriesRow(groupStories(activities, setOf(4, 5)), seen = setOf(4, 5), onOpen = {})
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/stories_row.png")
    }

    @Test
    fun mediaSlide() = slide(activity(1, "mika", media = true), "stories_slide_media")

    @Test
    fun statusSlide() = slide(activity(2, "ren", media = false), "stories_slide_status")

    private fun slide(activity: Activity, name: String) {
        compose.setContent {
            WatchdTheme(themeMode = ThemeMode.Dark, dynamicColor = false) {
                StoryPage(activity, count = 3, index = 1, progress = 0.4f, actions = actions, onClose = {
                }, modifier = Modifier.fillMaxSize())
            }
        }
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }
}
