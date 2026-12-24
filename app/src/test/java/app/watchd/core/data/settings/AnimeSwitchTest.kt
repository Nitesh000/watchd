package app.watchd.core.data.settings

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AnimeSwitchTest {
    @Test
    fun animeOffHidesTheAnimeTabAndKeepsMoviesTv() {
        val s = UserSettings(animeEnabled = false, showMoviesTvTab = false, startTab = StartTab.Anime)
        assertThat(s.animeTabVisible).isFalse()
        assertThat(s.moviesTvTabVisible).isTrue()
        assertThat(s.effectiveStartTab).isEqualTo(StartTab.Continue)
        assertThat(s.display.anime).isFalse()
    }
}
