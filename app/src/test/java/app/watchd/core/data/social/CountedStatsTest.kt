package app.watchd.core.data.social

import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktMovie
import app.watchd.core.network.trakt.TraktShow
import app.watchd.core.network.trakt.TraktWatchedMovie
import app.watchd.core.network.trakt.TraktWatchedShow
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CountedStatsTest {
    @Test
    fun countsTitlesPlaysAndMinutes() {
        val movies = listOf(
            TraktWatchedMovie(plays = 2, movie = TraktMovie(ids = TraktIds(trakt = 1), runtime = 120)),
            TraktWatchedMovie(plays = 1, movie = TraktMovie(ids = TraktIds(trakt = 2), runtime = null)),
        )
        val shows = listOf(TraktWatchedShow(plays = 10, show = TraktShow(ids = TraktIds(trakt = 3), runtime = 24)))

        val stats = countedStats(movies, shows)!!

        assertThat(stats.movies).isEqualTo(2)
        assertThat(stats.shows).isEqualTo(1)
        assertThat(stats.episodes).isEqualTo(10)
        assertThat(stats.minutes).isEqualTo(240L + 240L)
    }

    @Test
    fun nothingWhenBothListsFailed() {
        assertThat(countedStats(null, null)).isNull()
    }
}
