package app.watchd.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.designsystem.theme.WatchdTheme
import app.watchd.core.model.AnimeCharacter
import app.watchd.core.model.AnimeDetails
import app.watchd.core.model.AnimeRef
import app.watchd.core.model.RecommendationVote
import app.watchd.feature.anime.animeSections
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Character hearts and recommendation votes on an anime page, signed in. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class AnimeVotesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun votes() {
        val characters = listOf("Frieren", "Fern", "Stark", "Himmel").mapIndexed { i, name ->
            AnimeCharacter(
                i.toLong(),
                name,
                "MAIN",
                null,
                "Voice $i",
                null,
                voiceActorId = i.toLong(),
                favourite =
                i == 1,
            )
        }
        val recs = listOf("Mushishi", "Natsume", "Violet Evergarden").mapIndexed { i, title ->
            AnimeRef(i + 10L, title, null, "TV", null, vote = RecommendationVote(1229 - i * 300, listOf(1, 0, -1)[i]))
        }
        val details = AnimeDetails(
            id = 1, malId = null, title = "Frieren", romaji = null, native = null, coverUrl = null, bannerUrl = null,
            coverColor = null, description = null, format = "TV", status = null, episodes = 28, durationMinutes = 24,
            season = null, seasonYear = null, score = null, popularity = null, genres = emptyList(), tags = emptyList(),
            studio = null, nextEpisode = null, nextAiringAt = null, scoreDistribution = emptyList(),
            statusDistribution = emptyMap(), characters = characters, relations = emptyList(), recommendations = recs,
            streamingLinks = emptyList(), reviews = emptyList(), siteUrl = null,
        )
        compose.setContent {
            WatchdTheme(themeMode = ThemeMode.Dark, dynamicColor = false) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    LazyColumn {
                        animeSections(
                            details = details,
                            showSpoilerTags = false,
                            onToggleSpoilerTags = {},
                            onOpenAnime = {},
                            onOpenUrl = {},
                            onOpenGenre = {},
                            onToggleFavourite = {},
                            onRateRecommendation = { _, _ -> },
                        )
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/anime_votes.png")
    }
}
