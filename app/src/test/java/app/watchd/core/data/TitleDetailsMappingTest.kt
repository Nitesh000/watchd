package app.watchd.core.data

import app.watchd.core.data.title.toDetails
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbDetailsDto
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Test

class TitleDetailsMappingTest {
    private val json = Json { ignoreUnknownKeys = true }

    private val body = """
        {"id":438631,"title":"Dune","tagline":"","overview":"Paul Atreides...","runtime":155,
         "release_date":"2021-09-15","vote_average":7.8,"vote_count":12000,
         "poster_path":"/p.jpg","backdrop_path":"/b.jpg",
         "genres":[{"id":878,"name":"Science Fiction"}],
         "external_ids":{"imdb_id":"tt1160419"},
         "keywords":{"keywords":[{"id":1,"name":"desert"}]},
         "videos":{"results":[
           {"key":"t1","site":"YouTube","type":"Teaser","name":"Teaser","official":true},
           {"key":"v1","site":"Vimeo","type":"Trailer","name":"Vimeo trailer"},
           {"key":"t2","site":"YouTube","type":"Trailer","name":"Main trailer","official":true},
           {"key":"f1","site":"YouTube","type":"Featurette","name":"Behind the scenes"}
         ]},
         "watch/providers":{"results":{
           "US":{"link":"https://tmdb/us","flatrate":[{"provider_id":8,"provider_name":"Netflix","logo_path":"/n.png"}]},
           "IN":{"link":"https://tmdb/in","rent":[{"provider_id":2,"provider_name":"Apple TV","logo_path":"/a.png"}]}
         }},
         "recommendations":{"results":[{"id":1,"title":"Dune: Part Two"}]}
        }
    """.trimIndent()

    @Test fun `maps details, trailers first, and providers for the phone's country`() {
        val dto = json.decodeFromString(TmdbDetailsDto.serializer(), body)
        val details = dto.toDetails(MediaType.Movie, country = "IN")

        assertThat(details.title).isEqualTo("Dune")
        assertThat(details.tagline).isNull()
        assertThat(details.year).isEqualTo("2021")
        assertThat(details.runtimeMinutes).isEqualTo(155)
        assertThat(details.imdbId).isEqualTo("tt1160419")
        assertThat(details.keywords).containsExactly("desert")
        assertThat(details.videos.map { it.youtubeKey }).containsExactly("t2", "t1").inOrder()
        assertThat(details.providers!!.country).isEqualTo("IN")
        assertThat(details.providers!!.rent.single().name).isEqualTo("Apple TV")
        assertThat(details.similar.single().type).isEqualTo(MediaType.Movie)
    }

    @Test fun `falls back to US providers when the country has none`() {
        val dto = json.decodeFromString(TmdbDetailsDto.serializer(), body)
        val providers = dto.toDetails(MediaType.Movie, country = "JP").providers!!

        assertThat(providers.country).isEqualTo("US")
        assertThat(providers.stream.single().name).isEqualTo("Netflix")
    }
}
