package app.watchd.core.alerts

import app.watchd.core.database.UpcomingEntity
import app.watchd.core.model.AiringEntry
import app.watchd.core.model.AnimeRef
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import org.junit.Test

class AlertsTest {
    private val now = Instant.parse("2026-12-16T12:00:00Z")

    private fun upcoming(id: Long, aired: String) = UpcomingEntity(
        episodeTraktId = id,
        showTraktId = 1,
        showTitle = "Show",
        showTmdbId = 10,
        posterPath = null,
        season = 1,
        number = id.toInt(),
        episodeTitle = null,
        firstAired = aired,
    )

    @Test fun `only future airings inside the horizon get alerts`() {
        val alerts = alertsFor(
            listOf(
                upcoming(1, "2026-12-16T11:59:00.000Z"),
                upcoming(2, "2026-12-20T02:00:00.000Z"),
                upcoming(3, "2026-12-16T18:30:00.000Z"),
                upcoming(4, "2027-01-30T02:00:00.000Z"),
                upcoming(5, "not a date"),
            ),
            now,
            Duration.ofDays(14),
        )
        assertThat(alerts.map { it.number }).containsExactly(3, 2).inOrder()
        assertThat(alerts.first().at).isEqualTo(Instant.parse("2026-12-16T18:30:00Z"))
    }

    @Test fun `request codes are stable per episode`() {
        val first = alertsFor(listOf(upcoming(42, "2026-12-17T00:00:00Z")), now, Duration.ofDays(1)).single()
        val again = alertsFor(listOf(upcoming(42, "2026-12-17T00:00:00Z")), now, Duration.ofDays(1)).single()
        assertThat(first.requestCode).isEqualTo(again.requestCode)
    }

    private fun airing(schedule: Long, anime: Long, at: String) =
        AiringEntry(schedule, AnimeRef(anime, "Anime $anime", null, "TV", null), episode = 5, Instant.parse(at), 0)

    @Test fun `anime alerts skip shows Trakt already covers and airings outside the window`() {
        val alerts = animeAlertsFor(
            listOf(
                airing(1, 100, "2026-12-17T15:00:00Z"),
                airing(2, 200, "2026-12-17T16:00:00Z"),
                airing(3, 300, "2026-12-16T11:00:00Z"),
                airing(4, 400, "2027-02-01T00:00:00Z"),
            ),
            skipAniListIds = setOf(200),
            now = now,
            horizon = Duration.ofDays(14),
        )
        assertThat(alerts.map { it.aniListId }).containsExactly(100L)
        assertThat(alerts.single().number).isEqualTo(5)
        assertThat(alerts.single().showTmdbId).isNull()
    }
}
