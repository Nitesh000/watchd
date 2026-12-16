package app.watchd.core.data

import app.watchd.core.data.media.toMediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbMediaDto
import app.watchd.core.network.tmdb.TmdbPage
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Test

class TmdbMappingTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun `trending results map movies and shows and drop people`() {
        val body = """
            {"page":1,"total_pages":10,"total_results":200,"results":[
              {"id":1,"media_type":"movie","title":"Dune","poster_path":"/d.jpg","release_date":"2021-09-15","vote_average":7.8},
              {"id":2,"media_type":"tv","name":"Severance","first_air_date":"2022-02-17"},
              {"id":3,"media_type":"person","name":"Someone"}
            ]}
        """.trimIndent()
        val page = json.decodeFromString(TmdbPage.serializer(TmdbMediaDto.serializer()), body)
        val items = page.results.mapNotNull { it.toMediaItem() }

        assertThat(items).hasSize(2)
        assertThat(items[0].type).isEqualTo(MediaType.Movie)
        assertThat(items[0].posterUrl).isEqualTo("https://image.tmdb.org/t/p/w342/d.jpg")
        assertThat(items[0].year).isEqualTo("2021")
        assertThat(items[1].type).isEqualTo(MediaType.Tv)
        assertThat(items[1].title).isEqualTo("Severance")
        assertThat(items[1].posterUrl).isNull()
    }
}
