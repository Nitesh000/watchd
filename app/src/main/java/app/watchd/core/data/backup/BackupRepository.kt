package app.watchd.core.data.backup

import app.watchd.BuildConfig
import app.watchd.core.data.anime.AniListLibrary
import app.watchd.core.data.anime.LibraryItem
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.chunkedByEpisodes
import app.watchd.core.data.auth.TraktAuthStore
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.lists.TitleStatusRepository
import app.watchd.core.data.settings.SettingsBackup
import app.watchd.core.data.transfer.OnTransferProgress
import app.watchd.core.data.transfer.TransferProgress
import app.watchd.core.data.transfer.TransferRepository
import app.watchd.core.data.transfer.TransferStage
import app.watchd.core.database.HistoryDao
import app.watchd.core.database.lists.TitleStatusEntity
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.GraphQlRequest
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktRatingsBody
import app.watchd.core.network.trakt.TraktSyncItems
import app.watchd.core.sync.SyncScheduler
import java.io.IOException
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import retrofit2.HttpException

/** How much a restore brought back. */
data class RestoreResult(
    val lists: Int,
    val movies: Int,
    val episodes: Int,
    val ratings: Int,
    val aniList: Int,
    val settings: Boolean,
)

/**
 * Makes the full backup and restores from it (or from the settings and Trakt files older versions
 * wrote). A restore first works out what's missing ([plan]) and only then changes anything
 * ([apply]), in batches small enough for Trakt's and AniList's rate limits.
 */
@Singleton
class BackupRepository @Inject constructor(
    private val json: Json,
    private val statuses: TitleStatusRepository,
    private val history: HistoryRepository,
    private val historyDao: HistoryDao,
    private val trakt: TraktApi,
    private val auth: TraktAuthStore,
    private val aniList: AniListLibrary,
    private val aniListApi: AniListApi,
    private val settingsBackup: SettingsBackup,
    private val scheduler: SyncScheduler,
    private val transfer: TransferRepository,
    private val clock: Clock,
) {
    /** The full backup as JSON: your lists, settings, Trakt history, ratings and watchlist, and AniList lists. */
    suspend fun export(onProgress: OnTransferProgress = {}): String = backupJson(gather(onProgress))

    /**
     * "Export everything": one zip with the full backup and a file for each other app that can take
     * your data (Letterboxd, MyAnimeList, spreadsheets), and a README saying which goes where.
     */
    suspend fun exportEverything(out: OutputStream, onProgress: OnTransferProgress = {}) {
        val data = gather(onProgress)
        val traktOn = data.trakt != null
        val zone = ZoneId.systemDefault()
        val anime = data.aniList.filter { it.type == LibraryType.Anime }
        val manga = data.aniList.filter { it.type == LibraryType.Manga }
        val files = linkedMapOf(
            ExportBundle.BACKUP to backupJson(data),
            ExportBundle.LETTERBOXD_DIARY to if (traktOn) transfer.letterboxdCsv(zone) else null,
            ExportBundle.LETTERBOXD_WATCHLIST to ExportBundle.letterboxdWatchlist(data.lists),
            ExportBundle.MAL_ANIME to anime.takeIf { it.isNotEmpty() }?.let(ExportBundle::malAnime),
            ExportBundle.MAL_MANGA to manga.takeIf { it.isNotEmpty() }?.let(ExportBundle::malManga),
            ExportBundle.TRAKT to data.trakt?.let { json.encodeToString(JsonObject.serializer(), it) },
            ExportBundle.LISTS_CSV to ExportBundle.listsCsv(data.lists, zone),
            ExportBundle.HISTORY_CSV to if (traktOn) ExportBundle.historyCsv(historyDao.all()) else null,
        )
        val written = files.filterValues { it != null }.keys
        val readme = ExportBundle.readme(data.at, written, data.aniList.count { it.malId == null })
        onProgress(TransferProgress(TransferStage.Writing))
        withContext(Dispatchers.IO) { ExportBundle.zip(out, files + (ExportBundle.README to readme)) }
    }

    private class Gathered(
        val at: Instant,
        val lists: List<TitleStatusEntity>,
        val trakt: JsonObject?,
        val aniList: List<LibraryItem>,
        val settings: JsonObject,
    )

    private suspend fun gather(onProgress: OnTransferProgress): Gathered {
        onProgress(TransferProgress(TransferStage.Refreshing))
        val traktPart = if (auth.session.value != null) {
            buildJsonObject {
                put("exported_at", clock.instant().toString())
                put("source", "Watchd")
                TRAKT_SECTIONS.forEach { section -> put(section.replace('/', '_'), trakt.rawSync(section)) }
            }
        } else {
            null
        }
        val aniListPart = if (aniList.signedIn) {
            LibraryType.entries.flatMap { type -> aniList.collection(type, includeAdult = true) }
        } else {
            emptyList()
        }
        val settings = json.parseToJsonElement(settingsBackup.export()).jsonObject
        return Gathered(clock.instant(), statuses.snapshot(), traktPart, aniListPart, settings)
    }

    private fun backupJson(data: Gathered): String {
        val body = BackupFile.write(
            exportedAt = data.at,
            appVersion = BuildConfig.VERSION_NAME,
            lists = data.lists,
            settings = data.settings,
            trakt = data.trakt,
            aniList = data.aniList.map {
                BackupAniListEntry(
                    it.mediaId,
                    it.type == LibraryType.Manga,
                    it.title,
                    it.status.api,
                    it.progress,
                    it.score,
                )
            },
        )
        return json.encodeToString(JsonObject.serializer(), body)
    }

    /** Reads a backup file. Throws when it isn't one. */
    fun read(text: String): BackupContents {
        val contents = runCatching { BackupFile.read(json.parseToJsonElement(text)) }.getOrNull()
        require(contents != null && !contents.isEmpty) { "This file isn't a Watchd backup, or it's empty" }
        return contents
    }

    /**
     * Works out what's missing. Reads the latest Trakt history and ratings and your AniList lists
     * first; if any of those can't be read it stops, rather than guessing and sending duplicates.
     */
    suspend fun plan(backup: BackupContents, onProgress: OnTransferProgress = {}): RestorePlan {
        onProgress(TransferProgress(TransferStage.Matching))
        val traktNow = if (auth.session.value != null) {
            // Trakt itself, not the phone's copy of the history: a play deleted on trakt.tv is still
            // in that copy, and would then never come back.
            BackupFile.read(
                buildJsonObject {
                    if (backup.watchedMovies.isNotEmpty()) put("watched_movies", trakt.rawSync("watched/movies"))
                    if (backup.watchedShows.isNotEmpty()) put("watched_shows", trakt.rawSync("watched/shows"))
                    if (backup.ratings.isNotEmpty()) put("ratings", trakt.rawSync("ratings"))
                },
            )
        } else {
            null
        }
        val aniListIds = if (aniList.signedIn && backup.aniList.isNotEmpty()) {
            LibraryType.entries.flatMapTo(HashSet()) { type ->
                aniList.collection(type, includeAdult = true).map { it.mediaId }
            }
        } else {
            null
        }
        val local = statuses.snapshot().associateBy { it.type to it.tmdbId }
        return planRestore(backup, local, traktNow, aniListIds)
    }

    suspend fun apply(plan: RestorePlan, choice: RestoreChoice, onProgress: OnTransferProgress = {}): RestoreResult {
        val steps = restoreSteps(plan, choice)
        steps.forEachIndexed { i, step ->
            onProgress(TransferProgress(TransferStage.Sending, i, steps.size))
            step()
        }
        onProgress(TransferProgress(TransferStage.Refreshing))
        if (auth.session.value != null && choice.history) runCatching { history.sync() }
        scheduler.syncNow()
        return RestoreResult(
            lists = if (choice.lists) plan.lists.size else 0,
            movies = if (choice.history) plan.movies.orEmpty().size else 0,
            episodes = if (choice.history) plan.episodeCount else 0,
            ratings = if (choice.ratings) plan.ratingCount else 0,
            aniList = if (choice.aniList) plan.aniList.orEmpty().size else 0,
            settings = choice.settings && plan.settings != null,
        )
    }

    /** Each step is one batch, so progress moves steadily and a failure leaves earlier batches done. */
    private fun restoreSteps(plan: RestorePlan, choice: RestoreChoice): List<suspend () -> Unit> = buildList {
        if (choice.lists) plan.lists.chunked(LIST_CHUNK).forEach { chunk -> add { statuses.upsertAll(chunk) } }
        if (choice.history) {
            plan.movies.orEmpty().chunked(SYNC_CHUNK).forEach { chunk ->
                add { traktWrite { trakt.addToHistory(TraktSyncItems(movies = chunk)) } }
            }
            plan.shows.orEmpty().chunkedByEpisodes(EPISODE_CHUNK).forEach { chunk ->
                add { traktWrite { trakt.addToHistory(TraktSyncItems(shows = chunk)) } }
            }
        }
        if (choice.ratings) addAll(ratingSteps(plan.ratings))
        if (choice.aniList) {
            plan.aniList.orEmpty().chunked(ANILIST_CHUNK).forEach { chunk ->
                add { saveAniList(chunk) }
            }
        }
        val settings = plan.settings
        if (choice.settings && settings != null) {
            add { settingsBackup.restore(json.encodeToString(JsonObject.serializer(), settings)) }
        }
    }

    private fun ratingSteps(ratings: TraktRatingsBody?): List<suspend () -> Unit> = buildList {
        if (ratings == null) return@buildList
        ratings.movies.chunked(SYNC_CHUNK).forEach {
            add { traktWrite { trakt.addRatings(TraktRatingsBody(movies = it)) } }
        }
        ratings.shows.chunked(SYNC_CHUNK).forEach {
            add { traktWrite { trakt.addRatings(TraktRatingsBody(shows = it)) } }
        }
    }

    /** Trakt allows about one write a second; on a 429 it says how long to wait, so wait and retry. */
    private suspend fun traktWrite(call: suspend () -> Unit) {
        var attempt = 0
        while (true) {
            try {
                call()
                delay(WRITE_SPACING_MS)
                return
            } catch (e: HttpException) {
                if (e.code() != HTTP_TOO_MANY || ++attempt > MAX_RETRIES) throw e
                val wait =
                    e.response()?.headers()?.get("Retry-After")?.toLongOrNull()?.times(MILLIS) ?: BACKOFF_MS * attempt
                delay(wait.coerceAtMost(MAX_WAIT_MS))
            }
        }
    }

    /** Up to [ANILIST_CHUNK] entries per request, each with its status, progress and score. */
    private suspend fun saveAniList(chunk: List<BackupAniListEntry>) {
        var attempt = 0
        while (true) {
            try {
                val response = aniListApi.batch(GraphQlRequest(restoreMutation(chunk.size), restoreVariables(chunk)))
                response.errors.firstOrNull()?.let { throw IOException(it.message) }
                delay(WRITE_SPACING_MS)
                return
            } catch (e: HttpException) {
                if (e.code() != HTTP_TOO_MANY || ++attempt > MAX_RETRIES) throw e
                delay(ANILIST_BACKOFF_MS)
            }
        }
    }

    private companion object {
        val TRAKT_SECTIONS = listOf("watched/movies", "watched/shows", "ratings", "watchlist")
        const val LIST_CHUNK = 500
        const val SYNC_CHUNK = 100
        const val EPISODE_CHUNK = 1_000
        const val ANILIST_CHUNK = 20
        const val WRITE_SPACING_MS = 1_100L
        const val HTTP_TOO_MANY = 429
        const val MAX_RETRIES = 5
        const val MILLIS = 1_000L
        const val BACKOFF_MS = 5_000L
        const val ANILIST_BACKOFF_MS = 61_000L
        const val MAX_WAIT_MS = 120_000L
    }
}

/** `mutation ($m0: Int, $s0: MediaListStatus, $p0: Int, $r0: Int, ...) { e0: SaveMediaListEntry(...) { id } }` */
internal fun restoreMutation(count: Int): String {
    val d = "$"
    val params = (0 until count).joinToString(", ") {
        "${d}m$it: Int, ${d}s$it: MediaListStatus, ${d}p$it: Int, ${d}r$it: Int"
    }
    val fields = (0 until count).joinToString(" ") {
        "e$it: SaveMediaListEntry(mediaId: ${d}m$it, status: ${d}s$it, progress: ${d}p$it, scoreRaw: ${d}r$it) { id }"
    }
    return "mutation ($params) { $fields }"
}

internal fun restoreVariables(entries: List<BackupAniListEntry>): JsonObject = buildJsonObject {
    entries.forEachIndexed { i, e ->
        put("m$i", e.mediaId)
        put("s$i", e.status)
        put("p$i", e.progress)
        put("r$i", e.score)
    }
}
