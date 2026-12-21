package app.watchd.core.network.trakt

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Someone's public Trakt profile (`users/{id}?extended=full`). */
@Serializable
data class TraktProfile(
    val username: String,
    val name: String? = null,
    val private: Boolean = false,
    val vip: Boolean = false,
    val ids: TraktUserIds = TraktUserIds(),
    val images: TraktUserImages? = null,
    val about: String? = null,
    val location: String? = null,
    @SerialName("joined_at") val joinedAt: String? = null,
)

@Serializable
data class TraktUserIds(val slug: String? = null)

/** A row of `users/{id}/followers` or `following`. */
@Serializable
data class TraktFollow(@SerialName("followed_at") val followedAt: String? = null, val user: TraktProfile)

/** `POST users/{id}/follow`: [approvedAt] is null while a private user hasn't accepted yet. */
@Serializable
data class TraktFollowResult(@SerialName("approved_at") val approvedAt: String? = null)

/** A custom list (`users/{id}/lists`). */
@Serializable
data class TraktCustomList(
    val name: String,
    val description: String? = null,
    val privacy: String? = null,
    @SerialName("item_count") val itemCount: Int = 0,
    val likes: Int = 0,
    val ids: TraktIds = TraktIds(),
    val user: TraktProfile? = null,
)

@Serializable
data class TraktNewList(val name: String, val privacy: String = "private", val description: String? = null)

/** What someone is watching right now (`users/{id}/watching`, empty when nothing). */
@Serializable
data class TraktWatching(
    val type: String,
    val movie: TraktMovie? = null,
    val show: TraktShow? = null,
    val episode: TraktEpisode? = null,
)
