package app.watchd.core.data

import app.watchd.core.data.progress.toEntity
import app.watchd.core.network.trakt.TraktEpisode
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktShow
import app.watchd.core.network.trakt.TraktShowProgress
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProgressMappingTest {
    private val show = TraktShow("Severance", 2022, TraktIds(trakt = 1, tmdb = 95396, slug = "severance"))

    @Test fun `progress with a next episode maps to an up-next row`() {
        val progress = TraktShowProgress(
            aired = 19,
            completed = 10,
            lastWatchedAt = "2026-12-01T20:00:00.000Z",
            nextEpisode = TraktEpisode(season = 2, number = 1, title = "Hello, Ms. Cobel", ids = TraktIds(trakt = 99)),
        )

        val entity = progress.toEntity(show, "/poster.jpg", lastWatchedAt = null)!!

        assertThat(entity.showTraktId).isEqualTo(1)
        assertThat(entity.showTmdbId).isEqualTo(95396)
        assertThat(entity.episodeTraktId).isEqualTo(99)
        assertThat(entity.season).isEqualTo(2)
        assertThat(entity.number).isEqualTo(1)
        assertThat(entity.lastWatchedAt).isEqualTo("2026-12-01T20:00:00.000Z")
        assertThat(entity.completed).isEqualTo(10)
    }

    @Test fun `finished shows have no up-next row`() {
        assertThat(TraktShowProgress(aired = 9, completed = 9).toEntity(show, null, null)).isNull()
    }

    @Test fun `episodes without a trakt id are skipped`() {
        val progress = TraktShowProgress(nextEpisode = TraktEpisode(season = 1, number = 1))
        assertThat(progress.toEntity(show, null, null)).isNull()
    }
}
