package app.watchd.core.data

import app.watchd.core.data.episodes.WatchedEpisodes
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EarlierUnwatchedTest {
    private val aired = (1..2).flatMap { s -> (1..4).map { s to it } }.toSet() + (0 to 1)

    @Test fun `lists unwatched aired episodes before the target, across seasons, oldest first`() {
        val progress = WatchedEpisodes(watched = setOf(1 to 1, 1 to 2), aired = aired)
        assertThat(progress.earlierUnwatched(2, 3)).containsExactly(1 to 3, 1 to 4, 2 to 1, 2 to 2).inOrder()
    }

    @Test fun `nothing to ask when everything before is watched, or for specials`() {
        val all = WatchedEpisodes(watched = aired, aired = aired)
        assertThat(all.earlierUnwatched(2, 4)).isEmpty()
        assertThat(WatchedEpisodes(emptySet(), aired).earlierUnwatched(0, 1)).isEmpty()
        assertThat(WatchedEpisodes(emptySet(), aired).earlierUnwatched(1, 1)).isEmpty()
    }
}
