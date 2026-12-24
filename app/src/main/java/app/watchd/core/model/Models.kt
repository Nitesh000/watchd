package app.watchd.core.model

import java.time.Instant

enum class MediaType { Movie, Tv }

data class MediaItem(
    val tmdbId: Long,
    val type: MediaType,
    val title: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val year: String?,
    val rating: Double?,
)

data class AnimeItem(
    val aniListId: Long,
    val malId: Long?,
    val title: String,
    val coverUrl: String?,
    val bannerUrl: String?,
    val coverColor: String?,
    val score: Int?,
    val episodes: Int?,
    val format: String?,
    val studio: String?,
    val genres: List<String>,
    val nextEpisode: Int?,
    val nextAiringAt: Instant?,
    val chapters: Int? = null,
    val volumes: Int? = null,
    val manga: Boolean = false,
)

data class Person(val id: Long, val name: String, val role: String?, val profileUrl: String?)

/** Who made a title: a TMDB production company or network, or an AniList studio. */
enum class CompanyKind { TmdbCompany, TmdbNetwork, AniListStudio }

data class Company(
    val id: Long,
    val name: String,
    val kind: CompanyKind,
    val logoUrl: String? = null,
    val role: String? = null,
)

data class Video(val name: String, val youtubeKey: String, val type: String) {
    val url: String get() = "https://www.youtube.com/watch?v=$youtubeKey"
    val thumbnailUrl: String get() = "https://i.ytimg.com/vi/$youtubeKey/hqdefault.jpg"
}

data class Provider(val id: Int, val name: String, val logoUrl: String?)

/** Streaming availability for one country. Sourced from JustWatch via TMDB. */
data class WatchProviders(
    val country: String,
    val link: String?,
    val stream: List<Provider>,
    val rent: List<Provider>,
    val buy: List<Provider>,
    val free: List<Provider>,
) {
    val isEmpty: Boolean get() = stream.isEmpty() && rent.isEmpty() && buy.isEmpty() && free.isEmpty()
}

data class SeasonSummary(
    val number: Int,
    val name: String,
    val episodeCount: Int,
    val posterUrl: String?,
    val airDate: String?,
)

data class TitleDetails(
    val tmdbId: Long,
    val type: MediaType,
    val title: String,
    val tagline: String?,
    val overview: String?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val backdropOriginalUrl: String?,
    val posterOriginalUrl: String? = null,
    val year: String?,
    val runtimeMinutes: Int?,
    val rating: Double?,
    val voteCount: Int?,
    val status: String?,
    val genres: List<String>,
    val keywords: List<String>,
    val seasons: List<SeasonSummary>,
    /** TMDB ids of [genres], in the same order, for browsing a genre. */
    val genreIds: List<Int> = emptyList(),
    val cast: List<Person>,
    val crew: List<Person>,
    val videos: List<Video>,
    val providers: WatchProviders?,
    val similar: List<MediaItem>,
    val collectionName: String?,
    val imdbId: String?,
    /** Production companies, then networks (TV). */
    val companies: List<Company> = emptyList(),
)

/** Trakt's 1–10 vote distribution. */
data class RatingDistribution(val average: Double, val votes: Int, val counts: List<Int>) {
    val max: Int get() = counts.maxOrNull() ?: 0
}

data class AnimeCharacter(
    val id: Long,
    val name: String,
    val role: String?,
    val imageUrl: String?,
    val voiceActor: String?,
    val voiceActorImageUrl: String?,
    val voiceActorId: Long? = null,
    /** Whether you've hearted this character on AniList, and how many people have. */
    val favourite: Boolean = false,
    val favourites: Int? = null,
)

data class AnimeRef(
    val id: Long,
    val title: String,
    val coverUrl: String?,
    val format: String?,
    val relation: String?,
    /** On a recommendation: AniList's vote total and yours. */
    val vote: RecommendationVote? = null,
)

/** [rating] is AniList's total (ups minus downs); [mine] is 1 up, -1 down or 0. */
data class RecommendationVote(val rating: Int, val mine: Int)

/** [category] is AniList's tag category, such as "Theme-Sci-Fi-Mecha" or "Setting-Scene". */
data class AnimeTag(val name: String, val rank: Int, val spoiler: Boolean, val category: String? = null)

data class AnimeLink(val site: String, val url: String, val color: String?, val iconUrl: String?)

data class AnimeReview(
    val id: Long,
    val summary: String,
    val score: Int?,
    val upVotes: Int,
    val downVotes: Int,
    val author: String?,
    val authorAvatar: String?,
    val url: String?,
    /** The reviewer's AniList user id, to open their profile. */
    val authorId: Long? = null,
    /** Your vote on it: 1 helpful, -1 not, 0 none. */
    val mine: Int = 0,
)

data class AnimeDetails(
    val id: Long,
    val malId: Long?,
    val title: String,
    val romaji: String?,
    val native: String?,
    val coverUrl: String?,
    val bannerUrl: String?,
    val coverColor: String?,
    val description: String?,
    val format: String?,
    val status: String?,
    val episodes: Int?,
    val durationMinutes: Int?,
    val season: String?,
    val seasonYear: Int?,
    val score: Int?,
    val popularity: Int?,
    val genres: List<String>,
    val tags: List<AnimeTag>,
    val studio: String?,
    val nextEpisode: Int?,
    val nextAiringAt: Instant?,
    /** Ten buckets for scores 10..100. */
    val scoreDistribution: List<Int>,
    val statusDistribution: Map<String, Int>,
    val characters: List<AnimeCharacter>,
    val relations: List<AnimeRef>,
    val recommendations: List<AnimeRef>,
    val streamingLinks: List<AnimeLink>,
    val reviews: List<AnimeReview>,
    val siteUrl: String?,
    val manga: Boolean = false,
    val chapters: Int? = null,
    val volumes: Int? = null,
    val startYear: Int? = null,
    /** Writers and artists, for manga ("Story & Art"). */
    val authors: List<String> = emptyList(),
    /** AniList's trailer, when it's on YouTube. */
    val trailer: Video? = null,
    /** Key staff: director, original creator, series composition, character design, music. */
    val credits: List<Person> = emptyList(),
    /** Animation studios first, then producers. */
    val companies: List<Company> = emptyList(),
)

data class AiringEntry(
    val scheduleId: Long,
    val anime: AnimeRef,
    val episode: Int,
    val airingAt: Instant,
    val popularity: Int,
)
