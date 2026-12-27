package app.watchd.core.data.anime

import app.watchd.core.common.AnimeSeason
import app.watchd.core.data.credits.StudioLogos
import app.watchd.core.model.AiringEntry
import app.watchd.core.model.AnimeCharacter
import app.watchd.core.model.AnimeDetails
import app.watchd.core.model.AnimeItem
import app.watchd.core.model.AnimeLink
import app.watchd.core.model.AnimeRef
import app.watchd.core.model.AnimeReview
import app.watchd.core.model.AnimeTag
import app.watchd.core.model.Company
import app.watchd.core.model.CompanyKind
import app.watchd.core.model.Person
import app.watchd.core.model.RecommendationVote
import app.watchd.core.model.Video
import app.watchd.core.network.anilist.AniAiringSchedule
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.AniListQueries
import app.watchd.core.network.anilist.AniMediaDetailDto
import app.watchd.core.network.anilist.AniMediaDto
import app.watchd.core.network.anilist.AniMediaRef
import app.watchd.core.network.anilist.GraphQlRequest
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class AnimeRepository @Inject constructor(
    private val api: AniListApi,
    private val logos: StudioLogos,
) {
    private companion object {
        const val BATCH = 50
        const val BROWSE_PAGE = 30
        const val TOP_COUNT = 20
        const val MAX_SEEDS = 8
        const val SEED_WEIGHT = 1000
        const val SECONDS_PER_DAY = 86_400L
        const val AIRING_FOR_PAGES = 4
    }

    suspend fun seasonal(season: AnimeSeason, page: Int = 1, includeAdult: Boolean = false): List<AnimeItem> {
        val response = api.seasonal(
            GraphQlRequest(
                query = AniListQueries.SEASONAL,
                variables = buildJsonObject {
                    put("season", season.season.name)
                    put("year", season.year)
                    put("page", page)
                    put("isAdult", includeAdult)
                },
            ),
        )
        response.errors.firstOrNull()?.let { throw IOException(it.message) }
        return response.data?.page?.media.orEmpty().map { it.toAnimeItem() }
    }

    @Volatile private var tagCache: List<FilterTag>? = null

    /** AniList's tags, fetched once per run. Groups are short: "Theme-Romance" becomes "Romance". */
    suspend fun tags(): List<FilterTag> {
        tagCache?.let { return it }
        val response = api.tags(GraphQlRequest(AniListQueries.TAGS, buildJsonObject {}))
        response.errors.firstOrNull()?.let { throw IOException(it.message) }
        return response.data?.tags.orEmpty().map { tag ->
            val parts = tag.category.orEmpty().split('-')
            val group = if (parts.firstOrNull() == "Theme" && parts.size > 1) parts[1] else parts.first()
            FilterTag(tag.name, group.ifBlank { "Other" }, tag.isAdult)
        }.also { tagCache = it }
    }

    /** One page of the browse screen. Only the filters that are set go into the request. */
    suspend fun browse(query: AnimeQuery, page: Int, perPage: Int = BROWSE_PAGE): AnimePage {
        val (media, hasNext) = browseMedia(query, page, perPage)
        return AnimePage(media.map { it.toAnimeItem() }, hasNext)
    }

    /** [browse] with AniList's own records, which carry the sort keys for merging lists. */
    suspend fun browseMedia(
        query: AnimeQuery,
        page: Int,
        perPage: Int = BROWSE_PAGE,
    ): Pair<List<AniMediaDto>, Boolean> {
        val response = api.seasonal(
            GraphQlRequest(
                query = AniListQueries.BROWSE,
                variables = buildJsonObject {
                    put("page", page)
                    put("perPage", perPage)
                    query.search.trim().takeIf { it.isNotEmpty() }?.let { put("search", it) }
                    // AniList ranks by relevance when searching unless a sort says otherwise.
                    put("sort", JsonArray(listOf(JsonPrimitive(query.sort.aniList), JsonPrimitive("ID_DESC"))))
                    if (query.formats.isNotEmpty()) {
                        put("format", JsonArray(query.formats.map { JsonPrimitive(it.aniList) }))
                    }
                    query.status?.let { put("status", it.aniList) }
                    put("type", if (query.manga) MANGA else ANIME)
                    putWhen(query)
                    if (query.genres.isNotEmpty()) put("genres", JsonArray(query.genres.map { JsonPrimitive(it) }))
                    if (query.excludedGenres.isNotEmpty()) {
                        put("genresNot", JsonArray(query.excludedGenres.map { JsonPrimitive(it) }))
                    }
                    query.minScore?.let { put("minScore", it) }
                    query.country?.let { put("country", it.code) }
                    if (!query.includeAdult) put("isAdult", false)
                    putAdvanced(query)
                },
            ),
        )
        response.errors.firstOrNull()?.let { throw IOException(it.message) }
        val data = response.data?.page
        return data?.media.orEmpty() to (data?.pageInfo?.hasNextPage == true)
    }

    /**
     * The most-trending anime over [window], from AniList's daily trend points summed per show
     * (a show that trended all week beats a one-day spike).
     */
    suspend fun topTrending(window: TrendWindow, now: Instant, includeAdult: Boolean): List<AnimeItem> {
        val since = now.minusSeconds(window.days * SECONDS_PER_DAY).epochSecond
        val totals = LinkedHashMap<Long, Pair<AniMediaDto, Long>>()
        var page = 1
        var hasNext = true
        while (hasNext && page <= window.pages) {
            val response = api.trends(
                GraphQlRequest(
                    AniListQueries.TRENDS,
                    buildJsonObject {
                        put("since", since)
                        put("page", page)
                    },
                ),
            )
            response.errors.firstOrNull()?.let { throw IOException(it.message) }
            val data = response.data?.page
            data?.mediaTrends.orEmpty().forEach { trend ->
                val media = trend.media ?: return@forEach
                if (media.type != "ANIME" || (media.isAdult && !includeAdult)) return@forEach
                val previous = totals[trend.mediaId]?.second ?: 0L
                totals[trend.mediaId] = media to previous + trend.trending
            }
            hasNext = data?.pageInfo?.hasNextPage == true
            page++
        }
        return totals.values.sortedByDescending { it.second }.take(TOP_COUNT).map { it.first.toAnimeItem() }
    }

    /**
     * Shows recommended across [seedIds], ranked by how many seeds recommend them and by the
     * community rating of each recommendation. Seeds and [exclude] are left out.
     */
    suspend fun recommendedFor(seedIds: List<Long>, exclude: Set<Long>, includeAdult: Boolean): List<AnimeItem> {
        if (seedIds.isEmpty()) return emptyList()
        val response = api.recommendations(
            GraphQlRequest(
                AniListQueries.RECOMMENDATIONS,
                buildJsonObject { put("ids", JsonArray(seedIds.take(MAX_SEEDS).map { JsonPrimitive(it) })) },
            ),
        )
        response.errors.firstOrNull()?.let { throw IOException(it.message) }
        val scores = LinkedHashMap<Long, Pair<AniMediaDto, Int>>()
        response.data?.page?.media.orEmpty().forEach { seed ->
            seed.recommendations.nodes.forEach { node ->
                val media = node.mediaRecommendation ?: return@forEach
                if (media.type != "ANIME" || media.id in exclude || media.id in seedIds) return@forEach
                if (media.isAdult && !includeAdult) return@forEach
                val previous = scores[media.id]?.second ?: 0
                scores[media.id] = media to previous + SEED_WEIGHT + node.rating.coerceAtLeast(0)
            }
        }
        return scores.values.sortedByDescending { it.second }.take(TOP_COUNT).map { it.first.toAnimeItem() }
    }

    /** Card data for many AniList ids, 50 per request. */
    suspend fun byIds(ids: Collection<Long>): List<AnimeItem> = ids.distinct().chunked(BATCH).flatMap { chunk ->
        val response = api.seasonal(
            GraphQlRequest(
                query = AniListQueries.BY_IDS,
                variables = buildJsonObject {
                    put("ids", JsonArray(chunk.map { JsonPrimitive(it) }))
                    put("page", 1)
                },
            ),
        )
        response.errors.firstOrNull()?.let { throw IOException(it.message) }
        response.data?.page?.media.orEmpty().map { it.toAnimeItem() }
    }

    suspend fun details(id: Long): AnimeDetails {
        val response = api.mediaDetail(GraphQlRequest(AniListQueries.MEDIA_DETAIL, buildJsonObject { put("id", id) }))
        response.errors.firstOrNull()?.let { throw IOException(it.message) }
        val details = response.data?.media?.toDetails() ?: throw IOException("Anime $id not found")
        return details.copy(companies = logos.withLogos(details.companies)).also { recent.put(id, it) }
    }

    /**
     * The page just loaded, from memory, so opening one of its rows in full (cast, studios…)
     * costs no AniList request; loads it when it isn't there.
     */
    suspend fun recentDetails(id: Long): AnimeDetails = recent.get(id) ?: details(id)

    private val recent = RecentPages<AnimeDetails>()

    /** Airings of [ids] between [from] and [to], 50 shows per request. */
    suspend fun airingFor(ids: Collection<Long>, from: Instant, to: Instant): List<AiringEntry> =
        ids.distinct().chunked(BATCH).flatMap { chunk ->
            val all = mutableListOf<AiringEntry>()
            var page = 1
            var hasNext = true
            while (hasNext && page <= AIRING_FOR_PAGES) {
                val response = api.airing(
                    GraphQlRequest(
                        AniListQueries.AIRING_FOR,
                        buildJsonObject {
                            put("ids", JsonArray(chunk.map { JsonPrimitive(it) }))
                            put("from", from.epochSecond)
                            put("to", to.epochSecond)
                            put("page", page)
                        },
                    ),
                )
                response.errors.firstOrNull()?.let { throw IOException(it.message) }
                val data = response.data?.page
                all += data?.airingSchedules.orEmpty().map { it.toEntry() }
                hasNext = data?.pageInfo?.hasNextPage == true
                page++
            }
            all
        }.distinctBy { it.scheduleId }

    /** Episodes airing between [from] and [to], across up to [maxPages] pages of 50. */
    suspend fun airing(from: Instant, to: Instant, includeAdult: Boolean, maxPages: Int = 4): List<AiringEntry> {
        val all = mutableListOf<AiringEntry>()
        var page = 1
        var hasNext = true
        while (hasNext && page <= maxPages) {
            val response = api.airing(
                GraphQlRequest(
                    AniListQueries.AIRING,
                    buildJsonObject {
                        put("from", from.epochSecond)
                        put("to", to.epochSecond)
                        put("page", page)
                    },
                ),
            )
            response.errors.firstOrNull()?.let { throw IOException(it.message) }
            val data = response.data?.page
            all += data?.airingSchedules.orEmpty().filter { includeAdult || !it.media.isAdult }.map { it.toEntry() }
            hasNext = data?.pageInfo?.hasNextPage == true
            page++
        }
        // Pages can repeat an airing when the schedule shifts between requests; lists key on its id.
        return all.distinctBy { it.scheduleId }
    }
}

/** Season and year for anime; for manga (no seasons) the year matches the start date as FuzzyDateInt yyyymmdd. */
private fun kotlinx.serialization.json.JsonObjectBuilder.putWhen(query: AnimeQuery) {
    val year = query.year
    if (query.manga) {
        if (year != null) {
            put("startFrom", year * FUZZY_YEAR)
            put("startTo", (year + 1) * FUZZY_YEAR)
        }
    } else {
        query.season?.let { put("season", it.name) }
        year?.let { put("year", it) }
    }
}

/**
 * The advanced filters. AniList's `_greater` and `_lesser` are strict, so inclusive bounds move
 * out by one.
 */
private fun kotlinx.serialization.json.JsonObjectBuilder.putAdvanced(query: AnimeQuery) {
    fun strings(values: Collection<String>) = JsonArray(values.map { JsonPrimitive(it) })
    if (query.tags.isNotEmpty()) put("tags", strings(query.tags))
    if (query.excludedTags.isNotEmpty()) put("tagsNot", strings(query.excludedTags))
    if (query.strongTags && query.tags.isNotEmpty()) put("tagRank", STRONG_TAG_RANK)
    if (query.sources.isNotEmpty()) put("sources", strings(query.sources.map { it.aniList }))
    putRanges(query)
    if (query.hideOnList) put("onList", false)
}

private fun kotlinx.serialization.json.JsonObjectBuilder.putRanges(query: AnimeQuery) {
    val (more, less) = if (query.manga) "chaptersMore" to "chaptersLess" else "episodesMore" to "episodesLess"
    query.lengthMin?.let { put(more, it - 1) }
    query.lengthMax?.let { put(less, it + 1) }
    if (!query.manga) {
        query.durationMin?.let { put("durationMore", it - 1) }
        query.durationMax?.let { put("durationLess", it + 1) }
    }
    // A window replaces the single year (and season).
    query.yearFrom?.let { put("startFrom", it * FUZZY_YEAR - 1) }
    query.yearTo?.let { put("startTo", (it + 1) * FUZZY_YEAR) }
    query.minPopularity?.let { put("popularityMore", it - 1) }
}

private const val STRONG_TAG_RANK = 60
private const val FUZZY_YEAR = 10_000

data class AnimePage(val items: List<AnimeItem>, val hasNext: Boolean)

internal fun AniMediaDto.toAnimeItem() = AnimeItem(
    aniListId = id,
    malId = idMal,
    title = title.display,
    coverUrl = coverImage?.extraLarge ?: coverImage?.large,
    bannerUrl = bannerImage,
    coverColor = coverImage?.color,
    score = averageScore,
    episodes = episodes,
    format = format,
    studio = studios?.nodes?.firstOrNull()?.name,
    genres = genres,
    nextEpisode = nextAiringEpisode?.episode,
    nextAiringAt = nextAiringEpisode?.airingAt?.let(Instant::ofEpochSecond),
    chapters = chapters,
    volumes = volumes,
    manga = type == MANGA,
)

private const val SCORE_BUCKETS = 10
private const val SCORE_STEP = 10
private val HTML_TAG = Regex("<[^>]+>")
private val BLANK_LINES = Regex("\n{3,}")

/** AniList descriptions contain light HTML (<br>, <i>) even with asHtml: false. */
internal fun cleanDescription(raw: String?): String? = raw
    ?.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
    ?.replace(HTML_TAG, "")
    ?.replace("&amp;", "&")?.replace("&quot;", "\"")?.replace("&#039;", "'")?.replace("&lt;", "<")?.replace("&gt;", ">")
    ?.replace(BLANK_LINES, "\n\n")
    ?.trim()
    ?.takeIf { it.isNotEmpty() }

internal fun AniMediaDetailDto.toDetails() = AnimeDetails(
    id = id,
    malId = idMal,
    title = title.display,
    romaji = title.romaji?.takeIf { it != title.display },
    native = title.native,
    coverUrl = coverImage?.extraLarge ?: coverImage?.large,
    bannerUrl = bannerImage,
    coverColor = coverImage?.color,
    description = cleanDescription(description),
    format = format,
    status = status,
    episodes = episodes,
    durationMinutes = duration,
    season = season,
    seasonYear = seasonYear,
    score = averageScore,
    popularity = popularity,
    genres = genres,
    tags = tags.sortedByDescending {
        it.rank
    }.map { AnimeTag(it.name, it.rank, it.isMediaSpoiler || it.isGeneralSpoiler, it.category) },
    studio = studios?.nodes?.firstOrNull()?.name,
    nextEpisode = nextAiringEpisode?.episode,
    nextAiringAt = nextAiringEpisode?.airingAt?.let(Instant::ofEpochSecond),
    scoreDistribution = (1..SCORE_BUCKETS).map { bucket ->
        stats?.scoreDistribution?.firstOrNull { it.score == bucket * SCORE_STEP }?.amount ?: 0
    },
    statusDistribution = stats?.statusDistribution.orEmpty().associate { it.status to it.amount },
    characters = characterList(),
    // Same-medium relations only: a manga page lists sequels and spin-offs, not the anime adaptation.
    relations = relations?.edges.orEmpty().filter { it.node.type == (type ?: ANIME) }.map {
        it.node.toRef(it.relationType)
    },
    recommendations = recommendations?.nodes.orEmpty().mapNotNull { node ->
        node.mediaRecommendation?.toRef(null)?.copy(vote = RecommendationVote(node.rating, voteOf(node.userRating)))
    },
    streamingLinks = externalLinks.filter {
        it.type == "STREAMING"
    }.map { AnimeLink(it.site, it.url, it.color, it.icon) },
    reviews = reviewList(),
    trailer = trailer?.takeIf { it.site == "youtube" }?.id?.takeIf { it.isNotBlank() }
        ?.let { Video(name = "Trailer", youtubeKey = it, type = "Trailer") },
    siteUrl = siteUrl,
    manga = type == MANGA,
    chapters = chapters,
    volumes = volumes,
    startYear = startDate?.year,
    authors = authorNames(),
    credits = keyStaff(),
    companies = studioCompanies(),
)

private fun AniMediaDetailDto.characterList() = characters?.edges.orEmpty().map { edge ->
    val va = edge.voiceActors.firstOrNull()
    AnimeCharacter(
        id = edge.node.id,
        name = edge.node.name.userPreferred.orEmpty(),
        role = edge.role,
        imageUrl = edge.node.image?.large,
        voiceActor = va?.name?.userPreferred,
        voiceActorImageUrl = va?.image?.large,
        voiceActorId = va?.id,
        favourite = edge.node.isFavourite,
        favourites = edge.node.favourites,
    )
}

private fun AniMediaDetailDto.reviewList() = reviews?.nodes.orEmpty().map {
    AnimeReview(
        id = it.id,
        summary = it.summary.orEmpty(),
        score = it.score,
        upVotes = it.rating,
        downVotes = (it.ratingAmount - it.rating).coerceAtLeast(0),
        author = it.user?.name,
        authorAvatar = it.user?.avatar?.medium,
        url = it.siteUrl,
        authorId = it.user?.id?.takeIf { id -> id > 0 },
        mine = reviewVote(it.userRating),
    )
}

/** Writers and artists, from AniList's staff roles ("Story & Art", "Story", "Art", "Original Creator"). */
private fun AniMediaDetailDto.authorNames() = staff?.edges.orEmpty()
    .filter { edge -> edge.role.orEmpty().let { it.startsWith("Story") || it.startsWith("Art") || it == CREATOR } }
    .mapNotNull { it.node.name.userPreferred }
    .distinct()

private const val CREATOR = "Original Creator"

/** Studios that made it first, then producers. */
private fun AniMediaDetailDto.studioCompanies() = allStudios?.edges.orEmpty()
    .sortedByDescending { it.isMain }
    .distinctBy { it.node.id }
    .map {
        Company(
            it.node.id,
            it.node.name,
            CompanyKind.AniListStudio,
            role = if (it.isMain || it.node.isAnimationStudio) STUDIO_ROLE else PRODUCER_ROLE,
        )
    }

/** Shown as the company's role; the screen maps these to strings. */
internal const val STUDIO_ROLE = "studio"
internal const val PRODUCER_ROLE = "producer"

private val KEY_STAFF_ROLES = listOf(
    "Director",
    "Original Creator",
    "Original Story",
    "Story & Art",
    "Story",
    "Art",
    "Series Composition",
    "Character Design",
    "Music",
)

/** The people behind it, in [KEY_STAFF_ROLES] order, each once with all their roles. Episode roles are left out. */
internal fun AniMediaDetailDto.keyStaff(): List<Person> = staff?.edges.orEmpty()
    .mapNotNull { edge ->
        val base = edge.role.orEmpty().substringBefore(" (").trim()
        KEY_STAFF_ROLES.indexOf(base).takeIf { it >= 0 }?.let { it to edge.copy(role = base) }
    }
    .sortedBy { it.first }
    .map { it.second }
    .groupBy { it.node.id }
    .values
    .map { edges ->
        val node = edges.first().node
        Person(
            node.id,
            node.name.userPreferred.orEmpty(),
            edges.mapNotNull {
                it.role
            }.distinct().joinToString(", "),
            node.image?.medium,
        )
    }
private const val ANIME = "ANIME"
private const val MANGA = "MANGA"

private fun AniMediaRef.toRef(relation: String?) =
    AnimeRef(id, title.display, coverImage?.extraLarge ?: coverImage?.large, format, relation)

internal fun AniAiringSchedule.toEntry() = AiringEntry(
    scheduleId = id,
    anime = AnimeRef(
        media.id,
        media.title.display,
        media.coverImage?.extraLarge ?: media.coverImage?.large,
        media.format,
        null,
    ),
    episode = episode,
    airingAt = Instant.ofEpochSecond(airingAt),
    popularity = media.popularity ?: 0,
)

/** The last few pages loaded, newest kept; thread-safe. */
internal class RecentPages<T>(private val max: Int = RECENT_PAGES) {
    private val map = object : LinkedHashMap<Long, T>(max, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, T>?): Boolean = size > max
    }

    fun get(id: Long): T? = synchronized(map) { map[id] }

    fun put(id: Long, value: T) {
        synchronized(map) { map[id] = value }
    }
}

private const val RECENT_PAGES = 12
private const val LOAD_FACTOR = 0.75f
