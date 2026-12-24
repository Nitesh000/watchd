package app.watchd.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import app.watchd.core.data.comments.Comment
import app.watchd.core.data.comments.CommentTarget
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.designsystem.theme.WatchdTheme
import app.watchd.core.model.Company
import app.watchd.core.model.CompanyKind
import app.watchd.core.model.Person
import app.watchd.feature.comments.CommentActions
import app.watchd.feature.comments.CommentsUiState
import app.watchd.feature.comments.commentsSection
import app.watchd.feature.credits.MadeBy
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** "Made by" on a title page, and replies whose @names read as tags. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class CreditsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun madeByAndMentions() {
        val people = listOf(
            Person(1, "Keiichiro Saito", "Director", null),
            Person(2, "Tomohiro Suzuki", "Series Composition", null),
            Person(3, "Reiko Nagasawa", "Character Design", null),
            Person(4, "Evan Call", "Music", null),
        )
        val companies = listOf(
            Company(1, "MADHOUSE", CompanyKind.AniListStudio, role = "studio"),
            Company(2, "Toho", CompanyKind.AniListStudio, role = "producer"),
            Company(3, "Aniplex", CompanyKind.AniListStudio, role = "producer"),
            Company(4, "HBO", CompanyKind.TmdbNetwork),
        )
        val comments = listOf(
            "@ale2000 attention span of a peanut",
            "@MaxineSinclair I liked the movie but it's not that deep.",
        ).mapIndexed { i, text ->
            Comment(
                id = i.toLong(), parentId = null, createdAt = "2026-06-06T01:56:00Z", text = text, spoiler = false,
                review = false, likes = 11 - i, replies = 0, username = listOf("Danyy", "The_Argentinian")[i],
                displayName = null, avatarUrl = null, userRating = if (i == 0) 10 else null,
            )
        }
        compose.setContent {
            WatchdTheme(themeMode = ThemeMode.Dark, dynamicColor = false) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    LazyColumn(Modifier.fillMaxSize()) {
                        item { MadeBy(people, companies, onOpenPerson = {}, onOpenCompany = {}) }
                        commentsSection(
                            CommentsUiState(available = true, target = CommentTarget.Movie(1), watched = true, comments = comments),
                            CommentActions({}, {}, {}, {}, {}, {}, {}, {}, onOpenMention = {}),
                        )
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/credits_mentions.png")
    }
}
