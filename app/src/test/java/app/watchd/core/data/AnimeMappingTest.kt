package app.watchd.core.data

import app.watchd.core.data.animemap.AnimeMapping
import app.watchd.core.data.animemap.toEntity
import app.watchd.core.network.animelists.FribbEntry
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Test

class AnimeMappingTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun parse(body: String) = json.decodeFromString(ListSerializer(FribbEntry.serializer()), body)

    @Test fun `tv entry keeps season and offset`() {
        val entry = parse(
            """
            [{"anilist_id":21,"themoviedb_id":{"tv":37854},
              "season":{"tvdb":21,"tmdb":21},"episode_offset":{"tmdb":12}}]
            """.trimIndent(),
        ).single().toEntity()!!

        assertThat(entry.anilistId).isEqualTo(21)
        assertThat(entry.tmdbTvId).isEqualTo(37854)
        assertThat(entry.tmdbMovieId).isNull()
        assertThat(entry.season).isEqualTo(21)
        assertThat(entry.episodeOffset).isEqualTo(12)
    }

    @Test fun `movie list takes the first id`() {
        val entry = parse("""[{"anilist_id":5,"themoviedb_id":{"movie":[129,130]}}]""").single().toEntity()!!
        assertThat(entry.tmdbMovieId).isEqualTo(129)
        assertThat(entry.episodeOffset).isEqualTo(0)
    }

    @Test fun `entries without anilist or tmdb ids are dropped`() {
        val entries = parse("""[{"themoviedb_id":{"tv":1}},{"anilist_id":3},{"anilist_id":4,"themoviedb_id":{}}]""")
        assertThat(entries.mapNotNull { it.toEntity() }).isEmpty()
    }

    @Test fun `episode number applies the offset`() {
        assertThat(AnimeMapping(tmdbTvId = 1, tmdbMovieId = null, season = 1, episodeOffset = 12).episodeNumber(3))
            .isEqualTo(15)
    }
}
