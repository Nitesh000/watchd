package app.watchd.core.data.backup

import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.database.lists.TitleStatusEntity
import app.watchd.core.network.trakt.TraktIds
import java.time.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** A movie in the backup's watch history. */
data class BackupMovie(val ids: TraktIds, val title: String, val year: Int?, val watchedAt: String?)

data class BackupEpisode(val season: Int, val number: Int, val watchedAt: String?)

/** A show and the episodes of it the backup says were watched. */
data class BackupShow(val ids: TraktIds, val title: String, val year: Int?, val episodes: List<BackupEpisode>)

/** A Trakt rating out of 10. [type] is "movie" or "show". */
data class BackupRating(val type: String, val ids: TraktIds, val rating: Int, val ratedAt: String?)

/** A title on the Trakt watchlist when the backup was made. */
data class BackupListed(val type: String, val ids: TraktIds, val title: String, val year: Int?, val listedAt: String?)

/** An AniList list entry. [score] is 0 to 100; [status] an AniList status such as "CURRENT". */
data class BackupAniListEntry(
    val mediaId: Long,
    val manga: Boolean,
    val title: String,
    val status: String,
    val progress: Int,
    val score: Int,
)

/** Everything a backup file holds. Any part can be empty, depending on which file it is. */
data class BackupContents(
    val exportedAt: String? = null,
    val lists: List<TitleStatusEntity> = emptyList(),
    val watchedMovies: List<BackupMovie> = emptyList(),
    val watchedShows: List<BackupShow> = emptyList(),
    val ratings: List<BackupRating> = emptyList(),
    val watchlist: List<BackupListed> = emptyList(),
    val aniList: List<BackupAniListEntry> = emptyList(),
    /** The settings part, as the JSON [app.watchd.core.data.settings.SettingsBackup] reads. */
    val settings: JsonObject? = null,
) {
    val isEmpty: Boolean
        get() = lists.isEmpty() &&
            watchedMovies.isEmpty() &&
            watchedShows.isEmpty() &&
            ratings.isEmpty() &&
            watchlist.isEmpty() &&
            aniList.isEmpty() &&
            settings == null
}

/**
 * Reads and writes Watchd backups. Reads three kinds: the full backup ("watchd-backup-…json"), and
 * the two files automatic backups wrote before it: settings ("watchd-settings-…") and Trakt
 * ("watchd-trakt-…", Trakt's own sync JSON). Damaged or unknown entries are skipped, never guessed.
 */
object BackupFile {
    const val FORMAT = "watchd-backup"
    const val VERSION = 1

    fun read(root: JsonElement): BackupContents {
        val obj = root as? JsonObject ?: return BackupContents()
        // The older settings file is the settings part on its own.
        if (obj["prefs"] is JsonObject && obj["format"] == null) return BackupContents(settings = obj)
        val trakt = (obj["trakt"] as? JsonObject) ?: obj
        return BackupContents(
            exportedAt = obj.str("exported_at"),
            lists = (obj["lists"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.toStatus() },
            watchedMovies = trakt.array("watched_movies").mapNotNull { it.toWatchedMovie() },
            watchedShows = trakt.array("watched_shows").mapNotNull { it.toWatchedShow() },
            ratings = trakt.array("ratings").mapNotNull { it.toRating() },
            watchlist = trakt.array("watchlist").mapNotNull { it.toListed() },
            aniList = (obj["anilist"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.toAniList() },
            settings = obj["settings"] as? JsonObject,
        )
    }

    /** The full backup. [trakt] holds Trakt's raw sync sections, keyed like the older Trakt file. */
    fun write(
        exportedAt: Instant,
        appVersion: String,
        lists: List<TitleStatusEntity>,
        settings: JsonObject,
        trakt: JsonObject?,
        aniList: List<BackupAniListEntry>,
    ): JsonObject = buildJsonObject {
        put("format", FORMAT)
        put("version", VERSION)
        put("exported_at", exportedAt.toString())
        put("app_version", appVersion)
        put(
            "lists",
            buildJsonArray {
                lists.forEach { e -> add(e.toJson()) }
            },
        )
        put("settings", settings)
        trakt?.let { put("trakt", it) }
        put(
            "anilist",
            buildJsonArray {
                aniList.forEach { a ->
                    add(
                        buildJsonObject {
                            put("media_id", a.mediaId)
                            put("type", if (a.manga) "MANGA" else "ANIME")
                            put("title", a.title)
                            put("status", a.status)
                            put("progress", a.progress)
                            put("score", a.score)
                        },
                    )
                }
            },
        )
    }
}

private fun TitleStatusEntity.toJson() = buildJsonObject {
    put("type", type)
    put("tmdb", tmdbId)
    traktId?.let { put("trakt", it) }
    imdbId?.let { put("imdb", it) }
    tvdbId?.let { put("tvdb", it) }
    put("title", title)
    year?.let { put("year", it) }
    posterPath?.let { put("poster", it) }
    put("status", status)
    put("manual", manual)
    put("added_at", addedAt)
    put("updated_at", updatedAt)
    rating?.let { put("rating", it) }
}

private fun JsonObject.toStatus(): TitleStatusEntity? {
    val type = str("type")?.takeIf { it == "movie" || it == "show" } ?: return null
    val tmdb = long("tmdb")?.takeIf { it > 0 } ?: return null
    val status = WatchStatus.from(str("status")) ?: return null
    val added = long("added_at") ?: 0L
    return TitleStatusEntity(
        type = type,
        tmdbId = tmdb,
        traktId = long("trakt"),
        imdbId = str("imdb"),
        tvdbId = long("tvdb"),
        title = str("title").orEmpty(),
        year = int("year"),
        posterPath = str("poster"),
        status = status.name,
        manual = (this["manual"] as? JsonPrimitive)?.booleanOrNull ?: false,
        addedAt = added,
        updatedAt = long("updated_at") ?: added,
        rating = int("rating")?.takeIf { it in 1..MAX_RATING },
    )
}

private fun JsonElement.toWatchedMovie(): BackupMovie? {
    val o = this as? JsonObject ?: return null
    val movie = o["movie"] as? JsonObject ?: return null
    val ids = movie.ids() ?: return null
    return BackupMovie(ids, movie.str("title").orEmpty(), movie.int("year"), o.str("last_watched_at"))
}

private fun JsonElement.toWatchedShow(): BackupShow? {
    val o = this as? JsonObject ?: return null
    val show = o["show"] as? JsonObject ?: return null
    val ids = show.ids() ?: return null
    val episodes = o.array("seasons").flatMap { s ->
        val season = (s as? JsonObject) ?: return@flatMap emptyList()
        val number = season.int("number") ?: return@flatMap emptyList()
        season.array("episodes").mapNotNull { e ->
            val ep = e as? JsonObject ?: return@mapNotNull null
            BackupEpisode(number, ep.int("number") ?: return@mapNotNull null, ep.str("last_watched_at"))
        }
    }
    return BackupShow(ids, show.str("title").orEmpty(), show.int("year"), episodes)
}

/** A Trakt list item of a movie or a show: the wrapper, its type, the title and its ids. */
private class TypedItem(val wrapper: JsonObject, val type: String, val item: JsonObject, val ids: TraktIds)

private fun JsonElement.typedItem(): TypedItem? {
    val o = this as? JsonObject ?: return null
    val type = o.str("type")?.takeIf { it == "movie" || it == "show" } ?: return null
    val item = o[type] as? JsonObject ?: return null
    return item.ids()?.let { TypedItem(o, type, item, it) }
}

private fun JsonElement.toRating(): BackupRating? {
    val t = typedItem() ?: return null
    val rating = t.wrapper.int("rating")?.takeIf { it in 1..MAX_RATING } ?: return null
    return BackupRating(t.type, t.ids, rating, t.wrapper.str("rated_at"))
}

private fun JsonElement.toListed(): BackupListed? {
    val t = typedItem() ?: return null
    return BackupListed(t.type, t.ids, t.item.str("title").orEmpty(), t.item.int("year"), t.wrapper.str("listed_at"))
}

private fun JsonObject.toAniList(): BackupAniListEntry? {
    val id = long("media_id")?.takeIf { it > 0 } ?: return null
    val status = str("status")?.takeIf { it in ANILIST_STATUSES } ?: return null
    return BackupAniListEntry(
        mediaId = id,
        manga = str("type") == "MANGA",
        title = str("title").orEmpty(),
        status = status,
        progress = (int("progress") ?: 0).coerceAtLeast(0),
        score = (int("score") ?: 0).coerceIn(0, MAX_SCORE),
    )
}

/** Trakt ids; null when there isn't a single usable one. */
private fun JsonObject.ids(): TraktIds? {
    val ids = this["ids"] as? JsonObject ?: return null
    val result = TraktIds(
        trakt = ids.long("trakt"),
        slug = ids.str("slug"),
        imdb = ids.str("imdb"),
        tmdb = ids.long("tmdb"),
        tvdb = ids.long("tvdb"),
    )
    return result.takeIf { it.trakt != null || it.tmdb != null || it.imdb != null || it.tvdb != null }
}

private fun JsonObject.array(key: String): List<JsonElement> = (this[key] as? JsonArray).orEmpty()

private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull

private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull

private const val MAX_RATING = 10
private const val MAX_SCORE = 100
private val ANILIST_STATUSES = setOf("CURRENT", "PLANNING", "COMPLETED", "DROPPED", "PAUSED", "REPEATING")
