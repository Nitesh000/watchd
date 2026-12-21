package app.watchd.core.common

import android.net.Uri
import app.watchd.core.model.MediaType
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class ShareLinksTest {
    @Test
    fun titleLinkRoundTrips() {
        val link = ShareLinks.title(MediaType.Tv, 1399, "Game of Thrones")
        assertThat(link).startsWith("https://watchd.thecodingant.in/open/?tv=1399")
        assertThat(ShareLinks.parse(Uri.parse(link)))
            .isEqualTo(ShareLinks.Target.Title(MediaType.Tv, 1399, "Game of Thrones"))
    }

    @Test
    fun animeAndAppSchemeLinks() {
        assertThat(ShareLinks.parse(Uri.parse(ShareLinks.anime(21, "One Piece"))))
            .isEqualTo(ShareLinks.Target.Anime(21, "One Piece"))
        assertThat(ShareLinks.parse(Uri.parse("watchd://open/?movie=603")))
            .isEqualTo(ShareLinks.Target.Title(MediaType.Movie, 603, ""))
    }

    @Test
    fun ignoresOtherLinks() {
        assertThat(ShareLinks.parse(Uri.parse("https://watchd.thecodingant.in/auth/trakt?code=x"))).isNull()
        assertThat(ShareLinks.parse(Uri.parse("watchd://auth/trakt?code=x"))).isNull()
        assertThat(ShareLinks.parse(Uri.parse("https://watchd.thecodingant.in/open/?tv=abc"))).isNull()
    }
}
