package app.watchd.feature.video

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TrailerPlayerTest {
    @Test fun `embed page plays the given video`() {
        val page = embedPage("dQw4w9WgXcQ")
        assertThat(page).contains("videoId: \"dQw4w9WgXcQ\"")
        assertThat(page).contains("https://www.youtube.com/iframe_api")
    }

    @Test fun `a key that isn't a YouTube id never reaches the page`() {
        val page = embedPage("\"};alert(1);//")
        assertThat(page).doesNotContain("alert(1)")
        assertThat(page).contains("videoId: \"\"")
    }
}
