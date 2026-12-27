package app.watchd.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.common.AnimeSeason
import app.watchd.core.common.Season
import app.watchd.core.data.anime.AnimeShelf
import app.watchd.core.data.anime.LibraryItem
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.anime.TrendWindow
import app.watchd.core.data.media.MediaShelf
import app.watchd.core.data.person.PersonSource
import app.watchd.core.data.settings.ContinueFilter
import app.watchd.core.data.settings.ProfileIdentity
import app.watchd.core.data.stats.StatsSummary
import app.watchd.core.data.transfer.TransferProgress
import app.watchd.core.data.transfer.TransferStage
import app.watchd.core.database.UpNextEntity
import app.watchd.core.database.UpcomingEntity
import app.watchd.core.database.WatchlistEntity
import app.watchd.core.designsystem.component.CatalogLayout
import app.watchd.core.designsystem.component.DisplayPrefs
import app.watchd.core.designsystem.component.GenrePills
import app.watchd.core.designsystem.component.PosterTitle
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.component.TagMeter
import app.watchd.core.designsystem.component.WatchdSnackbarHost
import app.watchd.core.designsystem.component.show
import app.watchd.core.designsystem.component.singleActionShapes
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbGenre
import app.watchd.feature.anime.AnimeHome
import app.watchd.feature.anime.AnimeHomeState
import app.watchd.feature.anime.Rail
import app.watchd.feature.continuewatching.ContinueContent
import app.watchd.feature.continuewatching.ContinueUiState
import app.watchd.feature.library.LibraryActions
import app.watchd.feature.library.LibraryContent
import app.watchd.feature.library.LibraryUiState
import app.watchd.feature.movies.MoviesHomeState
import app.watchd.feature.movies.MoviesTvHome
import app.watchd.feature.person.PersonContent
import app.watchd.feature.person.PersonUiState
import app.watchd.feature.profile.ProfileAccount
import app.watchd.feature.profile.ProfileAccounts
import app.watchd.feature.profile.ProfileActions
import app.watchd.feature.profile.ProfileHeader
import app.watchd.feature.profile.StatTiles
import app.watchd.feature.settings.DataActions
import app.watchd.feature.settings.DataJob
import app.watchd.feature.settings.SettingsHomeContent
import app.watchd.feature.settings.dataItems
import app.watchd.feature.share.ShareCard
import app.watchd.feature.share.ShareImages
import app.watchd.feature.share.ShareLabels
import app.watchd.feature.share.ShareTemplate
import app.watchd.feature.share.ShareText
import app.watchd.feature.title.SeriesWatchedButton
import app.watchd.navigation.PersonRoute
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the main screens with real AniList data and sample Movies & TV data.
 * Run with: ./gradlew recordRoborazziDebug -Pscreenshots
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val now = Instant.parse("2026-12-17T19:30:00Z")

    private fun capture(name: String) = compose.onRoot().captureRoboImage("screenshots/$name.png")

    @Test
    fun settingsHome() {
        compose.setContent {
            AppFrame {
                SettingsHomeContent(showAccounts = true, onOpen = {}, onOpenAbout = {}, onBack = {})
            }
        }
        capture("settings_home")
    }

    @Test
    fun dataJob() {
        compose.setContent {
            AppFrame {
                LazyColumn {
                    dataItems(
                        DataActions(export = {}, import = {}),
                        DataJob(R.string.data_import_bingers, TransferProgress(TransferStage.Sending, 3, 8)),
                    )
                }
            }
        }
        capture("data_job")
    }

    @Test
    fun profileHeader() {
        val accounts = ProfileAccounts(
            primary = ProfileAccount(ProfileIdentity.AniList, "Nitesh", "Nitesh", null, null),
            secondary = ProfileAccount(ProfileIdentity.Trakt, "Nitesh Tudu", "nitesh", null, null),
        )
        val summary = StatsSummary(
            totalMinutes = 203_000,
            movies = 412,
            episodes = 12_840,
            thisMonthMinutes = 2_350,
            finishedThisMonth = 3,
            episodesThisMonth = 38,
            monthly = emptyList(),
            yearly = emptyList(),
            years = emptyList(),
        )
        compose.setContent {
            AppFrame {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    ProfileHeader(accounts, onOpenSettings = {}, onChoose = {})
                    ProfileActions(
                        showStats = true,
                        aniListConfigured = true,
                        aniListSignedIn = true,
                        onOpenStats = {},
                        onOpenLibrary = {},
                        onConnectAniList = {},
                    )
                    StatTiles(summary)
                }
            }
        }
        capture("profile_header")
    }

    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    @Test
    fun tags() {
        compose.setContent {
            AppFrame {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    GenrePills(
                        listOf("Action", "Comedy", "Drama", "Sci-Fi", "Horror", "Slice of Life", "Mecha", "Unknown"),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TagMeter("Isekai", 92, spoiler = false, category = "Setting-Universe")
                        TagMeter("Male Protagonist", 88, spoiler = false, category = "Cast-Main Cast")
                        TagMeter("Super Robot", 70, spoiler = false, category = "Theme-Sci-Fi-Mecha")
                        TagMeter("Urban", 61, spoiler = false, category = "Setting-Scene")
                        TagMeter("Band", 55, spoiler = false, category = "Theme-Arts-Music")
                        TagMeter("Tragedy", 40, spoiler = true, category = "Theme-Drama")
                    }
                }
            }
        }
        capture("tags")
    }

    @Test
    fun shareHero() {
        val text = ShareText(
            title = "Severance",
            kicker = "Just finished",
            year = "2022",
            meta = "2022 · Drama",
            genres = listOf("Drama", "Mystery"),
            rating = "7.5",
            ratingValue = 7.5,
            tagline = null,
            credit = null,
            date = "17 Dec 2026",
            statLines = emptyList(),
            brand = "WATCHD",
            labels = ShareLabels("Admit one", "Date", "Score", "Total", "Play"),
        )
        compose.setContent {
            Row(Modifier.size(width = 540.dp, height = 480.dp)) {
                ShareCard(ShareTemplate.Hero, text, ShareImages(null, null, Color(0xFFFF6B35)), Modifier.weight(1f))
                ShareCard(ShareTemplate.Vhs, text, ShareImages(null, null, Color(0xFFFF6B35)), Modifier.weight(1f))
            }
        }
        capture("share_hero")
    }

    @Test
    fun snackbar() {
        val host = SnackbarHostState()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            AppFrame {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) { WatchdSnackbarHost(host) }
            }
            LaunchedEffect(Unit) { host.show("Severance S02E03 marked as watched", SnackbarTone.Success, "Undo") }
        }
        compose.mainClock.advanceTimeBy(1_200)
        capture("snackbar")
    }

    @Test
    fun seriesWatched() {
        compose.setContent {
            var watched by remember { mutableStateOf(false) }
            AppFrame {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    SeriesWatchedButton(
                        watched,
                        busy = false,
                        title = "Severance",
                        onMark = { watched = true },
                        shapes = singleActionShapes(),
                    )
                }
            }
        }
        compose.onNodeWithText("Mark all watched").performClick()
        compose.onNodeWithText("Mark watched").performClick()
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(220)
        compose.onRoot().captureRoboImage("screenshots/series_burst.png")
        compose.mainClock.advanceTimeBy(1_500)
        capture("series_done")
    }

    @Test
    fun animeHome() {
        val shelves = mapOf(
            AnimeShelf.TrendingNow to "trending",
            AnimeShelf.ThisSeason to "season",
            AnimeShelf.NextSeason to "next",
            AnimeShelf.Upcoming to "upcoming",
            AnimeShelf.AllTimePopular to "popular",
            AnimeShelf.TopRated to "top",
            AnimeShelf.TopMovies to "movies",
        ).mapValues { (_, set) -> Rail(Fixtures.anime(set), loading = false) }
        val state = AnimeHomeState(
            season = AnimeSeason(Season.FALL, 2026),
            shelves = shelves,
            topWindow = TrendWindow.Week,
            top = Rail(Fixtures.anime("trending").drop(3).take(10), loading = false),
            airingNext = Rail(loading = false),
            recommended = Rail(Fixtures.anime("top").takeLast(8), loading = false),
        )
        compose.setContent {
            AppFrame(selectedTab = 2) {
                AnimeHome(state, now, { _, _, _ -> }, { _, _, _ -> }, {}, {}, {})
            }
        }
        capture("anime_home")
    }

    @Test
    fun moviesHome() {
        val state = MoviesHomeState(
            type = MediaType.Movie,
            shelves = MediaShelf.forType(MediaType.Movie).associateWith { shelf ->
                Rail(SampleMedia.movies.shuffled(kotlin.random.Random(shelf.ordinal)), loading = false)
            },
            recommended = Rail(SampleMedia.movies.reversed(), loading = false),
            genres = SampleMedia.genres,
        )
        compose.setContent {
            AppFrame(selectedTab = 1) {
                MoviesTvHome(state, {}, {}, { _, _ -> }, { _, _, _ -> }, {}, {})
            }
        }
        capture("movies_home")
    }

    @Test
    fun continueWatching() {
        val state = ContinueUiState(
            signedIn = true,
            firstLoad = false,
            upcoming = SampleMedia.upcoming,
            upNext = SampleMedia.upNext,
            watchlist = SampleMedia.watchlist,
            filter = ContinueFilter.All,
        )
        compose.setContent {
            AppFrame(selectedTab = 0) {
                ContinueContent(state, now, {}, {}, {}, bottomPadding = androidx.compose.ui.unit.Dp(0f), onFilter = {})
            }
        }
        capture("continue")
    }

    @Test
    fun animeHomeOverlayTitles() {
        val state = AnimeHomeState(
            season = AnimeSeason(Season.FALL, 2026),
            shelves = AnimeShelf.entries.associateWith { Rail(Fixtures.anime("season"), loading = false) },
            top = Rail(Fixtures.anime("popular").take(10), loading = false),
            topWindow = TrendWindow.Today,
            airingNext = Rail(loading = false),
        )
        compose.setContent {
            AppFrame(selectedTab = 2, prefs = DisplayPrefs(posterTitle = PosterTitle.Overlay)) {
                AnimeHome(state, now, { _, _, _ -> }, { _, _, _ -> }, {}, {}, {})
            }
        }
        capture("anime_home_overlay_titles")
    }

    @Test
    fun filterSheetContent() {
        compose.setContent {
            AppFrame {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    app.watchd.feature.anime.AnimeFilterPreview()
                }
            }
        }
        capture("anime_filters")
    }

    @Test
    fun listLayout() {
        compose.setContent {
            AppFrame(prefs = DisplayPrefs(layout = CatalogLayout.List)) {
                app.watchd.feature.anime.AnimeGridPreview(Fixtures.anime("top"))
            }
        }
        capture("anime_list_layout")
    }

    @Test
    fun personVoiceActor() {
        val state = PersonUiState(
            route = PersonRoute(PersonSource.AniList.name, 95185, "Kana Hanazawa"),
            details = Fixtures.staff(),
            loading = false,
        )
        compose.setContent {
            AppFrame {
                PersonContent(state, onBack = {}, onOpenCredit = {}, onGroup = {}, onRetry = {})
            }
        }
        capture("person_voice_actor")
    }

    @Test
    @Config(qualifiers = "w411dp-h1600dp-xxhdpi")
    fun personFilmographyTools() {
        val base = PersonUiState(
            route = PersonRoute(PersonSource.AniList.name, 95185, "Kana Hanazawa"),
            details = Fixtures.staff(),
            loading = false,
        )
        var state by mutableStateOf(base)
        compose.setContent {
            AppFrame {
                PersonContent(state, onBack = {}, onOpenCredit = {}, onGroup = {}, onRetry = {})
            }
        }
        capture("person_tools_closed")
        state = base.copy(searchOpen = true, query = "go")
        compose.waitForIdle()
        capture("person_tools_search")
    }

    @Test
    fun aniListLibrary() {
        val statuses = listOf(ListStatus.Current, ListStatus.Current, ListStatus.Current, ListStatus.Planning)
        val items = Fixtures.anime("season").take(12).mapIndexed { i, a ->
            LibraryItem(
                entryId = a.aniListId, mediaId = a.aniListId, type = LibraryType.Anime, title = a.title,
                coverUrl = a.coverUrl, status = statuses[i % statuses.size], progress = 3 + i,
                total = a.episodes ?: 12, score = if (i % 3 == 0) 80 + i else 0, format = a.format, year = 2026,
                siteUrl = null, nextEpisode = null, nextAiringAt = null, updatedAt = 0,
            )
        }
        val state = LibraryUiState(items = mapOf(LibraryType.Anime to items), loading = false)
        compose.setContent {
            AppFrame(selectedTab = 3) {
                LibraryContent(state, LibraryActions({}, {}, {}, {}, {}, {}))
            }
        }
        capture("anilist_lists")
    }
}

/**
 * Sample Movies & TV data. `/screenshots/tmdb.json` (written by `store/fetch_tmdb.py` in the
 * store-graphics workflow, kept out of git) maps each title to its real TMDB poster and backdrop
 * paths; without it the paths are made up and posters draw as gradients.
 */
private object SampleMedia {
    private val tmdb: Map<String, TmdbPaths> by lazy {
        val text = SampleMedia::class.java.getResource("/screenshots/tmdb.json")?.readText() ?: return@lazy emptyMap()
        kotlinx.serialization.json.Json.decodeFromString(text)
    }

    private fun poster(title: String, i: Int) = tmdb[title]?.poster ?: "/sample-$i.jpg"

    private fun backdrop(title: String, i: Int) = tmdb[title]?.backdrop ?: "/sample-$i.jpg"

    private val titles = listOf(
        "Dune: Part Two" to "2024", "Oppenheimer" to "2023", "Past Lives" to "2023", "Interstellar" to "2014",
        "Spider-Man: Across the Spider-Verse" to "2023", "Parasite" to "2019", "The Batman" to "2022",
        "Everything Everywhere All at Once" to "2022", "Arrival" to "2016", "Whiplash" to "2014",
    )
    val movies = titles.mapIndexed { i, (title, year) ->
        MediaItem(
            tmdbId = 1000L + i,
            type = MediaType.Movie,
            title = title,
            posterUrl = "https://image.tmdb.org/t/p/w342${poster(title, i)}",
            backdropUrl = "https://image.tmdb.org/t/p/w1280${backdrop(title, i)}",
            year = year,
            rating = 7.1 + (i % 5) * 0.4,
        )
    }
    val genres = listOf(
        28 to "Action", 12 to "Adventure", 16 to "Animation", 35 to "Comedy", 80 to "Crime", 18 to "Drama",
        14 to "Fantasy", 27 to "Horror", 10749 to "Romance", 878 to "Science Fiction",
    ).map { TmdbGenre(it.first, it.second) }

    private val shows = listOf("Severance", "The Bear", "Shōgun", "Andor", "Slow Horses", "The Last of Us")
    val upNext = shows.mapIndexed { i, show ->
        UpNextEntity(
            showTraktId = 10L + i, showTitle = show, showTmdbId = 200L + i, showSlug = null,
            posterPath = poster(show, 100 + i), episodeTraktId = 500L + i, season = 2, number = 3 + i,
            episodeTitle = listOf(
                "Hello, Ms. Cobel",
                "Forks",
                "Ladies",
                "One Way Out",
                "Hello Goodbye",
                "Long Long Time",
            )[i],
            firstAired = "2026-12-0${i + 1}T01:00:00Z", lastWatchedAt = "2026-12-1${i}T20:00:00Z",
            aired = 10, completed = 2 + i,
        )
    }
    val upcoming = shows.take(4).mapIndexed { i, show ->
        UpcomingEntity(
            episodeTraktId = 900L + i, showTraktId = 10L + i, showTitle = show, showTmdbId = 200L + i,
            posterPath = poster(show, 100 + i), season = 2, number = 8 + i, episodeTitle = null,
            firstAired = "2026-12-${18 + i}T02:00:00Z",
        )
    }
    val watchlist = titles.take(6).mapIndexed { i, (title, year) ->
        WatchlistEntity("movie", 70L + i, title, year.toInt(), 1000L + i, poster(title, i), null)
    }
}

@kotlinx.serialization.Serializable
private data class TmdbPaths(val poster: String? = null, val backdrop: String? = null)
