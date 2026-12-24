package app.watchd.core.network.anilist

import kotlinx.serialization.Serializable

/** A user as the social queries return them (reviews only ask for the name and avatar). */
@Serializable
data class AniUser(
    val id: Long = 0,
    val name: String,
    val avatar: AniImage? = null,
    val bannerImage: String? = null,
    val about: String? = null,
    val isFollowing: Boolean = false,
    val isFollower: Boolean = false,
    val siteUrl: String? = null,
    val statistics: AniUserStatistics? = null,
)

@Serializable
data class AniUserStatistics(val anime: AniUserTypeStats? = null, val manga: AniUserTypeStats? = null)

@Serializable
data class AniUserTypeStats(
    val count: Int = 0,
    val episodesWatched: Int = 0,
    val minutesWatched: Int = 0,
    val chaptersRead: Int = 0,
    val meanScore: Double = 0.0,
)

/**
 * A TextActivity (a status post) or a ListActivity ("Watched episode 5 of …"). The query asks for
 * both shapes and they land in one object; [text] is set for posts, [media] for list updates.
 */
@Serializable
data class AniActivity(
    val id: Long,
    val type: String? = null,
    val text: String? = null,
    val status: String? = null,
    val progress: String? = null,
    val createdAt: Long = 0,
    val likeCount: Int = 0,
    val replyCount: Int = 0,
    val isLiked: Boolean = false,
    val user: AniUser? = null,
    val media: AniActivityMedia? = null,
)

@Serializable
data class AniActivityMedia(
    val id: Long,
    val type: String? = null,
    val title: AniTitle = AniTitle(),
    val coverImage: AniCoverImage? = null,
    val bannerImage: String? = null,
)

@Serializable
data class AniReply(
    val id: Long,
    val text: String? = null,
    val createdAt: Long = 0,
    val likeCount: Int = 0,
    val isLiked: Boolean = false,
    val user: AniUser? = null,
)

@Serializable
data class ActivityPageData(val page: ActivityPage? = null)

@Serializable
data class ActivityPage(val pageInfo: AniPageInfo = AniPageInfo(), val activities: List<AniActivity?> = emptyList())

@Serializable
data class ActivityData(val activity: AniActivity? = null)

@Serializable
data class ReplyPageData(val page: ReplyPage? = null)

@Serializable
data class ReplyPage(val pageInfo: AniPageInfo = AniPageInfo(), val activityReplies: List<AniReply?> = emptyList())

@Serializable
data class UserPageData(val page: UserPage? = null)

@Serializable
data class UserPage(
    val pageInfo: AniPageInfo = AniPageInfo(),
    val users: List<AniUser?> = emptyList(),
    val following: List<AniUser?> = emptyList(),
    val followers: List<AniUser?> = emptyList(),
)

@Serializable
data class UserData(val user: AniUser? = null)

@Serializable
data class SavedIdData(val saved: AniSavedId? = null)

@Serializable
data class AniSavedId(
    val id: Long = 0,
    val isFollowing: Boolean = false,
    val likeCount: Int = 0,
    val isLiked: Boolean = false,
)
