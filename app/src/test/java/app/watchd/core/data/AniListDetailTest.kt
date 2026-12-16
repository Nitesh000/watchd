package app.watchd.core.data

import app.watchd.core.data.anime.cleanDescription
import app.watchd.core.data.anime.toDetails
import app.watchd.core.data.anime.toEntry
import app.watchd.core.network.anilist.AiringPageData
import app.watchd.core.network.anilist.GraphQlResponse
import app.watchd.core.network.anilist.MediaDetailData
import app.watchd.feature.anime.humanize
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import kotlinx.serialization.json.Json
import org.junit.Test

class AniListDetailTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun fixture(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("anilist/$name")).readText()

    @Test fun `media detail fixture maps every section`() {
        val response = json.decodeFromString(
            GraphQlResponse.serializer(MediaDetailData.serializer()),
            fixture("media_detail.json"),
        )
        val details = response.data!!.media!!.toDetails()

        assertThat(details.id).isEqualTo(154587)
        assertThat(details.title).isEqualTo("Frieren: Beyond Journey’s End")
        assertThat(details.romaji).isEqualTo("Sousou no Frieren")
        assertThat(details.studio).isEqualTo("MADHOUSE")
        assertThat(details.score).isEqualTo(90)
        assertThat(details.scoreDistribution).hasSize(10)
        assertThat(details.scoreDistribution.first()).isEqualTo(1183)
        assertThat(details.characters).hasSize(3)
        assertThat(details.tags.first { it.name == "Time Skip" }.spoiler).isTrue()
        assertThat(details.streamingLinks.map { it.site }).contains("Crunchyroll")
        assertThat(details.siteUrl).isEqualTo("https://anilist.co/anime/154587")
        val review = details.reviews.first()
        assertThat(review.upVotes).isEqualTo(336)
        assertThat(review.downVotes).isEqualTo(49)
        assertThat(details.description).doesNotContain("<br>")
    }

    @Test fun `airing fixture maps schedules`() {
        val response = json.decodeFromString(
            GraphQlResponse.serializer(AiringPageData.serializer()),
            fixture("airing.json"),
        )
        val page = response.data!!.page
        val first = page.airingSchedules.first().toEntry()

        assertThat(page.airingSchedules).hasSize(50)
        assertThat(page.pageInfo.hasNextPage).isTrue()
        assertThat(first.scheduleId).isEqualTo(423568)
        assertThat(first.episode).isEqualTo(26)
        assertThat(first.airingAt).isEqualTo(Instant.ofEpochSecond(1_797_472_800))
        assertThat(first.anime.title).isEqualTo("The Guardian of Daxia")
    }

    @Test fun `description html is cleaned`() {
        val nl = "\n"
        val raw = "Line one<br><br>$nl<i>Line</i> two &amp; &lt;three&gt;<br/>$nl$nl$nl${nl}End"
        assertThat(cleanDescription(raw)).isEqualTo("Line one${nl}${nl}Line two & <three>${nl}${nl}End")
        assertThat(cleanDescription("  ")).isNull()
        assertThat(cleanDescription(null)).isNull()
    }

    @Test fun `enum names read naturally`() {
        assertThat(humanize("TV_SHORT")).isEqualTo("TV short")
        assertThat(humanize("SIDE_STORY")).isEqualTo("Side story")
        assertThat(humanize("OVA")).isEqualTo("OVA")
    }
}
