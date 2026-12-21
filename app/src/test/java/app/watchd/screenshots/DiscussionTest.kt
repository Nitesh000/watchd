package app.watchd.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.data.social.ForumComment
import app.watchd.core.data.social.ForumThread
import app.watchd.core.data.social.SPOILER_MARK
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import app.watchd.feature.discussion.CommentCard
import app.watchd.feature.discussion.ReplyingTo
import app.watchd.feature.discussion.ThreadCard
import app.watchd.feature.discussion.ThreadHeader
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** AniList forum threads and comments. Run with: ./gradlew recordRoborazziDebug -Pscreenshots */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class DiscussionTest {
    @get:Rule val compose = createComposeRule()

    private val mika = SocialUser(SocialSource.AniList, "1", "Mika", null)
    private val sam = SocialUser(SocialSource.AniList, "2", "Sam", null)
    private val now = Instant.now()
    private val thread = ForumThread(
        id = 1, title = "Episode 12 discussion", body = "The finale is here. What did you think of the last fight?",
        bodySpoiler = null, user = mika, replies = 148, views = 9_210, likes = 64, liked = true,
        pinned = true, locked = false, createdAt = now.minusSeconds(86_400), activeAt = now.minusSeconds(600),
    )

    @Test
    fun thread() {
        val comment = ForumComment(
            id = 10, user = sam, text = "Best episode of the season. $SPOILER_MARK, I did not see that coming.",
            spoilerText = "full", likes = 12, liked = false,
            createdAt = now.minusSeconds(
                3_600,
            ),
            depth = 0, rootId = 10,
        )
        val reply = comment.copy(
            id = 11,
            user = mika,
            text = "Same, the animation was unreal.",
            spoilerText = null,
            depth = 1,
        )
        compose.setContent {
            AppFrame {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ThreadCard(
                        thread.copy(
                            id = 2,
                            title = "Who is the best character so far?",
                            pinned = false,
                        ),
                        onOpen = {
                        },
                    )
                    ThreadHeader(thread, revealed = false, onReveal = {}, onOpenUser = {}, onLike = {})
                    CommentCard(comment, revealed = false, onReveal = {}, onOpenUser = {}, onLike = {}, onReply = {})
                    CommentCard(reply, revealed = false, onReveal = {}, onOpenUser = {}, onLike = {}, onReply = {})
                    ReplyingTo("Sam", onCancel = {})
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/discussion_thread.png")
    }
}
