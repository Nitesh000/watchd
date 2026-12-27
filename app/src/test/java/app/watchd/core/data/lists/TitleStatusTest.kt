package app.watchd.core.data.lists

import app.watchd.core.data.progress.WatchedShowInfo
import app.watchd.core.database.WatchedTitleRow
import app.watchd.core.database.WatchlistEntity
import app.watchd.core.database.lists.TitleStatusEntity
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktShow
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TitleStatusTest {
    private fun row(
        tmdb: Long,
        at: Long,
        episodes: Int = 0,
    ) = WatchedTitleRow(tmdb, tmdb + 100, null, "T$tmdb", 2020, at, episodes)

    private fun status(
        type: String,
        tmdb: Long,
        status: WatchStatus,
        manual: Boolean = false,
        updatedAt: Long = 100,
        raw: String = status.name,
    ) = TitleStatusEntity(type, tmdb, title = "Old", status = raw, manual = manual, addedAt = 1, updatedAt = updatedAt)

    private fun show(tmdb: Long, finished: Boolean?, aired: Int? = null) =
        WatchedShowInfo(
            TraktShow("S", ids = TraktIds(trakt = tmdb + 100, tmdb = tmdb), airedEpisodes = aired),
            null,
            finished,
            false,
        )

    private fun changes(
        existing: List<TitleStatusEntity> = emptyList(),
        movies: List<WatchedTitleRow> = emptyList(),
        episodes: List<WatchedTitleRow> = emptyList(),
        shows: List<WatchedShowInfo> = emptyList(),
        watchlist: List<WatchlistEntity> = emptyList(),
    ) = statusChanges(existing.associateBy { it.type to it.tmdbId }, movies, episodes, shows, watchlist)
        .associateBy { it.type to it.tmdbId }

    @Test fun `a watched movie is Completed and a started show Watching`() {
        val out =
            changes(
                movies = listOf(row(1, 500)),
                episodes = listOf(row(2, 600, episodes = 3)),
                shows = listOf(show(2, false)),
            )
        assertThat(out.getValue("movie" to 1L).status).isEqualTo("Completed")
        assertThat(out.getValue("show" to 2L).status).isEqualTo("Watching")
        assertThat(out.getValue("show" to 2L).manual).isFalse()
        assertThat(out.getValue("show" to 2L).traktId).isEqualTo(102)
    }

    @Test fun `a show with every aired episode watched is Completed`() {
        val out = changes(episodes = listOf(row(2, 600, episodes = 10)), shows = listOf(show(2, true)))
        assertThat(out.getValue("show" to 2L).status).isEqualTo("Completed")
    }

    @Test fun `shows beyond the progress fetch fall back to aired episode counts`() {
        val done = changes(episodes = listOf(row(2, 600, episodes = 10)), shows = listOf(show(2, null, aired = 10)))
        val notDone = changes(episodes = listOf(row(2, 600, episodes = 9)), shows = listOf(show(2, null, aired = 10)))
        val unknown = changes(episodes = listOf(row(2, 600, episodes = 9)))
        assertThat(done.getValue("show" to 2L).status).isEqualTo("Completed")
        assertThat(notDone.getValue("show" to 2L).status).isEqualTo("Watching")
        assertThat(unknown.getValue("show" to 2L).status).isEqualTo("Watching")
    }

    @Test fun `a status you chose stays until you watch something newer`() {
        val paused = status("show", 2, WatchStatus.Paused, manual = true, updatedAt = 1_000)
        assertThat(changes(listOf(paused), episodes = listOf(row(2, 900, 3)))).isEmpty()
        val after = changes(listOf(paused), episodes = listOf(row(2, 1_100, 4)))
        assertThat(after.getValue("show" to 2L).status).isEqualTo("Watching")
        assertThat(after.getValue("show" to 2L).addedAt).isEqualTo(1)
    }

    @Test fun `an auto Completed show stays Completed when new episodes air`() {
        val done = status("show", 2, WatchStatus.Completed, updatedAt = 1_000)
        assertThat(
            changes(listOf(done), episodes = listOf(row(2, 1_000, 10)), shows = listOf(show(2, false))),
        ).isEmpty()
    }

    @Test fun `an auto Watching show finishes even without a newer play`() {
        val watching = status("show", 2, WatchStatus.Watching, updatedAt = 2_000)
        val out = changes(listOf(watching), episodes = listOf(row(2, 1_500, 10)), shows = listOf(show(2, true)))
        assertThat(out.getValue("show" to 2L).status).isEqualTo("Completed")
        assertThat(out.getValue("show" to 2L).updatedAt).isEqualTo(2_000)
    }

    @Test fun `a damaged status is repaired`() {
        val bad = status("movie", 1, WatchStatus.Planning, raw = "garbage", updatedAt = 9_999)
        assertThat(
            changes(listOf(bad), movies = listOf(row(1, 10))).getValue("movie" to 1L).status,
        ).isEqualTo("Completed")
    }

    @Test fun `the Trakt watchlist comes in as Planning without overriding anything`() {
        fun listed(type: String, tmdb: Long?) =
            WatchlistEntity(type, (tmdb ?: 0) + 100, "W$tmdb", 2021, tmdb, "/p.jpg", "2026-01-02T03:04:05Z")
        val existing = status("movie", 5, WatchStatus.Dropped, manual = true)
        val out = changes(
            existing = listOf(existing),
            movies = listOf(row(6, 50)),
            watchlist = listOf(listed("movie", 5), listed("movie", 6), listed("show", 7), listed("show", null)),
        )
        assertThat(out).doesNotContainKey("movie" to 5L)
        assertThat(out.getValue("movie" to 6L).status).isEqualTo("Completed")
        val planned = out.getValue("show" to 7L)
        assertThat(planned.status).isEqualTo("Planning")
        assertThat(planned.manual).isFalse()
        assertThat(planned.posterPath).isEqualTo("/p.jpg")
        assertThat(planned.addedAt).isEqualTo(1_767_323_045_000)
        assertThat(out).hasSize(2)
    }

    private val listedAt = "2026-11-20T10:00:00Z"
    private val listedMillis = 1_795_168_800_000L

    private fun onTraktWatchlist(type: String, tmdb: Long) =
        WatchlistEntity(type, tmdb + 100, "W$tmdb", 2008, tmdb, null, listedAt)

    @Test fun `a show you're part way through is Watching even though it's on the Trakt watchlist`() {
        // The Mentalist: put on the Trakt watchlist after it was started, plays older than the phone's history.
        val imported = status("show", 1, WatchStatus.Planning, manual = true, updatedAt = listedMillis)
            .copy(addedAt = listedMillis)
        val out = changes(
            existing = listOf(imported),
            shows = listOf(show(1, finished = false)),
            watchlist = listOf(onTraktWatchlist("show", 1)),
        )
        assertThat(out.getValue("show" to 1L).status).isEqualTo("Watching")
    }

    @Test fun `a new title from the Trakt watchlist that you've started comes in as Watching`() {
        val out = changes(shows = listOf(show(2, finished = false)), watchlist = listOf(onTraktWatchlist("show", 2)))
        assertThat(out.getValue("show" to 2L).status).isEqualTo("Watching")
    }

    @Test fun `a show Trakt counts as finished is Completed, not Planning`() {
        val imported = status("show", 3, WatchStatus.Planning, manual = true, updatedAt = listedMillis)
        val out =
            changes(
                listOf(imported),
                shows = listOf(show(3, finished = true)),
                watchlist = listOf(onTraktWatchlist("show", 3)),
            )
        assertThat(out.getValue("show" to 3L).status).isEqualTo("Completed")
    }

    @Test fun `Planning you chose yourself after watching stays`() {
        // Set on the title page (a rewatch plan), not brought in from Trakt.
        val chosen = status("movie", 4, WatchStatus.Planning, manual = true, updatedAt = listedMillis + 12_345)
        val out =
            changes(listOf(chosen), movies = listOf(row(4, 500)), watchlist = listOf(onTraktWatchlist("movie", 4)))
        assertThat(out).doesNotContainKey("movie" to 4L)
    }

    @Test fun `a status you chose isn't touched by Trakt's watched shows`() {
        val paused = status("show", 5, WatchStatus.Paused, manual = true, updatedAt = 9_000)
        assertThat(changes(listOf(paused), shows = listOf(show(5, finished = false)))).doesNotContainKey("show" to 5L)
    }

    @Test fun `merge keeps ids and dates it already had`() {
        val old = status("show", 2, WatchStatus.Watching).copy(imdbId = "tt1", tvdbId = 9, rating = 8)
        val same = merge(old, StatusTitle("show", 2, ""), WatchStatus.Watching, manual = false, at = 5_000)
        assertThat(same.updatedAt).isEqualTo(100)
        assertThat(same.title).isEqualTo("Old")
        assertThat(same.imdbId).isEqualTo("tt1")
        assertThat(same.rating).isEqualTo(8)
        val moved = merge(old, StatusTitle("show", 2, "New"), WatchStatus.Paused, manual = true, at = 5_000)
        assertThat(moved.updatedAt).isEqualTo(5_000)
        assertThat(moved.addedAt).isEqualTo(1)
        assertThat(moved.title).isEqualTo("New")
    }

    @Test fun `only Completed and Dropped leave the Trakt watchlist`() {
        assertThat(WatchStatus.entries.filter { it.leavesTraktWatchlist })
            .containsExactly(WatchStatus.Completed, WatchStatus.Dropped)
        assertThat(WatchStatus.from("Nope")).isNull()
    }
}
