package app.watchd.core.data

import app.watchd.core.data.anime.LibraryItem
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.anime.planProgressPush
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AniListProgressTest {
    private fun item(mediaId: Long, status: ListStatus, progress: Int) = LibraryItem(
        entryId = mediaId * 10, mediaId = mediaId, type = LibraryType.Anime, title = "A$mediaId", coverUrl = null,
        status = status, progress = progress, total = 24, score = 0, format = "TV", year = 2026, siteUrl = null,
        nextEpisode = null, nextAiringAt = null, updatedAt = 0,
    )

    @Test fun `only raises progress and leaves finished or dropped entries alone`() {
        val current = mapOf(
            1L to item(1, ListStatus.Current, 3),
            2L to item(2, ListStatus.Current, 9),
            3L to item(3, ListStatus.Completed, 2),
            4L to item(4, ListStatus.Dropped, 1),
            5L to item(5, ListStatus.Paused, 1),
        )
        val watched = listOf(1L to 5, 2L to 4, 3L to 10, 4L to 8, 5L to 2, 6L to 1)
        assertThat(planProgressPush(watched, current))
            .containsExactly(1L to 5, 5L to 2, 6L to 1)
    }

    @Test fun `split cours mapped to one anime use the highest count`() {
        assertThat(planProgressPush(listOf(7L to 3, 7L to 6), emptyMap())).containsExactly(7L to 6)
    }
}
