package app.watchd.core.network.anilist

import kotlinx.serialization.Serializable

@Serializable
data class MediaDetailData(val media: AniMediaDetailDto? = null)

@Serializable
data class AniMediaDetailDto(
    val id: Long,
    val idMal: Long? = null,
    val type: String? = null,
    val title: AniTitleFull = AniTitleFull(),
    val coverImage: AniCoverImage? = null,
    val bannerImage: String? = null,
    val description: String? = null,
    val format: String? = null,
    val status: String? = null,
    val episodes: Int? = null,
    val chapters: Int? = null,
    val volumes: Int? = null,
    val startDate: AniFuzzyDate? = null,
    val staff: AniStaffConnection? = null,
    val duration: Int? = null,
    val season: String? = null,
    val seasonYear: Int? = null,
    val averageScore: Int? = null,
    val popularity: Int? = null,
    val genres: List<String> = emptyList(),
    val tags: List<AniTag> = emptyList(),
    val studios: AniStudios? = null,
    /** Every studio and producer, with which ones made it. */
    val allStudios: AniStudioConnection? = null,
    val nextAiringEpisode: AniAiring? = null,
    val stats: AniStats? = null,
    val characters: AniCharacterConnection? = null,
    val relations: AniRelationConnection? = null,
    val recommendations: AniRecommendationConnection? = null,
    val externalLinks: List<AniExternalLink> = emptyList(),
    val reviews: AniReviewConnection? = null,
    val trailer: AniTrailer? = null,
    val siteUrl: String? = null,
)

/** A trailer on [site] ("youtube" or "dailymotion"); [id] is that site's video id. */
@Serializable
data class AniTrailer(val id: String? = null, val site: String? = null)

@Serializable
data class AniTitleFull(
    val romaji: String? = null,
    val english: String? = null,
    val native: String? = null,
    val userPreferred: String? = null,
) {
    val display: String get() = english ?: userPreferred ?: romaji.orEmpty()
}

@Serializable
data class AniTag(
    val name: String,
    val rank: Int = 0,
    val isMediaSpoiler: Boolean = false,
    val isGeneralSpoiler: Boolean = false,
    val category: String? = null,
)

@Serializable
data class AniStats(
    val scoreDistribution: List<AniScoreAmount> = emptyList(),
    val statusDistribution: List<AniStatusAmount> = emptyList(),
)

@Serializable
data class AniScoreAmount(val score: Int, val amount: Int)

@Serializable
data class AniStatusAmount(val status: String, val amount: Int)

@Serializable
data class AniCharacterConnection(val edges: List<AniCharacterEdge> = emptyList())

@Serializable
data class AniCharacterEdge(
    val role: String? = null,
    val node: AniPerson,
    val voiceActors: List<AniPerson> = emptyList(),
)

@Serializable
data class AniPerson(
    val id: Long,
    val name: AniName = AniName(),
    val image: AniImage? = null,
    val isFavourite: Boolean = false,
    val favourites: Int? = null,
)

@Serializable
data class AniName(val userPreferred: String? = null)

@Serializable
data class AniImage(val large: String? = null, val medium: String? = null)

@Serializable
data class AniRelationConnection(val edges: List<AniRelationEdge> = emptyList())

@Serializable
data class AniRelationEdge(val relationType: String? = null, val node: AniMediaRef)

@Serializable
data class AniMediaRef(
    val id: Long,
    val type: String? = null,
    val format: String? = null,
    val title: AniTitle = AniTitle(),
    val coverImage: AniCoverImage? = null,
)

@Serializable
data class AniRecommendationConnection(val nodes: List<AniRecommendation> = emptyList())

@Serializable
data class AniRecommendation(
    val id: Long = 0,
    val rating: Int = 0,
    val userRating: String? = null,
    val mediaRecommendation: AniMediaRef? = null,
)

@Serializable
data class SavedRecommendationData(val saved: AniRecommendation? = null)

@Serializable
data class AniExternalLink(
    val site: String,
    val url: String,
    val type: String? = null,
    val color: String? = null,
    val icon: String? = null,
)

@Serializable
data class AniReviewConnection(val nodes: List<AniReview> = emptyList())

@Serializable
data class AniReview(
    val id: Long,
    val summary: String? = null,
    val score: Int? = null,
    /** Number of users who rated the review helpful (AniList's "up" votes). */
    val rating: Int = 0,
    /** Total number of helpful/unhelpful votes. */
    val ratingAmount: Int = 0,
    /** Your vote: UP_VOTE, DOWN_VOTE or NO_VOTE. */
    val userRating: String? = null,
    val siteUrl: String? = null,
    val user: AniUser? = null,
    val body: String? = null,
    val createdAt: Long = 0,
    val media: AniReviewMedia? = null,
)

@Serializable
data class AniReviewMedia(val id: Long, val type: String? = null, val title: AniTitle = AniTitle())

@Serializable
data class ReviewData(val review: AniReview? = null)

@Serializable
data class AiringPageData(val page: AiringPage)

@Serializable
data class AiringPage(
    val pageInfo: AniPageInfo = AniPageInfo(),
    val airingSchedules: List<AniAiringSchedule> = emptyList(),
)

@Serializable
data class AniAiringSchedule(val id: Long, val episode: Int, val airingAt: Long, val media: AniAiringMedia)

@Serializable
data class AniAiringMedia(
    val id: Long,
    val idMal: Long? = null,
    val isAdult: Boolean = false,
    val title: AniTitle = AniTitle(),
    val coverImage: AniCoverImage? = null,
    val format: String? = null,
    val popularity: Int? = null,
)

@Serializable
data class StaffData(val staff: AniStaffDto? = null)

@Serializable
data class AniStaffDto(
    val id: Long,
    val name: AniStaffName = AniStaffName(),
    val image: AniImage? = null,
    val description: String? = null,
    val primaryOccupations: List<String> = emptyList(),
    val dateOfBirth: AniFuzzyDate? = null,
    val dateOfDeath: AniFuzzyDate? = null,
    val age: Int? = null,
    val homeTown: String? = null,
    val yearsActive: List<Int> = emptyList(),
    val favourites: Int? = null,
    val isFavourite: Boolean = false,
    val siteUrl: String? = null,
    /** Their most popular voice roles, for Known for. */
    val known: AniStaffCharacterMedia? = null,
    /** Voice roles, newest first. */
    val characterMedia: AniStaffCharacterMedia? = null,
    val staffMedia: AniStaffMedia? = null,
)

@Serializable
data class AniStaffName(val full: String? = null, val native: String? = null, val userPreferred: String? = null)

@Serializable
data class AniFuzzyDate(val year: Int? = null, val month: Int? = null, val day: Int? = null)

@Serializable
data class AniStaffCharacterMedia(val edges: List<AniStaffCharacterEdge> = emptyList())

@Serializable
data class AniStaffCharacterEdge(
    val characterRole: String? = null,
    val node: AniMediaDto,
    val characters: List<AniPerson?> = emptyList(),
)

@Serializable
data class AniStaffMedia(val edges: List<AniStaffMediaEdge> = emptyList())

@Serializable
data class AniStaffMediaEdge(val staffRole: String? = null, val node: AniMediaDto)

@Serializable
data class AniStaffConnection(val edges: List<AniStaffEdge> = emptyList())

@Serializable
data class AniStaffEdge(val role: String? = null, val node: AniStaffRef)

@Serializable
data class AniStaffRef(val id: Long, val name: AniName = AniName(), val image: AniImage? = null)

@Serializable
data class AniStudioConnection(val edges: List<AniStudioEdge> = emptyList())

@Serializable
data class AniStudioEdge(val isMain: Boolean = false, val node: AniStudioRef)

@Serializable
data class AniStudioRef(val id: Long, val name: String, val isAnimationStudio: Boolean = false)

@Serializable
data class StudioData(val studio: AniStudioPage? = null)

@Serializable
data class AniStudioPage(
    val id: Long,
    val name: String,
    val isAnimationStudio: Boolean = false,
    val favourites: Int = 0,
    val siteUrl: String? = null,
    val media: AniStudioMedia = AniStudioMedia(),
)

@Serializable
data class AniStudioMedia(val pageInfo: AniPageInfo = AniPageInfo(), val nodes: List<AniMediaDto> = emptyList())
