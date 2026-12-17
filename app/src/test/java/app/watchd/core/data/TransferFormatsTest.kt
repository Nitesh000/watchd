package app.watchd.core.data

import app.watchd.core.data.transfer.Csv
import app.watchd.core.data.transfer.Letterboxd
import app.watchd.core.data.transfer.LetterboxdExportRow
import app.watchd.core.data.transfer.MalEntry
import app.watchd.core.data.transfer.MalStatus
import app.watchd.core.data.transfer.MalXml
import app.watchd.core.data.transfer.buildMalEntries
import app.watchd.core.database.AnimeMappingEntity
import app.watchd.core.database.HistoryEntity
import app.watchd.core.model.AnimeItem
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

class TransferFormatsTest {
    @Test fun `csv round-trips quotes commas and newlines`() {
        val line = Csv.row("Hello, \"World\"", 1999, null, "two\nlines")
        assertThat(Csv.parse(line)).containsExactly(listOf("Hello, \"World\"", "1999", "", "two\nlines"))
    }

    @Test fun `letterboxd export reads back`() {
        val text = Letterboxd.write(
            listOf(
                LetterboxdExportRow(
                    "Heat, Part 1",
                    1995,
                    949,
                    "tt0113277",
                    LocalDate.parse("2026-01-02"),
                    9,
                    rewatch = false,
                ),
                LetterboxdExportRow(
                    "Heat, Part 1",
                    1995,
                    949,
                    "tt0113277",
                    LocalDate.parse("2026-02-02"),
                    9,
                    rewatch = true,
                ),
            ),
        )
        assertThat(text.lines().first()).isEqualTo("Title,Year,tmdbID,imdbID,WatchedDate,Rating10,Rewatch")
        val rows = Letterboxd.read(text)
        assertThat(rows).hasSize(2)
        assertThat(rows[0].title).isEqualTo("Heat, Part 1")
        assertThat(rows[0].tmdbId).isEqualTo(949)
        assertThat(rows[1].watchedDate).isEqualTo(LocalDate.parse("2026-02-02"))
        assertThat(rows[1].rating10).isEqualTo(9)
    }

    @Test fun `letterboxd diary converts star ratings`() {
        val bom = '\uFEFF'
        val diary = listOf(
            "${bom}Date,Name,Year,Letterboxd URI,Rating,Rewatch,Tags,Watched Date",
            "2026-01-03,Perfect Days,2023,https://boxd.it/x,4.5,,,2026-01-02",
            "2026-01-04,No Rating,2020,https://boxd.it/y,,,,",
        ).joinToString(separator = "\r\n", postfix = "\r\n")
        val rows = Letterboxd.read(diary)
        assertThat(rows).hasSize(2)
        assertThat(rows[0].rating10).isEqualTo(9)
        assertThat(rows[0].watchedDate).isEqualTo(LocalDate.parse("2026-01-02"))
        assertThat(rows[0].year).isEqualTo(2023)
        assertThat(rows[1].rating10).isNull()
    }

    @Test fun `mal xml round-trips`() {
        val entries = listOf(
            MalEntry(5114, "Fullmetal Alchemist: Brotherhood", 64, 64, 10, MalStatus.Completed),
            MalEntry(52991, "Frieren ]]> edge", null, 3, null, MalStatus.Watching),
        )
        val read = MalXml.read(MalXml.write(entries))
        assertThat(read).containsExactlyElementsIn(entries).inOrder()
    }

    @Test fun `mal export splits a tmdb season into cours`() {
        fun ep(n: Int) = HistoryEntity(n.toLong(), 0, "episode", 1, 100, null, "Show", 2020, 1, n, 24, "")
        val episodes = (1..15).map(::ep)
        val mappings = listOf(
            AnimeMappingEntity(
                anilistId = 1,
                malId = 11,
                tmdbTvId = 100,
                tmdbMovieId = null,
                season = 1,
                episodeOffset = 0,
            ),
            AnimeMappingEntity(
                anilistId = 2,
                malId = 22,
                tmdbTvId = 100,
                tmdbMovieId = null,
                season = 1,
                episodeOffset = 12,
            ),
        )
        fun anime(id: Long, title: String, eps: Int) =
            AnimeItem(id, null, title, null, null, null, null, eps, null, null, emptyList(), null, null)
        val info = mapOf(1L to anime(1, "Cour 1", 12), 2L to anime(2, "Cour 2", 12))

        val result = buildMalEntries(episodes, mappings, info, showRatings = mapOf(100L to 8))

        assertThat(result).containsExactly(
            MalEntry(11, "Cour 1", 12, 12, 8, MalStatus.Completed, aniListId = 1),
            MalEntry(22, "Cour 2", 12, 3, 8, MalStatus.Watching, aniListId = 2),
        ).inOrder()
    }
}
