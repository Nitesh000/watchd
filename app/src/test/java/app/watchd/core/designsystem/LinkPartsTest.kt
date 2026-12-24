package app.watchd.core.designsystem

import app.watchd.core.data.social.plainText
import app.watchd.core.designsystem.component.TextPart
import app.watchd.core.designsystem.component.hostOf
import app.watchd.core.designsystem.component.linkParts
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LinkPartsTest {
    @Test
    fun `bare urls become links without trailing punctuation`() {
        val parts = linkParts("Trailer: https://www.youtube.com/watch?v=OXPE57S7Aeo. Enjoy")
        assertThat(parts).containsExactly(
            TextPart.Plain("Trailer: "),
            TextPart.Link("https://www.youtube.com/watch?v=OXPE57S7Aeo", "https://www.youtube.com/watch?v=OXPE57S7Aeo"),
            TextPart.Plain(". Enjoy"),
        ).inOrder()
    }

    @Test
    fun `markdown links show their words`() {
        val parts = linkParts("I play [visual novels](https://vndb.org/u1) now")
        assertThat(parts).containsExactly(
            TextPart.Plain("I play "),
            TextPart.Link("visual novels", "https://vndb.org/u1"),
            TextPart.Plain(" now"),
        ).inOrder()
    }

    @Test
    fun `html links survive cleaning`() {
        assertThat(plainText("""See <a href="https://anilist.co/anime/1">this</a>!"""))
            .isEqualTo("See [this](https://anilist.co/anime/1)!")
    }

    @Test
    fun `host drops www and paths`() {
        assertThat(hostOf("https://www.YouTube.com/watch?v=1")).isEqualTo("youtube.com")
    }
}
