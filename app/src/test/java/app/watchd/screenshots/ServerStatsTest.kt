package app.watchd.screenshots

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import app.watchd.core.data.history.TYPE_EPISODE
import app.watchd.core.data.history.TYPE_MOVIE
import app.watchd.core.data.stats.WatchStats
import app.watchd.core.database.HistoryEntity
import app.watchd.core.network.anilist.AniFormatStat
import app.watchd.core.network.anilist.AniGenreStat
import app.watchd.core.network.anilist.AniNamed
import app.watchd.core.network.anilist.AniScoreStat
import app.watchd.core.network.anilist.AniStaffName
import app.watchd.core.network.anilist.AniStatPerson
import app.watchd.core.network.anilist.AniStatsRoot
import app.watchd.core.network.anilist.AniStudioStat
import app.watchd.core.network.anilist.AniTypeStats
import app.watchd.core.network.anilist.AniVoiceActorStat
import app.watchd.core.network.anilist.AniYearStat
import app.watchd.feature.stats.StatsActions
import app.watchd.feature.stats.StatsBody
import app.watchd.feature.stats.StatsUiState
import app.watchd.feature.stats.animeStats
import app.watchd.feature.stats.ratingsChart
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Stats from Trakt and AniList. Run with: ./gradlew recordRoborazziDebug -Pscreenshots */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h1800dp-xxhdpi", application = android.app.Application::class)
class ServerStatsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun serverStats() {
        val anime = AniTypeStats(
            count = 312,
            meanScore = 74.6,
            minutesWatched = 98_000,
            episodesWatched = 4120,
            genres = listOf("Action" to 140, "Comedy" to 120, "Drama" to 96, "Slice of Life" to 70, "Fantasy" to 66)
                .map { AniGenreStat(it.first, it.second) },
            formats = listOf("TV" to 240, "MOVIE" to 40, "TV_SHORT" to 18, "ONA" to 14).map {
                AniFormatStat(it.first, it.second)
            },
            scores = (5..10).map { AniScoreStat(it * 10, (it - 4) * (11 - it) * 3) },
            releaseYears = (2012..2026).map { AniYearStat(it, (it % 7) + 4) },
            studios = listOf("MAPPA" to 22, "Kyoto Animation" to 18, "Bones" to 15).map {
                AniStudioStat(AniNamed(0, it.first), it.second)
            },
            voiceActors = listOf("Kana Hanazawa" to 31, "Yuuki Kaji" to 28, "Saori Hayami" to 22).mapIndexed { i, p ->
                AniVoiceActorStat(AniStatPerson(i.toLong(), AniStaffName(userPreferred = p.first)), p.second)
            },
        )
        compose.setContent {
            AppFrame {
                LazyColumn {
                    ratingsChart(listOf(0, 1, 2, 3, 8, 14, 22, 30, 12, 6))
                    animeStats(anime, onOpenPerson = {})
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/server_stats.png")
    }

    /** The whole page, at the sizes one real account has: nothing may end in "…". */
    @Test fun statsPageMoviesTv() = page("stats_page_trakt", tab = 0)

    @Test fun statsPageAnime() = page("stats_page_anime", tab = 1)

    private fun page(name: String, tab: Int) {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 20)
        val plays = (0 until 2400).map { i ->
            val movie = i % 9 == 0
            HistoryEntity(
                id = i.toLong(),
                watchedAt = today.minusDays((i % 900).toLong()).atStartOfDay(zone).toInstant().toEpochMilli(),
                type = if (movie) TYPE_MOVIE else TYPE_EPISODE,
                traktId = (i % 60).toLong(),
                tmdbId = (i % 60).toLong(),
                imdbId = null,
                title = "Show ${i % 60}",
                year = 2020,
                season = if (movie) null else 1,
                episode = if (movie) null else i,
                runtimeMinutes = if (movie) 118 else 44,
                genres = "drama,comedy",
            )
        }
        val anime = AniTypeStats(
            count = 612,
            meanScore = 71.5,
            minutesWatched = 222_060,
            episodesWatched = 9_612,
            genres = listOf("Action" to 332, "Fantasy" to 309, "Romance" to 290, "Comedy" to 286)
                .map { AniGenreStat(it.first, it.second) },
            scores = listOf(2 to 3, 3 to 9, 4 to 15, 5 to 11).map { AniScoreStat(it.first, it.second) },
            releaseYears = (2012..2026).map { AniYearStat(it, (it % 7) + 4) },
            studios = listOf("MAPPA" to 22, "Kyoto Animation" to 18).map {
                AniStudioStat(AniNamed(0, it.first), it.second)
            },
        )
        val summary = WatchStats.summary(plays, today, zone)
        val state = StatsUiState(
            signedIn = true,
            summary = summary,
            selectedYear = 2026,
            review = WatchStats.yearInReview(plays, 2026, zone),
            hasHistory = true,
            aniList = AniStatsRoot(
                anime = anime,
                manga = AniTypeStats(count = 40, meanScore = 80.0, chaptersRead = 3_120),
            ),
            ratings = listOf(0, 1, 2, 3, 8, 14, 22, 30, 12, 6),
        )
        compose.setContent {
            AppFrame {
                StatsBody(state, aniListSignedIn = true, actions = StatsActions())
            }
        }
        if (tab > 0) compose.onNodeWithContentDescription("Anime").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }
}
