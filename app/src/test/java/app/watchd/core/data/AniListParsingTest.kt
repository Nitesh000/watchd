package app.watchd.core.data

import app.watchd.core.data.anime.toAnimeItem
import app.watchd.core.network.anilist.AniMediaDto
import app.watchd.core.network.anilist.GraphQlResponse
import app.watchd.core.network.anilist.PageData
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import kotlinx.serialization.json.Json
import org.junit.Test

class AniListParsingTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun `seasonal page parses and maps airing info`() {
        val body = """
            {"data":{"page":{"pageInfo":{"hasNextPage":true,"currentPage":1},"media":[
              {"id":10,"idMal":20,"title":{"romaji":"Sousou no Frieren","english":"Frieren","userPreferred":"Sousou no Frieren"},
               "coverImage":{"extraLarge":"https://img/x.jpg","large":"https://img/l.jpg","color":"#aabbcc"},
               "averageScore":91,"episodes":28,"format":"TV","genres":["Adventure"],
               "nextAiringEpisode":{"episode":5,"airingAt":1800000000,"timeUntilAiring":1000},
               "studios":{"nodes":[{"name":"Madhouse"}]}}
            ]}}}
        """.trimIndent()
        val response = json.decodeFromString(
            GraphQlResponse.serializer(PageData.serializer(AniMediaDto.serializer())),
            body,
        )
        val item = response.data!!.page.media.single().toAnimeItem()

        assertThat(item.title).isEqualTo("Frieren")
        assertThat(item.coverUrl).isEqualTo("https://img/x.jpg")
        assertThat(item.studio).isEqualTo("Madhouse")
        assertThat(item.nextEpisode).isEqualTo(5)
        assertThat(item.nextAiringAt).isEqualTo(Instant.ofEpochSecond(1_800_000_000))
    }
}
