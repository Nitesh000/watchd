package app.watchd.core.data.backup

import app.watchd.core.data.anime.LibraryItem
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.data.transfer.Csv
import app.watchd.core.data.transfer.MalEntry
import app.watchd.core.data.transfer.MalStatus
import app.watchd.core.data.transfer.MalXml
import app.watchd.core.database.HistoryEntity
import app.watchd.core.database.lists.TitleStatusEntity
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * The files in "Export everything", each in a format another app reads. Pure, so it can be
 * tested; [BackupRepository.exportEverything] gathers the data.
 */
internal object ExportBundle {
    const val BACKUP = "watchd-backup.json"
    const val LETTERBOXD_DIARY = "letterboxd-diary.csv"
    const val LETTERBOXD_WATCHLIST = "letterboxd-watchlist.csv"
    const val MAL_ANIME = "myanimelist-anime.xml"
    const val MAL_MANGA = "myanimelist-manga.xml"
    const val TRAKT = "trakt.json"
    const val LISTS_CSV = "lists.csv"
    const val HISTORY_CSV = "watch-history.csv"
    const val README = "README.txt"

    /** Writes each file into one zip. Names map to their contents; nulls are left out. */
    fun zip(out: OutputStream, files: Map<String, String?>) {
        ZipOutputStream(out.buffered()).use { zip ->
            files.forEach { (name, text) ->
                if (text == null) return@forEach
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
    }

    /**
     * Movies you plan to watch, in the columns Letterboxd's list importer reads (letterboxd.com/import,
     * or "Import" on a list). Letterboxd is films only, so shows stay out.
     */
    fun letterboxdWatchlist(lists: List<TitleStatusEntity>): String = buildString {
        appendLine(Csv.row("Title", "Year", "tmdbID", "imdbID"))
        lists.filter { it.type == "movie" && it.status == WatchStatus.Planning.name }
            .sortedBy { it.addedAt }
            .forEach { appendLine(Csv.row(it.title, it.year, it.tmdbId, it.imdbId)) }
    }

    /** Every title on your lists with every id we know, for spreadsheets and any app that imports by id. */
    fun listsCsv(lists: List<TitleStatusEntity>, zone: ZoneId): String = buildString {
        appendLine(
            Csv.row(*LISTS_HEADER),
        )
        lists.sortedWith(compareBy({ it.status }, { it.title })).forEach {
            appendLine(
                Csv.row(
                    it.title,
                    it.year,
                    it.type,
                    it.status,
                    it.rating,
                    date(it.addedAt, zone),
                    date(it.updatedAt, zone),
                    it.tmdbId,
                    it.imdbId,
                    it.tvdbId,
                    it.traktId,
                ),
            )
        }
    }

    /** Every play, one row each: movies and episodes, with the ids to match them anywhere. */
    fun historyCsv(plays: List<HistoryEntity>): String = buildString {
        appendLine(Csv.row("WatchedAt", "Type", "Title", "Year", "Season", "Episode", "tmdbID", "imdbID", "traktID"))
        plays.sortedBy { it.watchedAt }.forEach {
            appendLine(
                Csv.row(
                    Instant.ofEpochMilli(it.watchedAt).toString(),
                    it.type,
                    it.title,
                    it.year,
                    it.season,
                    it.episode,
                    it.tmdbId,
                    it.imdbId,
                    it.traktId,
                ),
            )
        }
    }

    /** Your AniList anime list as a MyAnimeList export; MAL and AniList both import it. */
    fun malAnime(items: List<LibraryItem>): String = MalXml.write(
        items.mapNotNull { item ->
            MalEntry(
                malId = item.malId ?: return@mapNotNull null,
                title = item.title,
                totalEpisodes = item.total,
                watchedEpisodes = item.progress,
                score = malScore(item.score),
                status = item.status.toMal(),
                aniListId = item.mediaId,
            )
        },
    )

    /** Your AniList manga list as a MyAnimeList manga export. */
    fun malManga(items: List<LibraryItem>): String = buildString {
        val listed = items.filter { it.malId != null }
        appendLine("""<?xml version="1.0" encoding="UTF-8" ?>""")
        appendLine("<myanimelist>")
        appendLine("  <myinfo>")
        appendLine("    <user_export_type>2</user_export_type>")
        appendLine("    <user_total_manga>${listed.size}</user_total_manga>")
        appendLine("  </myinfo>")
        listed.forEach { m ->
            appendLine("  <manga>")
            appendLine("    <manga_mangadb_id>${m.malId}</manga_mangadb_id>")
            appendLine("    <manga_title><![CDATA[${m.title.replace("]]>", "]]]]><![CDATA[>")}]]></manga_title>")
            appendLine("    <manga_volumes>${m.volumes ?: 0}</manga_volumes>")
            appendLine("    <manga_chapters>${m.total ?: 0}</manga_chapters>")
            appendLine("    <my_read_volumes>0</my_read_volumes>")
            appendLine("    <my_read_chapters>${m.progress}</my_read_chapters>")
            appendLine("    <my_score>${malScore(m.score) ?: 0}</my_score>")
            appendLine("    <my_status>${m.status.toMalManga()}</my_status>")
            appendLine("    <update_on_import>1</update_on_import>")
            appendLine("  </manga>")
        }
        appendLine("</myanimelist>")
    }

    /** Which file goes where, written into the zip. */
    fun readme(exportedAt: Instant, files: Set<String>, noMalId: Int): String = buildString {
        appendLine("Watchd export, made $exportedAt")
        appendLine()
        val notes = linkedMapOf(
            BACKUP to "Everything: your lists, settings, Trakt history, ratings and watchlist, and AniList lists. " +
                "Restore it in Watchd: Settings > Data > Restore from backup. Only what's missing comes back.",
            LETTERBOXD_DIARY to
                "Movies you've watched, with dates, ratings and rewatches. Letterboxd: letterboxd.com/import.",
            LETTERBOXD_WATCHLIST to
                "Movies you plan to watch. Letterboxd: open your watchlist (or a new list) and choose Import.",
            MAL_ANIME to "Your AniList anime list in MyAnimeList's format. MyAnimeList: myanimelist.net/import.php " +
                "(MyAnimeList Import). AniList: anilist.co/settings/import. " +
                "Also read by Kitsu and most anime trackers.",
            MAL_MANGA to "Your AniList manga list in MyAnimeList's format, for the same importers as the anime file.",
            TRAKT to "Your Trakt history, ratings and watchlist exactly as Trakt's API returns them. " +
                "Watchd restores from it; apps and scripts that use Trakt's API format read it too.",
            LISTS_CSV to "Every title on your Watchd lists with its status and TMDB, IMDb, TVDB and Trakt ids. " +
                "Opens in any spreadsheet; apps that import by IMDb or TMDB id can use it.",
            HISTORY_CSV to "Every play, movies and episodes, with dates and ids. Opens in any spreadsheet.",
        )
        notes.filterKeys { it in files }.forEach { (name, note) ->
            appendLine(name)
            appendLine("  $note")
            appendLine()
        }
        if (noMalId > 0) {
            appendLine("$noMalId AniList titles have no MyAnimeList id, so they're only in $BACKUP.")
        }
    }

    /** AniList's 0 to 100 as MAL's 0 to 10; 0 means unscored. */
    private fun malScore(score: Int): Int? = if (score <= 0) null else ((score + HALF) / TEN).coerceIn(1, TEN)

    private fun ListStatus.toMal() = when (this) {
        ListStatus.Current, ListStatus.Repeating -> MalStatus.Watching
        ListStatus.Planning -> MalStatus.PlanToWatch
        ListStatus.Completed -> MalStatus.Completed
        ListStatus.Paused -> MalStatus.OnHold
        ListStatus.Dropped -> MalStatus.Dropped
    }

    private fun ListStatus.toMalManga() = when (this) {
        ListStatus.Current, ListStatus.Repeating -> "Reading"
        ListStatus.Planning -> "Plan to Read"
        ListStatus.Completed -> "Completed"
        ListStatus.Paused -> "On-Hold"
        ListStatus.Dropped -> "Dropped"
    }

    private fun date(millis: Long, zone: ZoneId): String? =
        millis.takeIf { it > 0 }?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toString() }

    private val LISTS_HEADER = arrayOf(
        "Title", "Year", "Type", "Status", "Rating10", "Added", "Updated", "tmdbID", "imdbID", "tvdbID", "traktID",
    )
    private const val TEN = 10
    private const val HALF = 5
}
