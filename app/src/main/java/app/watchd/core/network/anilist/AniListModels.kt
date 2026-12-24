package app.watchd.core.network.anilist

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GraphQlResponse<T>(val data: T? = null, val errors: List<GraphQlError> = emptyList())

@Serializable
data class GraphQlError(val message: String, val status: Int? = null)

@Serializable
data class PageData<T>(val page: AniPage<T>)

/** AniList's root `Page` field, aliased to `page` in [AniListQueries]. */
@Serializable
data class AniPage<T>(val pageInfo: AniPageInfo = AniPageInfo(), val media: List<T> = emptyList())

@Serializable
data class AniPageInfo(val hasNextPage: Boolean = false, val currentPage: Int = 1)

@Serializable
data class MediaData(val media: AniMediaDto? = null)

@Serializable
data class AniMediaDto(
    val id: Long,
    val type: String? = null,
    val isAdult: Boolean = false,
    val idMal: Long? = null,
    val title: AniTitle = AniTitle(),
    val coverImage: AniCoverImage? = null,
    val bannerImage: String? = null,
    val averageScore: Int? = null,
    val episodes: Int? = null,
    val chapters: Int? = null,
    val volumes: Int? = null,
    val format: String? = null,
    val status: String? = null,
    val season: String? = null,
    val seasonYear: Int? = null,
    val genres: List<String> = emptyList(),
    val nextAiringEpisode: AniAiring? = null,
    val studios: AniStudios? = null,
    val description: String? = null,
    // Sort keys, asked for only by the browse query, to merge several result lists in order.
    val popularity: Int? = null,
    val trending: Int? = null,
    val favourites: Int? = null,
    val duration: Int? = null,
    val updatedAt: Long? = null,
    val startDate: AniFuzzyDate? = null,
)

@Serializable
data class AniTitle(val romaji: String? = null, val english: String? = null, val userPreferred: String? = null) {
    val display: String get() = english ?: userPreferred ?: romaji.orEmpty()
}

@Serializable
data class AniCoverImage(val extraLarge: String? = null, val large: String? = null, val color: String? = null)

@Serializable
data class AniAiring(val episode: Int, val airingAt: Long, val timeUntilAiring: Long = 0)

@Serializable
data class AniStudios(val nodes: List<AniStudio> = emptyList())

@Serializable
data class AniStudio(val name: String)

@Serializable
data class TrendPageData(val page: TrendPage)

@Serializable
data class TrendPage(val pageInfo: AniPageInfo = AniPageInfo(), val mediaTrends: List<AniTrend> = emptyList())

@Serializable
data class AniTrend(val mediaId: Long, val trending: Int = 0, val media: AniMediaDto? = null)

@Serializable
data class RecommendationPageData(val page: AniPage<AniRecommendationSeed>)

@Serializable
data class AniRecommendationSeed(val id: Long, val recommendations: AniRecommendationNodes = AniRecommendationNodes())

@Serializable
data class AniRecommendationNodes(val nodes: List<AniRecommendationNode> = emptyList())

@Serializable
data class AniRecommendationNode(val rating: Int = 0, val mediaRecommendation: AniMediaDto? = null)

@Serializable
data class TagCollectionData(@SerialName("MediaTagCollection") val tags: List<AniTagDto> = emptyList())

@Serializable
data class AniTagDto(val name: String, val category: String? = null, val isAdult: Boolean = false)
