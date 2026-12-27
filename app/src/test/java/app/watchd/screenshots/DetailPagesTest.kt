package app.watchd.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import app.watchd.core.data.animemap.AnimeMapping
import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.model.AnimeDetails
import app.watchd.core.model.MediaType
import app.watchd.core.model.Person
import app.watchd.core.model.TitleDetails
import app.watchd.feature.anime.AnimeActions
import app.watchd.feature.anime.AnimeHero
import app.watchd.feature.anime.animeSections
import app.watchd.feature.title.ListAction
import app.watchd.feature.title.TitleActions
import app.watchd.feature.title.TitleHero
import app.watchd.feature.title.WatchedAction
import app.watchd.feature.title.titleSections
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The top of movie, show and anime pages: hero, the action group and the description. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class DetailPagesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val sample = Fixtures.anime("popular").first()

    private fun title(type: MediaType) = TitleDetails(
        tmdbId = 1,
        type = type,
        title = if (type == MediaType.Movie) "The Long Night Shift" else "Harbour Lights",
        tagline = "Every city has a night it can't forget.",
        overview = "A paramedic on the overnight shift starts noticing the same stranger at every call, " +
            "always just before something goes wrong. As the nights blur together she has to work out " +
            "whether he's causing the emergencies or trying to warn her about them, before the city's " +
            "longest night runs out and the next call is one she can't answer.",
        posterUrl = sample.coverUrl,
        backdropUrl = sample.bannerUrl,
        backdropOriginalUrl = null,
        year = "2026",
        runtimeMinutes = if (type == MediaType.Movie) 145 else null,
        rating = 8.4,
        voteCount = 1200,
        status = null,
        genres = listOf("Science Fiction"),
        keywords = emptyList(),
        seasons = emptyList(),
        genreIds = listOf(878, 28, 12),
        cast = listOf(
            Person(1, "Jenna Ortega", "Wednesday Addams", null),
            Person(2, "Steve Buscemi", "Barry Dort", null),
            Person(3, "Emma Myers", "Enid Sinclair", null),
            Person(4, "Hunter Doohan", "Tyler Galpin", null),
        ),
        crew = emptyList(),
        videos = emptyList(),
        providers = null,
        similar = emptyList(),
        collectionName = null,
        imdbId = null,
    )

    @Test
    fun movie() = page("detail_movie") {
        val details = title(MediaType.Movie)
        LazyColumn(Modifier.fillMaxSize()) {
            item { TitleHero(MediaType.Movie, 1, details.title, details.posterUrl, details.backdropUrl, details) }
            item {
                TitleActions(
                    details,
                    signedIn = true,
                    list = ListAction(WatchStatus.Completed, {}, {}),
                    busy = false,
                    watched = WatchedAction(watched = true, onMark = {}, onUnmark = {}),
                )
            }
            titleSections(details, ratings = null, onOpenTitle = {}, onOpenUrl = {}, onOpenSeason = {})
        }
    }

    @Test
    fun show() = page("detail_show") {
        val details = title(MediaType.Tv)
        LazyColumn(Modifier.fillMaxSize()) {
            item { TitleHero(MediaType.Tv, 2, details.title, details.posterUrl, details.backdropUrl, details) }
            item {
                TitleActions(
                    details,
                    signedIn = true,
                    list = ListAction(WatchStatus.Watching, {}, {}),
                    busy = false,
                    watched = WatchedAction(watched = false, onMark = {}, onUnmark = {}),
                )
            }
            titleSections(details, ratings = null, onOpenTitle = {}, onOpenUrl = {}, onOpenSeason = {})
        }
    }

    @Test
    fun anime() = page("detail_anime") {
        val details = animeDetails()
        LazyColumn(Modifier.fillMaxSize()) {
            item { AnimeHero(details.id, details.title, details.coverUrl, details) }
            item {
                AnimeActions(AnimeMapping(1, null, 1, 0), mappingChecked = true, onEpisodes = {}, onDiscuss = {})
            }
            animeSections(
                details,
                showSpoilerTags = false,
                onToggleSpoilerTags = {},
                onOpenAnime = {},
                onOpenUrl = {},
                onOpenGenre = {},
            )
        }
    }

    private fun animeDetails() = AnimeDetails(
        id = sample.aniListId,
        malId = null,
        title = sample.title,
        romaji = null,
        native = null,
        coverUrl = sample.coverUrl,
        bannerUrl = sample.bannerUrl,
        coverColor = sample.coverColor,
        description = "Grid, an ordinary man stuck in a dead-end life, finds escape in the virtual world of " +
            "Satisfy. When he stumbles on a legendary class, his luck finally turns, but a rare item is " +
            "only the beginning: guilds, rivals and the whole server start to take notice, and Grid has " +
            "to learn that power in Satisfy comes with a price in the real world too.",
        format = sample.format,
        status = "FINISHED",
        episodes = sample.episodes,
        durationMinutes = 24,
        season = null,
        seasonYear = 2024,
        score = sample.score,
        popularity = null,
        genres = sample.genres.take(3),
        tags = emptyList(),
        studio = sample.studio,
        nextEpisode = null,
        nextAiringAt = null,
        scoreDistribution = emptyList(),
        statusDistribution = emptyMap(),
        characters = emptyList(),
        relations = emptyList(),
        recommendations = emptyList(),
        streamingLinks = emptyList(),
        reviews = emptyList(),
        siteUrl = null,
    )

    private fun page(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent { AppFrame { Box { content() } } }
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }
}
