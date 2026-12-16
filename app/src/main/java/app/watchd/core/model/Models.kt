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
)
