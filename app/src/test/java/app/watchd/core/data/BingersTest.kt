package app.watchd.core.data

import app.watchd.core.data.transfer.Bingers
import app.watchd.core.network.trakt.TraktIds
import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Test

class BingersTest {
    private val bom = "\uFEFF"

    private val watches = bom + """
        type,title,tvdb_id,tmdb_id,season_number,episode_number,first_watched_at,last_watched_at,plays
        episode,Friends,79168,1668,1,1,2026-10-11T10:50:05.370Z,2026-10-11T10:50:05.370Z,1
        episode,Friends,79168,1668,1,2,2026-10-11T10:50:05.370Z,2026-10-12T10:00:00.000Z,2
        episode,Friends,79168,1668,2,1,2026-10-13T10:00:00.000Z,2026-10-13T10:00:00.000Z,1
        episode,"No ids, at all",,,1,1,2026-10-13T10:00:00.000Z,2026-10-13T10:00:00.000Z,1
        movie,Heat,,949,,,2026-09-01T20:00:00.000Z,2026-09-01T20:00:00.000Z,1
    """.trimIndent() + "\n"

    private val library = bom + """
        type,title,original_title,year,tvdb_id,tmdb_id,favorite,list_status,added_at,for_later_at,stopped_watching_at,hidden_at
        movie,Dune,Dune,2021,,438631,no,following,2026-11-25T05:20:04.013Z,,,
        movie,Heat,Heat,1995,,949,yes,following,2026-11-25T05:20:04.013Z,,,
        show,Friends,Friends,1994,79168,1668,yes,watching,2026-11-01T08:30:21.973Z,,,
        show,Severance,Severance,2022,371980,95396,no,stopped,2026-11-01T08:30:21.973Z,,2026-11-02T00:00:00.000Z,
    """.trimIndent() + "\n"

    private val ratings = bom + """
        type,title,tvdb_id,tmdb_id,season_number,episode_number,rating,favorite_character,emotions
        episode,Friends,79168,1668,1,1,5,,
        episode,Friends,79168,1668,1,2,,Ross,confused
        show,Friends,79168,1668,,,4,,
        movie,Heat,,949,,,3,,
    """.trimIndent() + "\n"

    private fun zip(vararg files: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            files.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test fun `reads every csv in the zip by its header`() {
        val export = Bingers.read(
            zip("watches.csv" to watches, "library.csv" to library, "ratings.csv" to ratings, "lists.csv" to "x,y\n"),
        )
        assertThat(export.watches).hasSize(5)
        assertThat(export.library).hasSize(4)
        // The row with only a favourite character has no rating and is dropped.
        assertThat(export.ratings).hasSize(3)
        assertThat(export.watches.first().title).isEqualTo("Friends")
    }

    @Test fun `a single csv works too`() {
        val export = Bingers.read(watches.toByteArray())
        assertThat(export.watches).hasSize(5)
        assertThat(export.library).isEmpty()
    }

    @Test fun `plan groups episodes per show and keeps rewatches`() {
        val plan = Bingers.plan(Bingers.read(zip("watches.csv" to watches, "library.csv" to library)))
        val friends = plan.historyShows.single()
        assertThat(friends.ids).isEqualTo(TraktIds(tmdb = 1668L))
        assertThat(friends.seasons!!.map { it.number }).containsExactly(1, 2).inOrder()
        assertThat(friends.seasons!!.first().episodes!!.map { it.number }).containsExactly(1, 2, 2)
        assertThat(plan.episodeCount).isEqualTo(4)
        assertThat(plan.historyMovies.single().watchedAt).isEqualTo("2026-09-01T20:00:00.000Z")
        assertThat(plan.skipped).containsExactly("No ids, at all")
    }

    @Test fun `following without a watch goes to the watchlist`() {
        val plan = Bingers.plan(Bingers.read(zip("watches.csv" to watches, "library.csv" to library)))
        assertThat(plan.watchlist.movies.map { it.ids.tmdb }).containsExactly(438631L)
        assertThat(plan.watchlist.shows).isEmpty()
        assertThat(plan.favorites.movies.map { it.ids.tmdb }).containsExactly(949L)
        assertThat(plan.favorites.shows.map { it.ids.tmdb }).containsExactly(1668L)
    }

    @Test fun `ratings double to trakt's ten point scale`() {
        val plan = Bingers.plan(Bingers.read(zip("ratings.csv" to ratings)))
        assertThat(plan.ratings.movies.single().rating).isEqualTo(6)
        val show = plan.ratings.shows.single()
        assertThat(show.rating).isEqualTo(8)
        assertThat(show.seasons!!.single().episodes!!.single().rating).isEqualTo(10)
    }
}
