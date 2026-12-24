package app.watchd.core.data.social

import app.watchd.core.data.anime.LibraryItem
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.auth.AniListAuthStore
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.anilist.AniActivity
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.AniListEntryDto
import app.watchd.core.network.anilist.AniListQueries
import app.watchd.core.network.anilist.AniUser
import app.watchd.core.network.anilist.GraphQlRequest
import app.watchd.core.network.anilist.GraphQlResponse
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktListItem
import app.watchd.core.network.trakt.TraktNewList
import app.watchd.core.network.trakt.TraktProfile
import app.watchd.core.network.trakt.TraktSyncItems
import app.watchd.core.network.trakt.TraktSyncMovie
import app.watchd.core.network.trakt.TraktSyncShow
import app.watchd.core.network.trakt.TraktWatchedMovie
import app.watchd.core.network.trakt.TraktWatchedShow
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import retrofit2.HttpException

/** People on Trakt and AniList: profiles, follows, feeds, posts, likes, replies and lists. */
@Singleton
@Suppress("TooManyFunctions")
class SocialRepository @Inject constructor(
    private val trakt: TraktApi,
    private val traktAuth: TraktAuthRepository,
    private val aniList: AniListApi,
    private val aniListAuth: AniListAuthStore,
    private val settings: SettingsRepository,
) {
    val traktSignedIn: Boolean get() = traktAuth.session.value != null

    fun aniListSignedIn(): Boolean = aniListAuth.currentToken() != null

    // --- Profiles ---

    suspend fun profile(user: SocialUser): UserProfile = when (user.source) {
        SocialSource.Trakt -> traktProfile(user)
        SocialSource.AniList -> aniListProfile(user.id, user.name)
    }

    private suspend fun traktProfile(user: SocialUser): UserProfile = coroutineScope {
        val id = user.id
        val me = async { runCatching { trakt.user("me").ids.slug }.getOrNull() }
        // A private profile you don't follow is refused: still open it with what the comment or
        // list already knew (name and picture); the screen then says the rest is private.
        val profile = try {
            trakt.user(id)
        } catch (e: HttpException) {
            if (e.code() !in PRIVATE_CODES) throw e
            return@coroutineScope UserProfile(user, null, null, false, false, me.await() == id, null)
        }
        val stats = traktStats(id)
        val myFollowing = if (traktSignedIn) {
            runCatching {
                trakt.following("me")
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val myFollowers = if (traktSignedIn) {
            runCatching {
                trakt.followers("me")
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val slug = profile.ids.slug ?: id
        UserProfile(
            user = profile.toSocial(),
            bannerUrl = null,
            about = profile.about?.takeIf { it.isNotBlank() },
            following = myFollowing.any { it.user.ids.slug == slug },
            followsYou = myFollowers.any { it.user.ids.slug == slug },
            isMe = me.await() == slug,
            stats = stats,
        )
    }

    /**
     * Trakt's totals, which only VIP members get: everyone else's come back as zeros. Then the
     * numbers are counted from what the user has watched instead (public unless the profile is
     * private).
     */
    private suspend fun traktStats(id: String): UserStats? = coroutineScope {
        val totals = runCatching { trakt.userStats(id) }.getOrNull()
        if (totals != null && (totals.movies.watched > 0 || totals.episodes.watched > 0)) {
            return@coroutineScope UserStats(
                movies = totals.movies.watched,
                shows = totals.shows.watched,
                episodes = totals.episodes.watched,
                minutes = totals.movies.minutes + totals.episodes.minutes,
            )
        }
        val movies = async { runCatching { trakt.userWatchedMovies(id) }.getOrNull() }
        val shows = async { runCatching { trakt.userWatchedShows(id) }.getOrNull() }
        countedStats(movies.await(), shows.await()) ?: totals?.let { UserStats(movies = 0, shows = 0) }
    }

    private suspend fun aniListProfile(id: String, name: String): UserProfile {
        // Some lists only know the name (an id of 0); AniList looks users up by either.
        val known = id.toLongOrNull()?.takeIf { it > 0 }
        val vars = buildJsonObject { if (known != null) put("id", known) else put("name", name.ifBlank { id }) }
        // The full profile asks for follow state and stats; if AniList refuses that for this
        // user or this sign-in, the basic profile still opens.
        val user = runCatching { aniList.user(GraphQlRequest(AniListQueries.USER, vars)).orThrow().user }
            .recoverCatching { aniList.user(GraphQlRequest(AniListQueries.USER_BASIC, vars)).orThrow().user }
            .getOrThrow()
            ?: throw IOException("User not found")
        val viewer = runCatching { aniListViewerId() }.getOrNull()
        val stats = user.statistics
        return UserProfile(
            user = user.toSocial(),
            bannerUrl = user.bannerImage,
            about = user.about?.let(::plainText)?.takeIf { it.isNotBlank() },
            following = user.isFollowing,
            followsYou = user.isFollower,
            isMe = viewer == user.id,
            stats = stats?.let {
                UserStats(
                    episodes = it.anime?.episodesWatched ?: 0,
                    minutes = (it.anime?.minutesWatched ?: 0).toLong(),
                    anime = it.anime?.count,
                    manga = it.manga?.count,
                    chapters = it.manga?.chaptersRead,
                )
            },
        )
    }

    private var viewerId: Long? = null

    suspend fun aniListViewerId(): Long? {
        if (!aniListSignedIn()) return null
        viewerId?.let { return it }
        return runCatching { aniList.viewer(GraphQlRequest(AniListQueries.VIEWER)).data?.viewer?.id }
            .getOrNull()
            ?.also { viewerId = it }
    }

    /** Follows or unfollows; returns whether you now follow them. */
    suspend fun setFollowing(user: SocialUser, follow: Boolean): Boolean = when (user.source) {
        SocialSource.Trakt -> {
            if (follow) trakt.follow(user.id) else trakt.unfollow(user.id)
            follow
        }
        SocialSource.AniList -> {
            val vars = buildJsonObject { put("id", user.id.toLong()) }
            aniList.save(GraphQlRequest(AniListQueries.TOGGLE_FOLLOW, vars)).orThrow().saved?.isFollowing ?: follow
        }
    }

    // --- People lists and search ---

    suspend fun following(user: SocialUser): List<SocialUser> = when (user.source) {
        SocialSource.Trakt -> trakt.following(user.id).map { it.user.toSocial() }
        SocialSource.AniList -> aniListPeople(AniListQueries.FOLLOWING, user.id) { it.following }
    }

    suspend fun followers(user: SocialUser): List<SocialUser> = when (user.source) {
        SocialSource.Trakt -> trakt.followers(user.id).map { it.user.toSocial() }
        SocialSource.AniList -> aniListPeople(AniListQueries.FOLLOWERS, user.id) { it.followers }
    }

    private suspend fun aniListPeople(
        query: String,
        id: String,
        pick: (app.watchd.core.network.anilist.UserPage) -> List<AniUser?>,
    ): List<SocialUser> {
        val vars = buildJsonObject {
            put("id", id.toLong())
            put("page", 1)
        }
        val page = aniList.users(GraphQlRequest(query, vars)).orThrow().page ?: return emptyList()
        return pick(page).filterNotNull().map { it.toSocial() }
    }

    /** AniList searches by name; Trakt has no user search, so it looks up the exact username. */
    suspend fun search(query: String): List<SocialUser> = coroutineScope {
        val anime = settings.settings.first().animeEnabled
        val ani = async {
            // With anime off, AniList people stay out of it.
            if (!anime) return@async emptyList()
            val vars = buildJsonObject { put("search", query) }
            runCatching { aniList.users(GraphQlRequest(AniListQueries.SEARCH_USERS, vars)).orThrow().page?.users }
                .getOrNull().orEmpty().filterNotNull().map { it.toSocial() }
        }
        val exact = async {
            val slug = query.trim().lowercase().replace(' ', '-')
            if (slug.isEmpty()) null else runCatching { trakt.user(slug).toSocial() }.getOrNull()
        }
        listOfNotNull(exact.await()) + ani.await()
    }

    /** Your own accounts, for the "you" entry points. */
    suspend fun me(): List<SocialUser> = coroutineScope {
        val t = async { if (traktSignedIn) runCatching { trakt.user("me").toSocial() }.getOrNull() else null }
        val a = async {
            if (!aniListSignedIn()) return@async null
            runCatching { aniList.viewer(GraphQlRequest(AniListQueries.VIEWER)).data?.viewer }.getOrNull()
                ?.let { SocialUser(SocialSource.AniList, it.id.toString(), it.name, it.avatar?.large) }
        }
        listOfNotNull(t.await(), a.await())
    }

    // --- AniList activity ---

    /** Posts and list updates from people you follow, or from one user. */
    suspend fun activities(page: Int, userId: Long? = null): Pair<List<Activity>, Boolean> {
        val vars = buildJsonObject {
            put("page", page)
            if (userId != null) put("userId", userId) else put("following", true)
        }
        val result = aniList.activities(GraphQlRequest(AniListQueries.ACTIVITIES, vars)).orThrow().page
            ?: return emptyList<Activity>() to false
        return result.activities.mapNotNull { it?.toActivity() } to result.pageInfo.hasNextPage
    }

    /** Activity from people you follow since [since], newest first: the stories row. */
    suspend fun stories(since: java.time.Instant): List<Activity> {
        val vars = buildJsonObject { put("since", since.epochSecond) }
        val result = aniList.activities(GraphQlRequest(AniListQueries.STORIES, vars)).orThrow().page
        return result?.activities.orEmpty().mapNotNull { it?.toActivity() }
    }

    suspend fun activity(id: Long): Activity? {
        val vars = buildJsonObject { put("id", id) }
        return aniList.activity(GraphQlRequest(AniListQueries.ACTIVITY, vars)).orThrow().activity?.toActivity()
    }

    suspend fun replies(activityId: Long): List<Reply> {
        val vars = buildJsonObject {
            put("id", activityId)
            put("page", 1)
        }
        val page = aniList.replies(GraphQlRequest(AniListQueries.REPLIES, vars)).orThrow().page ?: return emptyList()
        return page.activityReplies.filterNotNull().map {
            Reply(
                id = it.id,
                user = it.user?.toSocial() ?: unknownUser,
                text = plainText(it.text.orEmpty()),
                createdAt = Instant.ofEpochSecond(it.createdAt),
                likes = it.likeCount,
                liked = it.isLiked,
            )
        }
    }

    suspend fun postStatus(text: String) {
        aniList.save(GraphQlRequest(AniListQueries.POST_STATUS, buildJsonObject { put("text", text) })).orThrow()
    }

    suspend fun reply(activityId: Long, text: String) {
        val vars = buildJsonObject {
            put("id", activityId)
            put("text", text)
        }
        aniList.save(GraphQlRequest(AniListQueries.POST_REPLY, vars)).orThrow()
    }

    /** Likes or unlikes an activity ([reply] false) or a reply; returns the new like count and state. */
    suspend fun toggleLike(id: Long, reply: Boolean): Pair<Int, Boolean> {
        val vars = buildJsonObject {
            put("id", id)
            put("type", if (reply) "ACTIVITY_REPLY" else "ACTIVITY")
        }
        val saved = aniList.save(GraphQlRequest(AniListQueries.TOGGLE_LIKE, vars)).orThrow().saved
        return (saved?.likeCount ?: 0) to (saved?.isLiked ?: false)
    }

    // --- Lists ---

    /** Someone's AniList lists, built-in and custom, for anime or manga. */
    suspend fun aniListGroups(userId: Long, type: LibraryType): List<AniListGroup> {
        val vars = buildJsonObject {
            put("userId", userId)
            put("type", type.api)
        }
        val lists = aniList.listCollection(GraphQlRequest(AniListQueries.LIST_COLLECTION, vars)).orThrow()
            .collection?.lists.orEmpty().filterNotNull()
        return lists.map { group ->
            AniListGroup(
                name = group.name.orEmpty(),
                custom = group.isCustomList,
                items = group.entries.mapNotNull { it?.toLibraryItem(type) },
            )
        }.filter { it.items.isNotEmpty() }
    }

    suspend fun watching(user: SocialUser): WatchingNow? {
        val response = trakt.watching(user.id)
        val now = response.body() ?: return null
        val item = now.movie?.let { traktItem(MediaType.Movie, it.ids, it.title, it.year) }
            ?: now.show?.let { traktItem(MediaType.Tv, it.ids, it.title, it.year) }
            ?: return null
        return WatchingNow(item, now.episode?.let { "S${it.season} · E${it.number}" })
    }

    suspend fun history(user: SocialUser): List<MediaItem> = trakt.userHistory(user.id).mapNotNull { entry ->
        entry.movie?.let { traktItem(MediaType.Movie, it.ids, it.title, it.year) }
            ?: entry.show?.let { traktItem(MediaType.Tv, it.ids, it.title, it.year) }
    }.distinctBy { it.type to it.tmdbId }

    suspend fun watchlist(user: SocialUser): List<MediaItem> = trakt.userWatchlist(user.id).mapNotNull { it.toItem() }

    suspend fun lists(user: SocialUser): List<UserList> = trakt.lists(user.id).mapNotNull { list ->
        list.ids.trakt?.let { UserList(it, list.name, list.description, list.itemCount, list.privacy) }
    }

    suspend fun listItems(userId: String, listId: Long): List<MediaItem> =
        trakt.listItems(userId, listId).mapNotNull { it.toItem() }

    suspend fun createList(name: String, private: Boolean): UserList {
        val list = trakt.createList(TraktNewList(name, if (private) "private" else "public"))
        return UserList(list.ids.trakt ?: 0, list.name, list.description, list.itemCount, list.privacy)
    }

    suspend fun deleteList(listId: Long) {
        trakt.deleteList(listId)
    }

    /** Adds or removes a title from one of your Trakt lists. */
    suspend fun setInList(listId: Long, type: MediaType, tmdbId: Long, inList: Boolean) {
        val ids = TraktIds(tmdb = tmdbId)
        val body = if (type == MediaType.Movie) {
            TraktSyncItems(movies = listOf(TraktSyncMovie(ids)))
        } else {
            TraktSyncItems(shows = listOf(TraktSyncShow(ids)))
        }
        if (inList) trakt.addToList(listId, body) else trakt.removeFromList(listId, body)
    }

    /** Which of your lists a title is in, by list id. */
    suspend fun listsContaining(type: MediaType, tmdbId: Long): Set<Long> = coroutineScope {
        lists(SocialUser(SocialSource.Trakt, "me", "", null)).map { list ->
            async {
                val items = runCatching { listItems("me", list.id) }.getOrDefault(emptyList())
                list.id.takeIf { items.any { it.type == type && it.tmdbId == tmdbId } }
            }
        }.mapNotNull { it.await() }.toSet()
    }

    // --- Mapping ---

    private fun TraktListItem.toItem(): MediaItem? =
        movie?.let { traktItem(MediaType.Movie, it.ids, it.title, it.year) }
            ?: show?.let { traktItem(MediaType.Tv, it.ids, it.title, it.year) }

    private fun traktItem(type: MediaType, ids: TraktIds, title: String?, year: Int?): MediaItem? =
        ids.tmdb?.let { MediaItem(it, type, title.orEmpty(), null, null, year?.toString(), null) }

    private fun TraktProfile.toSocial() = SocialUser(
        SocialSource.Trakt,
        ids.slug ?: username.lowercase(),
        name?.takeIf { it.isNotBlank() } ?: username,
        images?.avatar?.full,
        isPrivate = private,
    )

    private fun AniUser.toSocial() =
        SocialUser(SocialSource.AniList, id.toString(), name, avatar?.large ?: avatar?.medium)

    private fun AniActivity.toActivity(): Activity? {
        val owner = user ?: return null
        return Activity(
            id = id,
            user = owner.toSocial(),
            text = text?.let(::plainText),
            media = media?.let {
                ActivityMedia(
                    it.id,
                    it.title.display,
                    it.coverImage?.large,
                    manga = it.type == "MANGA",
                    bannerUrl = it.bannerImage,
                )
            },
            status = status,
            progress = progress,
            createdAt = Instant.ofEpochSecond(createdAt),
            likes = likeCount,
            replies = replyCount,
            liked = isLiked,
        )
    }

    private fun AniListEntryDto.toLibraryItem(type: LibraryType): LibraryItem? {
        val m = media ?: return null
        return LibraryItem(
            entryId = id,
            mediaId = m.id,
            type = type,
            title = m.title.display,
            coverUrl = m.coverImage?.large,
            status = ListStatus.from(status) ?: ListStatus.Current,
            progress = progress ?: 0,
            total = if (type == LibraryType.Manga) m.chapters else m.episodes,
            score = score?.toInt() ?: 0,
            format = m.format,
            year = m.seasonYear,
            siteUrl = m.siteUrl,
            nextEpisode = m.nextAiringEpisode?.episode,
            nextAiringAt = m.nextAiringEpisode?.airingAt?.let(Instant::ofEpochSecond),
            updatedAt = updatedAt ?: 0,
        )
    }

    private fun <T> GraphQlResponse<T>.orThrow(): T {
        errors.firstOrNull()?.let { throw IOException(it.message) }
        return data ?: throw IOException("Empty response")
    }

    private val unknownUser = SocialUser(SocialSource.AniList, "0", "?", null)

    private companion object {
        /** Trakt's answers for a private profile: unauthorized, forbidden, or hidden as not found. */
        val PRIVATE_CODES = setOf(401, 403, 404)
    }
}

private val TAGS = Regex("<[^>]+>")
private val HTML_LINK = Regex("""<a\s[^>]*href=["']([^"']+)["'][^>]*>(.*?)</a>""", RegexOption.IGNORE_CASE)
private val IMAGES = Regex("""img\d*%?\((.*?)\)""")
private val SPOILERS = Regex("""~!(.*?)!~""", RegexOption.DOT_MATCHES_ALL)
private val YOUTUBE = Regex("""youtube\((.*?)\)""")

/** AniList text is Markdown with HTML and its own image/video tags: keep the words, drop the markup. */
internal fun plainText(text: String): String = text
    // Keep HTML links as Markdown links so the text can still show them as tappable.
    .replace(HTML_LINK) { "[${it.groupValues[2].replace(TAGS, "").trim()}](${it.groupValues[1]})" }
    .replace(TAGS, "")
    .replace(IMAGES, "")
    .replace(YOUTUBE, "$1")
    .replace(SPOILERS, "$1")
    .replace("&quot;", "\"").replace("&#039;", "'").replace("&amp;", "&")
    .replace(Regex("\n{3,}"), "\n\n")
    .trim()

/** Totals worked out from watched lists: each play times the runtime (episodes use the show's). */
internal fun countedStats(movies: List<TraktWatchedMovie>?, shows: List<TraktWatchedShow>?): UserStats? {
    if (movies == null && shows == null) return null
    val m = movies.orEmpty()
    val s = shows.orEmpty()
    return UserStats(
        movies = m.size,
        shows = s.size,
        episodes = s.sumOf { it.plays },
        minutes = m.sumOf { it.plays.toLong() * (it.movie.runtime ?: 0) } +
            s.sumOf { it.plays.toLong() * (it.show.runtime ?: 0) },
    )
}
