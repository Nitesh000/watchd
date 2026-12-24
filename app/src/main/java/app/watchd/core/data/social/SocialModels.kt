package app.watchd.core.data.social

import app.watchd.core.data.anime.LibraryItem
import app.watchd.core.model.MediaItem
import java.time.Instant

enum class SocialSource { Trakt, AniList }

/** A person on Trakt ([id] is their username slug) or AniList ([id] is their numeric id). */
data class SocialUser(
    val source: SocialSource,
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val isPrivate: Boolean = false,
)

data class UserStats(
    val movies: Int? = null,
    val shows: Int? = null,
    val episodes: Int = 0,
    val minutes: Long = 0,
    val anime: Int? = null,
    val manga: Int? = null,
    val chapters: Int? = null,
)

data class UserProfile(
    val user: SocialUser,
    val bannerUrl: String?,
    val about: String?,
    val following: Boolean,
    val followsYou: Boolean,
    val isMe: Boolean,
    val stats: UserStats?,
)

/** An AniList status post (with [text]) or list update (with [media]). */
data class Activity(
    val id: Long,
    val user: SocialUser,
    val text: String?,
    val media: ActivityMedia?,
    val status: String?,
    val progress: String?,
    val createdAt: Instant,
    val likes: Int,
    val replies: Int,
    val liked: Boolean,
)

data class ActivityMedia(
    val aniListId: Long,
    val title: String,
    val coverUrl: String?,
    val manga: Boolean,
    /** The wide banner art, when AniList has one: a story slide's backdrop. */
    val bannerUrl: String? = null,
)

data class Reply(
    val id: Long,
    val user: SocialUser,
    val text: String,
    val createdAt: Instant,
    val likes: Int,
    val liked: Boolean,
)

/** A Trakt custom list. */
data class UserList(
    val id: Long,
    val name: String,
    val description: String?,
    val itemCount: Int,
    val privacy: String?,
)

/** A list group on AniList: Watching, Completed… or one of the user's custom lists. */
data class AniListGroup(val name: String, val custom: Boolean, val items: List<LibraryItem>)

data class WatchingNow(val item: MediaItem, val episodeLabel: String?)
