package app.watchd.core.data.anime

import app.watchd.core.data.auth.AniListAuthStore
import app.watchd.core.data.history.TYPE_EPISODE
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.data.transfer.buildMalEntries
import app.watchd.core.database.AnimeMappingDao
import app.watchd.core.database.HistoryDao
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.AniListEntryDto
import app.watchd.core.network.anilist.AniListQueries
import app.watchd.core.network.anilist.GraphQlRequest
import app.watchd.core.network.anilist.GraphQlResponse
import app.watchd.core.sync.SyncHook
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class LibraryType(val api: String) { Anime("ANIME"), Manga("MANGA") }

/** AniList list statuses, in the order AniList shows them. */
enum class ListStatus(val api: String) {
    Current("CURRENT"),
    Repeating("REPEATING"),
    Planning("PLANNING"),
    Completed("COMPLETED"),
    Paused("PAUSED"),
    Dropped("DROPPED"),
    ;

    companion object {
        fun from(api: String?): ListStatus? = entries.firstOrNull { it.api == api }
    }
}

/** The user's entry for one title. [score] is 0 to 100; 0 means not scored. [id] is null when not listed. */
data class ListEntry(
    val id: Long?,
    val mediaId: Long,
    val status: ListStatus?,
    val progress: Int,
    val score: Int,
    val total: Int?,
    /** Progress counts chapters rather than episodes. */
    val manga: Boolean = false,
    /** Your custom list names, in your order, and whether this entry is on each. */
    val customLists: Map<String, Boolean> = emptyMap(),
)

data class LibraryItem(
    val entryId: Long,
    val mediaId: Long,
    val type: LibraryType,
    val title: String,
    val coverUrl: String?,
    val status: ListStatus,
    val progress: Int,
    val total: Int?,
    val score: Int,
    val format: String?,
    val year: Int?,
    val siteUrl: String?,
    val nextEpisode: Int?,
    val nextAiringAt: Instant?,
    val updatedAt: Long,
    /** The MyAnimeList id, for MAL-format exports. */
    val malId: Long? = null,
    /** Manga volumes in all. */
    val volumes: Int? = null,
)

/**
 * The signed-in user's AniList lists: read and edit entries, load whole collections, and push
 * anime progress tracked on Trakt to AniList after each sync.
 */
@Singleton
class AniListLibrary @Inject constructor(
    private val api: AniListApi,
    private val auth: AniListAuthStore,
    private val historyDao: HistoryDao,
    private val mappingDao: AnimeMappingDao,
    private val anime: AnimeRepository,
    private val settings: SettingsRepository,
) : SyncHook {
    val signedIn: Boolean get() = auth.currentToken() != null

    suspend fun entry(mediaId: Long): ListEntry {
        val response = api.listEntry(
            request(
                AniListQueries.LIST_ENTRY,
                buildJsonObject {
                    put("id", mediaId)
                },
            ),
        ).orThrow()
        val media = response.media ?: throw IOException("Media $mediaId not found")
        val manga = media.type == LibraryType.Manga.api
        val total = if (manga) media.chapters else media.episodes
        val options = response.viewer?.mediaListOptions
        val names = (if (manga) options?.mangaList else options?.animeList)?.customLists.orEmpty().filterNotNull()
        val on = media.mediaListEntry?.customLists.orEmpty()
        return media.mediaListEntry.toEntry(mediaId, total)
            .copy(manga = manga, customLists = (names + on.keys).distinct().associateWith { on[it] == true })
    }

    /** Puts the entry on exactly the custom lists in [names]. */
    suspend fun setCustomLists(current: ListEntry, names: Set<String>): ListEntry {
        val vars = buildJsonObject {
            put("mediaId", current.mediaId)
            put("lists", JsonArray(names.map(::JsonPrimitive)))
        }
        val saved = api.saveListEntry(request(AniListQueries.SET_CUSTOM_LISTS, vars)).orThrow().entry
        return current.withSaved(saved)
    }

    /** Adds a custom list to your AniList options, then puts the entry on it. */
    suspend fun addCustomList(current: ListEntry, name: String): ListEntry {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed in current.customLists) return current
        val all = current.customLists.keys + trimmed
        val query = if (current.manga) {
            AniListQueries.SET_MANGA_CUSTOM_LIST_NAMES
        } else {
            AniListQueries.SET_ANIME_CUSTOM_LIST_NAMES
        }
        api.save(request(query, buildJsonObject { put("lists", JsonArray(all.map(::JsonPrimitive))) })).orThrow()
        val on = current.customLists.filterValues { it }.keys + trimmed
        return setCustomLists(current.copy(customLists = current.customLists + (trimmed to false)), on)
    }

    private fun ListEntry.withSaved(saved: AniListEntryDto?): ListEntry {
        val on = saved?.customLists
        val lists = if (on ==
            null
        ) {
            customLists
        } else {
            (customLists.keys + on.keys).distinct().associateWith { on[it] == true }
        }
        return saved.toEntry(mediaId, total).copy(manga = manga, customLists = lists)
    }

    /** Adds or updates the entry. Progress is clamped to the total when AniList knows it. */
    suspend fun save(current: ListEntry, status: ListStatus?, progress: Int, score: Int): ListEntry {
        val clamped = progress.coerceIn(0, current.total ?: Int.MAX_VALUE)
        val vars = buildJsonObject {
            put("mediaId", current.mediaId)
            put("status", (status ?: ListStatus.Current).api)
            put("progress", clamped)
            put("scoreRaw", score.coerceIn(0, MAX_SCORE))
        }
        val saved = api.saveListEntry(request(AniListQueries.SAVE_LIST_ENTRY, vars)).orThrow().entry
        return current.withSaved(saved)
    }

    suspend fun delete(entry: ListEntry): ListEntry {
        val id = entry.id ?: return entry
        api.deleteListEntry(request(AniListQueries.DELETE_LIST_ENTRY, buildJsonObject { put("id", id) })).orThrow()
        return entry.copy(
            id = null,
            status = null,
            progress = 0,
            score = 0,
            customLists = entry.customLists.mapValues {
                false
            },
        )
    }

    suspend fun collection(type: LibraryType, includeAdult: Boolean): List<LibraryItem> {
        val userId = auth.session.value?.userId ?: throw IOException("Not signed in to AniList")
        val vars = buildJsonObject {
            put("userId", userId)
            put("type", type.api)
        }
        val lists = api.listCollection(request(AniListQueries.LIST_COLLECTION, vars)).orThrow().collection?.lists
        return lists.orEmpty().filterNotNull().filterNot { it.isCustomList }
            .flatMap { it.entries.filterNotNull() }
            .mapNotNull { it.toItem(type) }
            .filter { includeAdult || !it.adult }
            .map { it.item }
            .distinctBy { it.entryId }
    }

    override suspend fun afterSync() {
        if (!signedIn || !settings.settings.first().syncAniListProgress) return
        runCatching { pushTraktProgress() }
    }

    /**
     * For every mapped anime watched on Trakt, raises the AniList progress to the number of episodes
     * watched there. Progress only goes up, and completed or dropped entries are left alone.
     */
    suspend fun pushTraktProgress(
        listed: List<LibraryItem>? = null,
        limit: Int = MAX_PUSHES_PER_SYNC,
    ): Int {
        val episodes = historyDao.byType(TYPE_EPISODE)
        val showIds = episodes.mapNotNull { it.tmdbId }.distinct()
        if (showIds.isEmpty()) return 0
        val maps = showIds.chunked(SQL_CHUNK).flatMap { mappingDao.byTmdbTv(it) }
        val info = anime.byIds(maps.map { it.anilistId }).associateBy { it.aniListId }
        val watched = buildMalEntries(episodes, maps, info, emptyMap())
        val current = (listed ?: collection(LibraryType.Anime, includeAdult = true)).associateBy { it.mediaId }
        val updates = planProgressPush(
            watched.mapNotNull { e ->
                e.aniListId?.let { it to e.watchedEpisodes }
            },
            current,
        )
            .take(limit)
            .map { (mediaId, progress) ->
                val total = info[mediaId]?.episodes
                val status = when {
                    total != null && progress >= total -> ListStatus.Completed
                    current[mediaId]?.status == ListStatus.Repeating -> ListStatus.Repeating
                    else -> ListStatus.Current
                }
                ProgressUpdate(mediaId, status, progress)
            }
        saveProgress(updates)
        return updates.size
    }

    /**
     * Saves many progress changes in as few requests as possible: up to [BATCH] aliased
     * SaveMediaListEntry mutations per request, so a big sync costs a handful of AniList calls,
     * not one per title. Scores and custom lists are left as they are.
     */
    suspend fun saveProgress(updates: List<ProgressUpdate>) {
        updates.chunked(BATCH).forEach { chunk ->
            api.batch(GraphQlRequest(batchProgressMutation(chunk.size), batchProgressVariables(chunk))).orThrow()
        }
    }

    private fun request(query: String, variables: JsonObject) = GraphQlRequest(query, variables)

    private fun <T> GraphQlResponse<T>.orThrow(): T {
        errors.firstOrNull()?.let { throw IOException(it.message) }
        return data ?: throw IOException("Empty AniList response")
    }

    private class Listed(val item: LibraryItem, val adult: Boolean)

    private fun AniListEntryDto.toItem(type: LibraryType): Listed? {
        val media = media ?: return null
        val status = ListStatus.from(status) ?: return null
        val item = LibraryItem(
            entryId = id,
            mediaId = media.id,
            type = type,
            title = media.title.display,
            coverUrl = media.coverImage?.extraLarge ?: media.coverImage?.large,
            status = status,
            progress = progress ?: 0,
            total = if (type == LibraryType.Manga) media.chapters else media.episodes,
            score = score?.toInt() ?: 0,
            format = media.format,
            year = media.seasonYear,
            siteUrl = media.siteUrl,
            nextEpisode = media.nextAiringEpisode?.episode,
            nextAiringAt = media.nextAiringEpisode?.airingAt?.let(Instant::ofEpochSecond),
            updatedAt = updatedAt ?: 0,
            malId = media.idMal,
            volumes = media.volumes,
        )
        return Listed(item, media.isAdult)
    }

    private companion object {
        const val MAX_SCORE = 100
        const val SQL_CHUNK = 500

        /** Titles raised after an automatic sync; the manual sync in Settings does them all. */
        const val MAX_PUSHES_PER_SYNC = 30

        /** Mutations per AniList request. AniList limits requests a minute, so one request does many. */
        const val BATCH = 25
    }
}

private fun AniListEntryDto?.toEntry(mediaId: Long, total: Int?) = ListEntry(
    id = this?.id,
    mediaId = mediaId,
    status = ListStatus.from(this?.status),
    progress = this?.progress ?: 0,
    score = this?.score?.toInt() ?: 0,
    total = total,
)

/**
 * Which AniList entries to raise: (mediaId, progress) pairs where Trakt has more episodes watched
 * than AniList, skipping entries the user finished or dropped there.
 */
internal fun planProgressPush(watched: List<Pair<Long, Int>>, current: Map<Long, LibraryItem>): List<Pair<Long, Int>> =
    watched.groupBy({ it.first }, { it.second }).mapValues { (_, counts) -> counts.max() }
        .filter { (mediaId, count) ->
            val entry = current[mediaId]
            when {
                entry == null -> true
                entry.status == ListStatus.Completed || entry.status == ListStatus.Dropped -> false
                else -> count > entry.progress
            }
        }
        .toList()

/** One AniList progress change for [AniListLibrary.saveProgress]. */
data class ProgressUpdate(val mediaId: Long, val status: ListStatus, val progress: Int)

/** `mutation ($m0: Int, $s0: MediaListStatus, $p0: Int, ...) { e0: SaveMediaListEntry(...) { id } ... }` */
internal fun batchProgressMutation(count: Int): String {
    val d = "$"
    val params = (0 until count).joinToString(", ") { "${d}m$it: Int, ${d}s$it: MediaListStatus, ${d}p$it: Int" }
    val fields = (0 until count).joinToString(" ") {
        "e$it: SaveMediaListEntry(mediaId: ${d}m$it, status: ${d}s$it, progress: ${d}p$it) { id }"
    }
    return "mutation ($params) { $fields }"
}

internal fun batchProgressVariables(updates: List<ProgressUpdate>): JsonObject = buildJsonObject {
    updates.forEachIndexed { i, u ->
        put("m$i", u.mediaId)
        put("s$i", u.status.api)
        put("p$i", u.progress)
    }
}
