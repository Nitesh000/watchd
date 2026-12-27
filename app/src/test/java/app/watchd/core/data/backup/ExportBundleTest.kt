package app.watchd.core.data.backup

import app.watchd.core.data.anime.LibraryItem
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.transfer.Csv
import app.watchd.core.data.transfer.MalStatus
import app.watchd.core.data.transfer.MalXml
import app.watchd.core.database.lists.TitleStatusEntity
import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.util.zip.ZipInputStream
import org.junit.Test

class ExportBundleTest {
    private fun row(type: String, tmdb: Long, status: String, title: String = "T$tmdb", imdb: String? = null) =
        TitleStatusEntity(
            type,
            tmdb,
            imdbId = imdb,
            title = title,
            year = 2020,
            status = status,
            addedAt = tmdb,
            updatedAt = tmdb,
        )

    private fun item(id: Long, mal: Long?, status: ListStatus, type: LibraryType = LibraryType.Anime, score: Int = 0) =
        LibraryItem(
            id, id, type, "Title $id", null, status, 3, 12, score, null, null, null, null, null, 0,
            malId = mal, volumes = 2,
        )

    @Test fun `the Letterboxd watchlist holds planned movies in Letterboxd's columns`() {
        val csv = ExportBundle.letterboxdWatchlist(
            listOf(
                row("movie", 2, "Planning", "Dune, Part Two", "tt15239678"),
                row("movie", 1, "Completed"),
                row("show", 3, "Planning"),
            ),
        )
        val rows = Csv.parse(csv)
        assertThat(rows.first()).containsExactly("Title", "Year", "tmdbID", "imdbID").inOrder()
        assertThat(rows.drop(1)).containsExactly(listOf("Dune, Part Two", "2020", "2", "tt15239678"))
    }

    @Test fun `the lists file keeps every status and id`() {
        val rows = Csv.parse(ExportBundle.listsCsv(listOf(row("show", 5, "Dropped", imdb = "tt5")), ZoneOffset.UTC))
        val header = rows.first()
        val values = header.zip(rows[1]).toMap()
        assertThat(values["Status"]).isEqualTo("Dropped")
        assertThat(values["tmdbID"]).isEqualTo("5")
        assertThat(values["imdbID"]).isEqualTo("tt5")
        assertThat(values["Added"]).isEqualTo("1970-01-01")
    }

    @Test fun `the MAL anime file reads back with MAL's statuses and scores out of 10`() {
        val xml = ExportBundle.malAnime(
            listOf(
                item(1, 101, ListStatus.Current, score = 85),
                item(2, 102, ListStatus.Paused),
                item(3, null, ListStatus.Completed),
            ),
        )
        val back = MalXml.read(xml)
        assertThat(back.map { it.malId }).containsExactly(101L, 102L)
        assertThat(back[0].status).isEqualTo(MalStatus.Watching)
        assertThat(back[0].score).isEqualTo(9)
        assertThat(back[1].status).isEqualTo(MalStatus.OnHold)
    }

    @Test fun `the MAL manga file uses MAL's manga export shape`() {
        val xml = ExportBundle.malManga(listOf(item(7, 707, ListStatus.Planning, LibraryType.Manga)))
        assertThat(xml).contains("<user_export_type>2</user_export_type>")
        assertThat(xml).contains("<manga_mangadb_id>707</manga_mangadb_id>")
        assertThat(xml).contains("<my_read_chapters>3</my_read_chapters>")
        assertThat(xml).contains("<my_status>Plan to Read</my_status>")
    }

    @Test fun `the zip holds each file and skips missing ones`() {
        val out = ByteArrayOutputStream()
        ExportBundle.zip(out, mapOf("a.txt" to "hello", "b.txt" to null, "c.csv" to "ünïcode"))
        val names = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            generateSequence { zip.nextEntry }.forEach { names[it.name] = zip.readBytes().toString(Charsets.UTF_8) }
        }
        assertThat(names).containsExactly("a.txt", "hello", "c.csv", "ünïcode")
    }

    @Test fun `the README explains only the files that are there`() {
        val text = ExportBundle.readme(
            Instant.parse("2026-12-27T00:00:00Z"),
            setOf(ExportBundle.BACKUP, ExportBundle.MAL_ANIME),
            noMalId = 2,
        )
        assertThat(text).contains("Restore from backup")
        assertThat(text).contains("anilist.co/settings/import")
        assertThat(text).doesNotContain(ExportBundle.LETTERBOXD_DIARY)
        assertThat(text).contains("2 AniList titles have no MyAnimeList id")
    }
}
