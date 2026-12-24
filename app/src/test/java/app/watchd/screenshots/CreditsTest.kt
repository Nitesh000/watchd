package app.watchd.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.anime.ListEntry
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.comments.Comment
import app.watchd.core.data.comments.CommentTarget
import app.watchd.core.data.credits.CompanyProfile
import app.watchd.core.designsystem.component.GenrePills
import app.watchd.core.designsystem.component.TagMeter
import app.watchd.core.model.Company
import app.watchd.core.model.CompanyKind
import app.watchd.core.model.Person
import app.watchd.feature.anime.ProgressStepper
import app.watchd.feature.comments.CommentActions
import app.watchd.feature.comments.CommentsUiState
import app.watchd.feature.comments.commentsSection
import app.watchd.feature.credits.CompanyHeader
import app.watchd.feature.credits.MadeBy
import app.watchd.feature.credits.ReportSubject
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
@OptIn(ExperimentalLayoutApi::class)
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
            Company(5, "Northwind", CompanyKind.TmdbCompany, STUDIO_LOGO),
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
            AppFrame {
                Box {
                    LazyColumn(Modifier.fillMaxSize()) {
                        item {
                            MadeBy(
                                people,
                                companies,
                                onOpenPerson = {},
                                onOpenCompany = {},
                                report = ReportSubject("Frieren", R.string.report_source_anilist, "https://anilist.co"),
                            )
                        }
                        commentsSection(
                            CommentsUiState(
                                available = true,
                                target = CommentTarget.Movie(1),
                                watched = true,
                                comments = comments,
                            ),
                            CommentActions({}, {}, {}, {}, {}, {}, {}, {}, onOpenMention = {}),
                        )
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/credits_mentions.png")
    }

    @Test
    fun companyHeader() {
        val profile = CompanyProfile(
            name = "Northwind Pictures",
            logoUrl = STUDIO_LOGO,
            description = "Northwind Pictures is an independent film studio founded in 1987, known for " +
                "character-driven dramas and a long run of festival favourites. It also produces animated " +
                "features with partner studios across Europe and Japan, and distributes its catalogue worldwide.",
            headquarters = "Burbank, California, United States",
            country = "US",
            homepage = "https://example.com",
            parent = Company(9, "Acme Media", CompanyKind.TmdbCompany, PARENT_LOGO),
            favourites = null,
            animationStudio = false,
            sourceUrl = "https://www.themoviedb.org/company/1",
        )
        val studio = profile.copy(
            name = "MADHOUSE",
            logoUrl = null,
            description = null,
            headquarters = null,
            country = null,
            homepage = null,
            parent = null,
            favourites = 18_432,
            animationStudio = true,
        )
        compose.setContent {
            AppFrame {
                Box {
                    Column(Modifier.padding(16.dp)) {
                        CompanyHeader(profile, CompanyKind.TmdbCompany, onOpenCompany = {})
                        CompanyHeader(studio, CompanyKind.AniListStudio, onOpenCompany = {})
                        CompanyHeader(null, CompanyKind.TmdbNetwork, onOpenCompany = {})
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/company_header.png")
    }

    @Test
    fun tappableTagsAndProgress() {
        compose.setContent {
            AppFrame {
                Box {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Box(Modifier.padding(16.dp)) {
                                ProgressStepper(
                                    ListEntry(1, 1, ListStatus.Completed, progress = 26, score = 0, total = 26),
                                    saving = false,
                                    onChange = {},
                                    onSet = {},
                                )
                            }
                        }
                        GenrePills(listOf("Action", "Adventure", "Drama"), onClick = {})
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("Urban Fantasy" to 93, "Shounen" to 92, "Curses" to 90, "Super Power" to 88)
                                .forEach { (name, rank) -> TagMeter(name, rank, spoiler = false, onClick = {}) }
                        }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/tags_progress.png")
    }

    private companion object {
        const val STUDIO_LOGO = "https://image.tmdb.org/t/p/w300/sample-studio.png"
        const val PARENT_LOGO = "https://image.tmdb.org/t/p/w185/sample-parent.png"
    }
}
