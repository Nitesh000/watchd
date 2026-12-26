package app.watchd.core.data

import app.watchd.core.data.anime.AniListLink
import app.watchd.core.data.anime.LibraryItem
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.ListEntry
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.anime.ProgressUpdate
import app.watchd.core.data.anime.WatchedKey
import app.watchd.core.data.anime.batchProgressMutation
import app.watchd.core.data.anime.batchProgressVariables
import app.watchd.core.data.anime.chunkedByEpisodes
import app.watchd.core.data.anime.planTraktPush
import app.watchd.core.data.anime.statusFor
import app.watchd.core.data.progress.missingFromWatchlist
import app.watchd.core.database.AnimeMappingEntity
import app.watchd.core.database.HistoryEntity
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktSyncEpisodeNumber
import app.watchd.core.network.trakt.TraktSyncSeason
import app.watchd.core.network.trakt.TraktSyncShow
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AnimeSyncTest {
    private fun entry(progress: Int, total: Int? = 12, status: ListStatus? = ListStatus.Current) =
        ListEntry(id = 1, mediaId = 9, status = status, progress = progress, score = 0, total = total)

    @Test fun `aniList progress covers episodes with the mapping offset`() {
        val link = AniListLink(aniListId = 9, season = 2, offset = 12)
        assertThat(link.watchedKeys(3)).containsExactly(2 to 13, 2 to 14, 2 to 15)
    }

    @Test fun `ticking raises progress, unticking lowers it, other seasons are ignored`() {
        val link = AniListLink(9, season = 1, offset = 0)
        assertThat(link.progressAfter(entry(3), listOf(1 to 5), watched = true)).isEqualTo(5)
        assertThat(link.progressAfter(entry(3), listOf(1 to 2), watched = true)).isNull()
        assertThat(link.progressAfter(entry(3), listOf(1 to 2), watched = false)).isEqualTo(1)
        assertThat(link.progressAfter(entry(3), listOf(1 to 7), watched = false)).isNull()
        assertThat(link.progressAfter(entry(3), listOf(2 to 5), watched = true)).isNull()
        // Past the AniList total doesn't count.
        assertThat(link.progressAfter(entry(3, total = 4), listOf(1 to 9), watched = true)).isNull()
    }

    @Test fun `status follows progress`() {
        assertThat(statusFor(entry(3, status = ListStatus.Planning), 4)).isEqualTo(ListStatus.Current)
        assertThat(statusFor(entry(3), 12)).isEqualTo(ListStatus.Completed)
        assertThat(statusFor(entry(12, status = ListStatus.Completed), 11)).isEqualTo(ListStatus.Current)
        assertThat(statusFor(entry(3, status = ListStatus.Paused), 4)).isEqualTo(ListStatus.Paused)
    }

    @Test fun `only episodes missing on Trakt are pushed, dated to their release`() {
        val item = item(mediaId = 9, progress = 4)
        val map = AnimeMappingEntity(anilistId = 9, tmdbTvId = 100, tmdbMovieId = null, season = 1, episodeOffset = 0)
        val movieItem = item(mediaId = 10, progress = 1)
        val movieMap =
            AnimeMappingEntity(anilistId = 10, tmdbTvId = null, tmdbMovieId = 555, season = null, episodeOffset = 0)
        val push = planTraktPush(
            listOf(item to map, movieItem to movieMap),
            watchedEpisodes = setOf(WatchedKey(100, 1, 1), WatchedKey(100, 1, 2)),
            watchedMovies = emptySet(),
        )

        val show = push.shows.single()
        assertThat(show.ids.tmdb).isEqualTo(100)
        val episodes = show.seasons!!.single().episodes!!
        assertThat(episodes.map { it.number }).containsExactly(3, 4).inOrder()
        assertThat(episodes.map { it.watchedAt }.distinct()).containsExactly("released")
        assertThat(push.movies.single().ids.tmdb).isEqualTo(555)
        assertThat(push.titles).isEqualTo(2)
    }

    @Test fun `nothing is pushed when Trakt already has it`() {
        val map = AnimeMappingEntity(anilistId = 9, tmdbTvId = 100, tmdbMovieId = null, season = 1, episodeOffset = 0)
        val push = planTraktPush(
            listOf(item(9, progress = 2) to map),
            watchedEpisodes = setOf(WatchedKey(100, 1, 1), WatchedKey(100, 1, 2)),
            watchedMovies = emptySet(),
        )
        assertThat(push.titles).isEqualTo(0)
    }

    @Test fun `trakt requests are split by episode count without splitting a show`() {
        fun show(id: Long, episodes: Int) = TraktSyncShow(
            TraktIds(tmdb = id),
            seasons = listOf(TraktSyncSeason(1, (1..episodes).map { TraktSyncEpisodeNumber(it) })),
        )
        val chunks = listOf(show(1, 300), show(2, 300), show(3, 100)).chunkedByEpisodes(500)
        assertThat(chunks.map { c -> c.map { it.ids.tmdb } }).containsExactly(listOf(1L), listOf(2L, 3L)).inOrder()
    }

    @Test fun `many aniList saves share one request`() {
        val updates = listOf(ProgressUpdate(1, ListStatus.Current, 3), ProgressUpdate(2, ListStatus.Completed, 12))
        val query = batchProgressMutation(updates.size)
        assertThat(query).contains("e0: SaveMediaListEntry(mediaId: \$m0, status: \$s0, progress: \$p0)")
        assertThat(query).contains("e1: SaveMediaListEntry(mediaId: \$m1")
        val vars = batchProgressVariables(updates)
        assertThat(vars["s1"].toString()).isEqualTo("\"COMPLETED\"")
        assertThat(vars["p0"].toString()).isEqualTo("3")
    }

    @Test fun `watched titles not on the watchlist, one per show`() {
        fun h(id: Long, type: String, traktId: Long) = HistoryEntity(
            id, 0, type, traktId, traktId + 1000, null, "T", null, null, null, 0, "",
        )
        val missing = missingFromWatchlist(
            listOf(h(1, "episode", 7), h(2, "episode", 7), h(3, "movie", 8), h(4, "movie", 9)),
            listed = setOf("movie" to 9L),
        )
        assertThat(missing.map { it.type to it.ids.trakt }).containsExactly("show" to 7L, "movie" to 8L)
    }

    private fun item(mediaId: Long, progress: Int) = LibraryItem(
        entryId = mediaId,
        mediaId = mediaId,
        type = LibraryType.Anime,
        title = "T",
        coverUrl = null,
        status = ListStatus.Current,
        progress = progress,
        total = 12,
        score = 0,
        format = null,
        year = null,
        siteUrl = null,
        nextEpisode = null,
        nextAiringAt = null,
        updatedAt = 0,
    )
}
