package app.watchd.core.network.trakt

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TraktTokenRequest(
    val code: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("client_id") val clientId: String,
    /** Only for Trakt apps that were issued a secret; PKCE apps send [codeVerifier] instead. */
    @SerialName("client_secret") val clientSecret: String? = null,
    @SerialName("code_verifier") val codeVerifier: String? = null,
    @SerialName("redirect_uri") val redirectUri: String,
    @SerialName("grant_type") val grantType: String,
)

@Serializable
data class TraktToken(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in") val expiresIn: Long,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("token_type") val tokenType: String = "bearer",
)

@Serializable
data class TraktRevokeRequest(
    val token: String,
    @SerialName("client_id") val clientId: String,
    @SerialName("client_secret") val clientSecret: String? = null,
)

@Serializable
data class TraktUserSettings(val user: TraktUser, val account: TraktAccountSettings? = null)

/** The profile cover a VIP member picked on trakt.tv. */
@Serializable
data class TraktAccountSettings(@SerialName("cover_image") val coverImage: String? = null)

@Serializable
data class TraktUser(
    val username: String,
    val name: String? = null,
    val vip: Boolean = false,
    val images: TraktUserImages? = null,
    @SerialName("vip_cover_image") val vipCoverImage: String? = null,
    val private: Boolean = false,
    /** The profile's address: can differ from [username] (spaces, capitals). */
    val ids: TraktUserIds? = null,
)

@Serializable
data class TraktUserImages(val avatar: TraktImage? = null)

@Serializable
data class TraktImage(val full: String? = null)

@Serializable
data class TraktIds(
    val trakt: Long? = null,
    val slug: String? = null,
    val imdb: String? = null,
    val tmdb: Long? = null,
    val tvdb: Long? = null,
)

@Serializable
data class TraktShow(
    val title: String? = null,
    val year: Int? = null,
    val ids: TraktIds,
    val runtime: Int? = null,
    val genres: List<String> = emptyList(),
    /** With extended=full. */
    @SerialName("aired_episodes") val airedEpisodes: Int? = null,
)

@Serializable
data class TraktMovie(
    val title: String? = null,
    val year: Int? = null,
    val ids: TraktIds,
    val runtime: Int? = null,
    val genres: List<String> = emptyList(),
)

@Serializable
data class TraktEpisode(
    val season: Int,
    val number: Int,
    val title: String? = null,
    val ids: TraktIds = TraktIds(),
    @SerialName("first_aired") val firstAired: String? = null,
    val runtime: Int? = null,
)

@Serializable
data class TraktWatchedShow(
    val plays: Int = 0,
    @SerialName("last_watched_at") val lastWatchedAt: String? = null,
    val show: TraktShow,
)

@Serializable
data class TraktWatchedMovie(val plays: Int = 0, val movie: TraktMovie)

@Serializable
data class TraktShowProgress(
    val aired: Int = 0,
    val completed: Int = 0,
    @SerialName("last_watched_at") val lastWatchedAt: String? = null,
    @SerialName("next_episode") val nextEpisode: TraktEpisode? = null,
    @SerialName("last_episode") val lastEpisode: TraktEpisode? = null,
    val seasons: List<TraktSeasonProgress> = emptyList(),
)

@Serializable
data class TraktSeasonProgress(
    val number: Int,
    val aired: Int = 0,
    val completed: Int = 0,
    val episodes: List<TraktEpisodeProgress> = emptyList(),
)

@Serializable
data class TraktEpisodeProgress(
    val number: Int,
    val completed: Boolean = false,
    @SerialName("last_watched_at") val lastWatchedAt: String? = null,
)

@Serializable
data class TraktHistoryItem(val id: Long, @SerialName("watched_at") val watchedAt: String? = null)

@Serializable
data class TraktCalendarEntry(
    @SerialName("first_aired") val firstAired: String,
    val episode: TraktEpisode,
    val show: TraktShow,
)

@Serializable
data class TraktListItem(
    val rank: Int? = null,
    @SerialName("listed_at") val listedAt: String? = null,
    val type: String,
    val movie: TraktMovie? = null,
    val show: TraktShow? = null,
)

@Serializable
data class TraktSyncItems(
    val movies: List<TraktSyncMovie> = emptyList(),
    val episodes: List<TraktSyncEpisode> = emptyList(),
    val shows: List<TraktSyncShow> = emptyList(),
    /** History play ids, for removing single plays. */
    val ids: List<Long> = emptyList(),
)

@Serializable
data class TraktHiddenItem(val type: String? = null, val show: TraktShow? = null)

@Serializable
data class TraktSearchResult(val type: String, val movie: TraktMovie? = null, val show: TraktShow? = null)

@Serializable
data class TraktSyncMovie(val ids: TraktIds, @SerialName("watched_at") val watchedAt: String? = null)

@Serializable
data class TraktSyncEpisode(val ids: TraktIds, @SerialName("watched_at") val watchedAt: String? = null)

@Serializable
data class TraktSyncShow(
    val ids: TraktIds,
    val seasons: List<TraktSyncSeason>? = null,
    val rating: Int? = null,
    @SerialName("watched_at") val watchedAt: String? = null,
)

@Serializable
data class TraktSyncSeason(val number: Int, val episodes: List<TraktSyncEpisodeNumber>? = null)

@Serializable
data class TraktSyncEpisodeNumber(
    val number: Int,
    @SerialName("watched_at") val watchedAt: String? = null,
    val rating: Int? = null,
)

@Serializable
data class TraktSyncResponse(
    val added: TraktSyncCounts? = null,
    val deleted: TraktSyncCounts? = null,
)

@Serializable
data class TraktSyncCounts(val movies: Int = 0, val episodes: Int = 0, val shows: Int = 0)

@Serializable
data class TraktRatings(
    val rating: Double = 0.0,
    val votes: Int = 0,
    /** Keys "1".."10" to vote counts. */
    val distribution: Map<String, Int> = emptyMap(),
)

@Serializable
data class TraktComment(
    val id: Long,
    @SerialName("parent_id") val parentId: Long? = null,
    @SerialName("created_at") val createdAt: String,
    val comment: String,
    val spoiler: Boolean = false,
    val review: Boolean = false,
    val replies: Int = 0,
    val likes: Int = 0,
    @SerialName("user_rating") val userRating: Int? = null,
    val user: TraktUser,
)

@Serializable
data class TraktPostComment(
    val comment: String,
    val spoiler: Boolean,
    val movie: TraktIdsWrapper? = null,
    val show: TraktIdsWrapper? = null,
    val episode: TraktIdsWrapper? = null,
)

@Serializable
data class TraktIdsWrapper(val ids: TraktIds)

@Serializable
data class TraktReply(val comment: String, val spoiler: Boolean)

@Serializable
data class TraktStats(
    val movies: TraktStatsBlock = TraktStatsBlock(),
    val shows: TraktStatsBlock = TraktStatsBlock(),
    val episodes: TraktStatsBlock = TraktStatsBlock(),
)

@Serializable
data class TraktStatsBlock(val plays: Int = 0, val watched: Int = 0, val minutes: Long = 0)

@Serializable
data class TraktHistoryEntry(
    val id: Long,
    @SerialName("watched_at") val watchedAt: String,
    val type: String,
    val movie: TraktMovie? = null,
    val show: TraktShow? = null,
    val episode: TraktEpisode? = null,
)

@Serializable
data class TraktRatingItem(
    @SerialName("rated_at") val ratedAt: String? = null,
    val rating: Int,
    val type: String,
    val movie: TraktMovie? = null,
    val show: TraktShow? = null,
    val episode: TraktEpisode? = null,
)

@Serializable
data class TraktRatingsBody(
    val movies: List<TraktRatedMovie> = emptyList(),
    val shows: List<TraktSyncShow> = emptyList(),
)

@Serializable
data class TraktRatedMovie(val ids: TraktIds, val rating: Int, @SerialName("rated_at") val ratedAt: String? = null)
