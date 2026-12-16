package app.watchd.core.data

import app.watchd.core.data.history.toEntity
import app.watchd.core.network.trakt.TraktHistoryEntry
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Test

class HistoryMappingTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun `history entries map movies and episodes`() {
        val body = """
            [
              {"id":1,"watched_at":"2026-12-01T20:00:00.000Z","action":"watch","type":"movie",
               "movie":{"title":"Heat","year":1995,"runtime":170,"genres":["crime","drama"],
                        "ids":{"trakt":1,"tmdb":949,"imdb":"tt0113277"}}},
              {"id":2,"watched_at":"2026-12-02T20:00:00.000Z","action":"scrobble","type":"episode",
               "episode":{"season":1,"number":3,"runtime":null,"ids":{"trakt":55}},
               "show":{"title":"Frieren","year":2023,"runtime":25,"genres":["anime"],"ids":{"trakt":9,"tmdb":209867}}},
              {"id":3,"watched_at":"bad","type":"movie","movie":{"ids":{}}}
            ]
        """.trimIndent()
        val entries = json.decodeFromString(ListSerializer(TraktHistoryEntry.serializer()), body).mapNotNull {
            it.toEntity()
        }

        assertThat(entries).hasSize(2)
        val movie = entries[0]
        assertThat(movie.runtimeMinutes).isEqualTo(170)
        assertThat(movie.genres).isEqualTo("crime,drama")
        assertThat(movie.watchedAt).isEqualTo(Instant.parse("2026-12-01T20:00:00Z").toEpochMilli())
        val episode = entries[1]
        assertThat(episode.traktId).isEqualTo(9)
        assertThat(episode.tmdbId).isEqualTo(209867)
        assertThat(episode.episode).isEqualTo(3)
        assertThat(episode.runtimeMinutes).isEqualTo(25)
    }
}
