package app.watchd.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.data.social.Activity
import app.watchd.core.data.social.ActivityMedia
import app.watchd.core.data.social.Reply
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import app.watchd.core.data.social.UserProfile
import app.watchd.core.data.social.UserStats
import app.watchd.feature.social.ActivityCard
import app.watchd.feature.social.Composer
import app.watchd.feature.social.ReplyCard
import app.watchd.feature.social.UserHeader
import app.watchd.feature.social.UserRow
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Profiles, the feed and replies. Run with: ./gradlew recordRoborazziDebug -Pscreenshots */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class SocialTest {
    @get:Rule val compose = createComposeRule()

    private val mika = SocialUser(SocialSource.AniList, "1", "Mika", null)
    private val now = Instant.now()

    @Test
    fun profileHeader() {
        val profile = UserProfile(
            user = mika,
            bannerUrl = null,
            about = "Slice of life and mecha. Rewatching everything by Kyoto Animation this winter.",
            following = false,
            followsYou = true,
            isMe = false,
            stats = UserStats(episodes = 4120, minutes = 98_000, anime = 312, manga = 40, chapters = 2210),
        )
        compose.setContent {
            AppFrame {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    UserHeader(profile, canFollow = true, followBusy = false, onToggleFollow = {}, onOpenPeople = {})
                    UserRow(SocialUser(SocialSource.Trakt, "sam", "Sam", null, isPrivate = true), onClick = {})
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/social_profile.png")
    }

    @Test
    fun feed() {
        val text = "Finally started Frieren. Why did nobody warn me about episode 1?"
        val status = Activity(1, mika, text, null, null, null, now, likes = 12, replies = 3, liked = true)
        val update = Activity(
            id = 2,
            user = SocialUser(SocialSource.AniList, "2", "Ren", null),
            text = null,
            media = ActivityMedia(
                154587,
                "Sousou no Frieren",
                "https://s4.anilist.co/file/anilistcdn/media/anime/cover/medium/bx154587-qQTzQnEJJ3oB.jpg",
                manga = false,
            ),
            status = "watched episode",
            progress = "5 - 7",
            createdAt = now.minusSeconds(7200),
            likes = 4,
            replies = 0,
            liked = false,
        )
        val reply =
            Reply(
                3,
                SocialUser(SocialSource.AniList, "3", "Aoi", null),
                "Episode 1 hits hard, enjoy it.",
                now,
                2,
                false,
            )
        compose.setContent {
            AppFrame {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Composer(hint = "What are you watching?", sending = false, onSend = {})
                    ActivityCard(status, onOpenUser = {}, onOpenMedia = {}, onLike = {}, onOpen = {})
                    ActivityCard(update, onOpenUser = {}, onOpenMedia = {}, onLike = {}, onOpen = {})
                    ReplyCard(reply, onOpenUser = {}, onLike = {})
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/social_feed.png")
    }
}
