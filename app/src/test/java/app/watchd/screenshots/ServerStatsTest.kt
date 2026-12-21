package app.watchd.screenshots

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.watchd.core.network.anilist.AniFormatStat
import app.watchd.core.network.anilist.AniGenreStat
import app.watchd.core.network.anilist.AniNamed
import app.watchd.core.network.anilist.AniScoreStat
import app.watchd.core.network.anilist.AniStaffName
import app.watchd.core.network.anilist.AniStatPerson
import app.watchd.core.network.anilist.AniStudioStat
import app.watchd.core.network.anilist.AniTypeStats
import app.watchd.core.network.anilist.AniVoiceActorStat
import app.watchd.core.network.anilist.AniYearStat
import app.watchd.feature.stats.aniListStats
import app.watchd.feature.stats.ratingsChart
import com.github.takahirom.roborazzi.captureRoboImage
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
                    aniListStats(anime, null, onOpenPerson = {})
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/server_stats.png")
    }
}
