package app.watchd.core.data.anime

import app.watchd.core.common.AnimeSeason
import app.watchd.core.model.AiringEntry
import app.watchd.core.model.AnimeCharacter
import app.watchd.core.model.AnimeDetails
import app.watchd.core.model.AnimeItem
import app.watchd.core.model.AnimeLink
import app.watchd.core.model.AnimeRef
import app.watchd.core.model.AnimeReview
import app.watchd.core.model.AnimeTag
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
class AnimeRepository @Inject constructor(private val api: AniListApi) {
    private companion object {
        const val BATCH = 50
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
        return response.data?.media?.toDetails() ?: throw IOException("Anime $id not found")
    }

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
        return all
    }
}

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
    }.map { AnimeTag(it.name, it.rank, it.isMediaSpoiler || it.isGeneralSpoiler) },
    studio = studios?.nodes?.firstOrNull()?.name,
    nextEpisode = nextAiringEpisode?.episode,
    nextAiringAt = nextAiringEpisode?.airingAt?.let(Instant::ofEpochSecond),
    scoreDistribution = (1..SCORE_BUCKETS).map { bucket ->
        stats?.scoreDistribution?.firstOrNull { it.score == bucket * SCORE_STEP }?.amount ?: 0
    },
    statusDistribution = stats?.statusDistribution.orEmpty().associate { it.status to it.amount },
    characters = characters?.edges.orEmpty().map { edge ->
        val va = edge.voiceActors.firstOrNull()
        AnimeCharacter(
            id = edge.node.id,
            name = edge.node.name.userPreferred.orEmpty(),
            role = edge.role,
            imageUrl = edge.node.image?.large,
            voiceActor = va?.name?.userPreferred,
            voiceActorImageUrl = va?.image?.large,
        )
    },
    relations = relations?.edges.orEmpty().filter { it.node.type == "ANIME" }.map { it.node.toRef(it.relationType) },
    recommendations = recommendations?.nodes.orEmpty().mapNotNull { it.mediaRecommendation?.toRef(null) },
    streamingLinks = externalLinks.filter {
        it.type == "STREAMING"
    }.map { AnimeLink(it.site, it.url, it.color, it.icon) },
    reviews = reviews?.nodes.orEmpty().map {
        AnimeReview(
            id = it.id,
            summary = it.summary.orEmpty(),
            score = it.score,
            upVotes = it.rating,
            downVotes = (it.ratingAmount - it.rating).coerceAtLeast(0),
            author = it.user?.name,
            authorAvatar = it.user?.avatar?.medium,
            url = it.siteUrl,
        )
    },
    siteUrl = siteUrl,
)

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
