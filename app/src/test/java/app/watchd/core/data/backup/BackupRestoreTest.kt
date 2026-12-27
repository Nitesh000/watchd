package app.watchd.core.data.backup

import app.watchd.core.database.lists.TitleStatusEntity
import app.watchd.core.network.trakt.TraktIds
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Test

class BackupRestoreTest {
    private val json = Json { ignoreUnknownKeys = true }

    /** The shape of a watchd-trakt-….json automatic backup from 0.6.20: Trakt's own sync JSON. */
    private val traktFile = """
        {"exported_at":"2026-12-20T10:00:00Z","source":"Watchd",
         "watched_movies":[
           {"plays":2,"last_watched_at":"2025-01-01T20:00:00.000Z","movie":{"title":"Heat","year":1995,"ids":{"trakt":1,"slug":"heat-1995","imdb":"tt0113277","tmdb":949}}},
           {"plays":1,"last_watched_at":"2025-02-01T20:00:00.000Z","movie":{"title":"Alien","year":1979,"ids":{"trakt":2,"tmdb":348}}},
           {"plays":1,"movie":{"title":"No ids","ids":{}}},
           "garbage"
         ],
         "watched_shows":[
           {"plays":3,"show":{"title":"Severance","year":2022,"ids":{"trakt":10,"tmdb":95396}},
            "seasons":[{"number":1,"episodes":[
              {"number":1,"plays":1,"last_watched_at":"2025-03-01T20:00:00.000Z"},
              {"number":2,"plays":1,"last_watched_at":"2025-03-02T20:00:00.000Z"},
              {"number":3,"plays":1,"last_watched_at":"2025-03-03T20:00:00.000Z"}]}]}
         ],
         "ratings":[
           {"rated_at":"2025-01-02T00:00:00.000Z","rating":9,"type":"movie","movie":{"title":"Heat","ids":{"trakt":1,"tmdb":949}}},
           {"rating":8,"type":"show","show":{"title":"Severance","ids":{"trakt":10,"tmdb":95396}}},
           {"rating":7,"type":"episode","episode":{"ids":{"trakt":99}}},
           {"rating":42,"type":"movie","movie":{"ids":{"trakt":3}}}
         ],
         "watchlist":[
           {"listed_at":"2026-11-01T00:00:00.000Z","type":"movie","movie":{"title":"Dune","year":2021,"ids":{"trakt":5,"tmdb":438631}}},
           {"listed_at":"2026-11-02T00:00:00.000Z","type":"show","show":{"title":"Andor","year":2022,"ids":{"trakt":6,"tmdb":83867}}},
           {"listed_at":"2026-11-03T00:00:00.000Z","type":"season","season":{"ids":{"trakt":7}}}
         ]}
    """.trimIndent()

    private fun read(text: String) = BackupFile.read(json.parseToJsonElement(text))

    private fun ids(trakt: Long, tmdb: Long) = TraktIds(trakt = trakt, tmdb = tmdb)

    private fun movie(trakt: Long, tmdb: Long) = BackupMovie(ids(trakt, tmdb), "M", null, null)

    private fun show(trakt: Long, tmdb: Long, vararg episodes: Int) =
        BackupShow(ids(trakt, tmdb), "S", null, episodes.map { BackupEpisode(1, it, null) })

    private fun local(type: String, tmdb: Long, status: String, updatedAt: Long = 1_000) =
        TitleStatusEntity(type, tmdb, title = "L", status = status, addedAt = 10, updatedAt = updatedAt)

    @Test fun `reads an automatic Trakt backup from 0_6_20 and skips damaged entries`() {
        val b = read(traktFile)
        assertThat(b.exportedAt).isEqualTo("2026-12-20T10:00:00Z")
        assertThat(b.watchedMovies.map { it.title }).containsExactly("Heat", "Alien")
        assertThat(b.watchedShows.single().episodes.map { it.season to it.number }).containsExactly(
            1 to 1,
            1 to 2,
            1 to 3,
        )
        assertThat(b.ratings.map { it.type to it.rating }).containsExactly("movie" to 9, "show" to 8)
        assertThat(b.watchlist.map { it.title }).containsExactly("Dune", "Andor")
        assertThat(b.settings).isNull()
    }

    @Test fun `reads an older settings file as settings only`() {
        val b = read("""{"version":1,"prefs":{"theme":{"t":"s","v":"dark"}}}""")
        assertThat(b.settings).isNotNull()
        assertThat(b.watchlist).isEmpty()
    }

    @Test fun `anything that isn't a backup reads as empty`() {
        assertThat(read("[1,2]").isEmpty).isTrue()
        assertThat(read("""{"hello":"world"}""").isEmpty).isTrue()
    }

    @Test fun `a full backup reads back exactly what was written`() {
        val rows = listOf(
            TitleStatusEntity("show", 2, 12, "tt2", 22, "Show", 2020, "/p.jpg", "Paused", true, 5, 6, 8),
            TitleStatusEntity("movie", 1, title = "Movie", status = "Completed", addedAt = 1, updatedAt = 2),
        )
        val written = BackupFile.write(
            Instant.parse("2026-12-27T00:00:00Z"),
            "0.6.21",
            rows,
            json.parseToJsonElement("""{"version":1,"prefs":{}}""").jsonObject,
            json.parseToJsonElement(traktFile).jsonObject,
            listOf(BackupAniListEntry(21, false, "One Piece", "CURRENT", 1100, 90)),
        )
        val back = BackupFile.read(written)
        assertThat(back.lists).isEqualTo(rows)
        assertThat(back.watchlist).hasSize(2)
        assertThat(back.aniList.single().progress).isEqualTo(1100)
        assertThat(back.settings).isInstanceOf(JsonObject::class.java)
    }

    @Test fun `a damaged list row is skipped, not guessed`() {
        val b = read(
            """{"format":"watchd-backup","lists":[
                {"type":"movie","tmdb":1,"title":"A","status":"Completed","added_at":1,"updated_at":2},
                {"type":"movie","tmdb":2,"title":"B","status":"Watched"},
                {"type":"book","tmdb":3,"status":"Planning"},
                {"type":"show","tmdb":-4,"status":"Planning"}]}""",
        )
        assertThat(b.lists.map { it.tmdbId }).containsExactly(1L)
    }

    @Test fun `the watchlist comes back as Planning, leaving titles already on a list alone`() {
        val plan = planRestore(
            read(traktFile),
            mapOf(("show" to 83867L) to local("show", 83867, "Watching")),
            trakt = null,
            aniListIds = null,
        )
        val dune = plan.lists.single()
        assertThat(dune.tmdbId).isEqualTo(438631)
        assertThat(dune.status).isEqualTo("Planning")
        assertThat(dune.addedAt).isEqualTo(Instant.parse("2026-11-01T00:00:00Z").toEpochMilli())
        assertThat(plan.movies).isNull()
        assertThat(plan.traktNeedsSignIn).isTrue()
    }

    @Test fun `only plays missing from Trakt are sent, so nothing is counted twice`() {
        val now = BackupContents(watchedMovies = listOf(movie(1, 949)), watchedShows = listOf(show(10, 95396, 1, 2)))
        val plan = planRestore(read(traktFile), emptyMap(), now, aniListIds = null)
        assertThat(plan.movies!!.map { it.ids.trakt }).containsExactly(2L)
        assertThat(plan.movies!!.single().watchedAt).isEqualTo("2025-02-01T20:00:00.000Z")
        assertThat(plan.episodeCount).isEqualTo(1)
        val episode = plan.shows!!.single().seasons!!.single().episodes!!.single()
        assertThat(episode.number).isEqualTo(3)
        assertThat(episode.watchedAt).isEqualTo("2025-03-03T20:00:00.000Z")
        assertThat(plan.shows!!.single().ids.slug).isNull()
    }

    @Test fun `plays deleted on Trakt come back even if the phone still remembers them`() {
        val plan = planRestore(read(traktFile), emptyMap(), BackupContents(), aniListIds = null)
        assertThat(plan.movies!!.map { it.ids.trakt }).containsExactly(1L, 2L)
        assertThat(plan.episodeCount).isEqualTo(3)
        assertThat(plan.ratingCount).isEqualTo(2)
    }

    @Test fun `running the same restore again finds nothing left to send`() {
        val backup = read(traktFile)
        val now = BackupContents(
            watchedMovies = listOf(movie(1, 949), movie(2, 348)),
            watchedShows = listOf(show(10, 95396, 1, 2, 3)),
            ratings = backup.ratings,
        )
        val listed = mapOf(
            ("movie" to 438631L) to local("movie", 438631, "Planning"),
            ("show" to 83867L) to local("show", 83867, "Planning"),
        )
        val plan = planRestore(backup, listed, now, aniListIds = emptySet())
        assertThat(plan.isEmpty).isTrue()
    }

    @Test fun `a rating you changed since the backup keeps today's value`() {
        val now = BackupContents(ratings = listOf(BackupRating("movie", TraktIds(trakt = 1), 6, null)))
        val plan = planRestore(read(traktFile), emptyMap(), now, aniListIds = null)
        assertThat(plan.ratings!!.movies).isEmpty()
        assertThat(plan.ratings!!.shows.single().rating).isEqualTo(8)
    }

    @Test fun `missing list titles come back and newer local changes win`() {
        val backup = BackupContents(
            lists = listOf(
                local("movie", 1, "Completed", updatedAt = 500),
                local("movie", 2, "Dropped", updatedAt = 2_000),
                local("movie", 3, "Planning", updatedAt = 100),
            ),
        )
        val here = mapOf(
            ("movie" to 2L) to local("movie", 2, "Watching", updatedAt = 1_000),
            ("movie" to 3L) to local("movie", 3, "Completed", updatedAt = 900),
        )
        val plan = planRestore(backup, here, null, null)
        assertThat(plan.lists.associate { it.tmdbId to it.status }).containsExactly(1L, "Completed", 2L, "Dropped")
    }

    @Test fun `AniList entries already on your lists aren't touched`() {
        val backup = BackupContents(
            aniList = listOf(
                BackupAniListEntry(1, false, "A", "CURRENT", 3, 0),
                BackupAniListEntry(2, true, "B", "PLANNING", 0, 0),
            ),
        )
        assertThat(
            planRestore(backup, emptyMap(), null, setOf(1L)).aniList!!.map {
                it.mediaId
            },
        ).containsExactly(2L)
        assertThat(planRestore(backup, emptyMap(), null, null).aniListNeedsSignIn).isTrue()
    }

    @Test fun `the AniList batch carries status, progress and score for each entry`() {
        val query = restoreMutation(2)
        assertThat(
            query,
        ).contains("e1: SaveMediaListEntry(mediaId: \$m1, status: \$s1, progress: \$p1, scoreRaw: \$r1)")
        val vars = restoreVariables(listOf(BackupAniListEntry(5, false, "A", "COMPLETED", 12, 85)))
        assertThat(vars["r0"].toString()).isEqualTo("85")
        assertThat(vars["s0"].toString()).isEqualTo("\"COMPLETED\"")
    }
}
