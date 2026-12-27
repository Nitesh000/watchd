package app.watchd.core.network.anilist

/**
 * GraphQL documents. Root fields are aliased to lowercase (`page: Page`, `media: Media`) so the
 * response maps onto idiomatic Kotlin property names.
 */
object AniListQueries {
    private const val MEDIA_CARD_FIELDS = """
        id idMal type
        title { romaji english userPreferred }
        coverImage { extraLarge large color }
        bannerImage averageScore episodes chapters volumes format status season seasonYear genres
        nextAiringEpisode { episode airingAt timeUntilAiring }
        studios(isMain: true) { nodes { name } }
    """

    val SEASONAL = """
        query (${'$'}season: MediaSeason, ${'$'}year: Int, ${'$'}page: Int, ${'$'}isAdult: Boolean) {
          page: Page(page: ${'$'}page, perPage: 30) {
            pageInfo { hasNextPage currentPage }
            media(season: ${'$'}season, seasonYear: ${'$'}year, type: ANIME, sort: POPULARITY_DESC, isAdult: ${'$'}isAdult) {
              $MEDIA_CARD_FIELDS
            }
          }
        }
    """.trimIndent()

    val MEDIA_DETAIL = """
        query (${'$'}id: Int) {
          media: Media(id: ${'$'}id) {
            id idMal type
            title { romaji english native userPreferred }
            coverImage { extraLarge large color }
            bannerImage description(asHtml: false) format status episodes chapters volumes duration season seasonYear
            startDate { year }
            staff(perPage: 25, sort: [RELEVANCE]) { edges { role node { id name { userPreferred } image { medium } } } }
            averageScore popularity genres
            tags { name rank isMediaSpoiler isGeneralSpoiler category }
            studios(isMain: true) { nodes { name } }
            allStudios: studios { edges { isMain node { id name isAnimationStudio } } }
            nextAiringEpisode { episode airingAt timeUntilAiring }
            stats { scoreDistribution { score amount } statusDistribution { status amount } }
            characters(sort: [ROLE, RELEVANCE], perPage: 16) {
              edges { role node { id name { userPreferred } image { large } isFavourite favourites }
                voiceActors(language: JAPANESE, sort: RELEVANCE) { id name { userPreferred } image { large } } }
            }
            relations { edges { relationType node { id type format title { userPreferred } coverImage { large } } } }
            recommendations(sort: RATING_DESC, perPage: 12) {
              nodes { id rating userRating mediaRecommendation { id type format title { userPreferred } coverImage { large } } }
            }
            externalLinks { site url type color icon }
            trailer { id site }
            reviews(sort: RATING_DESC, perPage: 5) {
              nodes { id summary score rating ratingAmount userRating siteUrl user { id name avatar { medium } } }
            }
            siteUrl
          }
        }
    """.trimIndent()

    val BY_IDS = """
        query (${'$'}ids: [Int], ${'$'}page: Int) {
          page: Page(page: ${'$'}page, perPage: 50) {
            pageInfo { hasNextPage currentPage }
            media(id_in: ${'$'}ids, type: ANIME) { $MEDIA_CARD_FIELDS }
          }
        }
    """.trimIndent()

    val AIRING = """
        query (${'$'}from: Int, ${'$'}to: Int, ${'$'}page: Int) {
          page: Page(page: ${'$'}page, perPage: 50) {
            pageInfo { hasNextPage currentPage }
            airingSchedules(airingAt_greater: ${'$'}from, airingAt_lesser: ${'$'}to, sort: [TIME, ID]) {
              id episode airingAt
              media { id idMal isAdult title { romaji english userPreferred } coverImage { large color } format popularity }
            }
          }
        }
    """.trimIndent()

    /** Upcoming airings of specific shows (the user's list), for alerts. */
    val AIRING_FOR = """
        query (${'$'}ids: [Int], ${'$'}from: Int, ${'$'}to: Int, ${'$'}page: Int) {
          page: Page(page: ${'$'}page, perPage: 50) {
            pageInfo { hasNextPage currentPage }
            airingSchedules(mediaId_in: ${'$'}ids, airingAt_greater: ${'$'}from, airingAt_lesser: ${'$'}to, sort: [TIME, ID]) {
              id episode airingAt
              media { id idMal isAdult title { romaji english userPreferred } coverImage { large color } format popularity }
            }
          }
        }
    """.trimIndent()

    /**
     * Every browse filter in one document. AniList ignores variables that are left out, so callers
     * send only the filters that are set.
     */
    val BROWSE = """
        query (
          ${'$'}page: Int, ${'$'}perPage: Int, ${'$'}search: String, ${'$'}sort: [MediaSort], ${'$'}format: [MediaFormat],
          ${'$'}status: MediaStatus, ${'$'}season: MediaSeason, ${'$'}year: Int, ${'$'}genres: [String],
          ${'$'}isAdult: Boolean, ${'$'}minScore: Int, ${'$'}country: CountryCode, ${'$'}type: MediaType,
          ${'$'}genresNot: [String], ${'$'}startFrom: FuzzyDateInt, ${'$'}startTo: FuzzyDateInt,
          ${'$'}tags: [String], ${'$'}tagsNot: [String], ${'$'}tagRank: Int, ${'$'}sources: [MediaSource],
          ${'$'}episodesMore: Int, ${'$'}episodesLess: Int, ${'$'}chaptersMore: Int, ${'$'}chaptersLess: Int,
          ${'$'}durationMore: Int, ${'$'}durationLess: Int, ${'$'}popularityMore: Int, ${'$'}onList: Boolean
        ) {
          page: Page(page: ${'$'}page, perPage: ${'$'}perPage) {
            pageInfo { hasNextPage currentPage }
            media(
              type: ${'$'}type, search: ${'$'}search, sort: ${'$'}sort, format_in: ${'$'}format, status: ${'$'}status,
              season: ${'$'}season, seasonYear: ${'$'}year, genre_in: ${'$'}genres, genre_not_in: ${'$'}genresNot,
              isAdult: ${'$'}isAdult, averageScore_greater: ${'$'}minScore, countryOfOrigin: ${'$'}country,
              startDate_greater: ${'$'}startFrom, startDate_lesser: ${'$'}startTo,
              tag_in: ${'$'}tags, tag_not_in: ${'$'}tagsNot, minimumTagRank: ${'$'}tagRank, source_in: ${'$'}sources,
              episodes_greater: ${'$'}episodesMore, episodes_lesser: ${'$'}episodesLess,
              chapters_greater: ${'$'}chaptersMore, chapters_lesser: ${'$'}chaptersLess,
              duration_greater: ${'$'}durationMore, duration_lesser: ${'$'}durationLess,
              popularity_greater: ${'$'}popularityMore, onList: ${'$'}onList
            ) {
              $MEDIA_CARD_FIELDS
              popularity trending favourites duration updatedAt startDate { year month day }
            }
          }
        }
    """.trimIndent()

    /** Every AniList tag with its category, for the tag filter. */
    val TAGS = """
        query { MediaTagCollection { name category isAdult } }
    """.trimIndent()

    /** Daily trend points since a time; the caller sums them per show to rank a day, week or month. */
    val TRENDS = """
        query (${'$'}since: Int, ${'$'}page: Int) {
          page: Page(page: ${'$'}page, perPage: 50) {
            pageInfo { hasNextPage currentPage }
            mediaTrends(date_greater: ${'$'}since, sort: [TRENDING_DESC]) {
              mediaId trending
              media { type isAdult $MEDIA_CARD_FIELDS }
            }
          }
        }
    """.trimIndent()

    /** Recommendations for a few seed shows, to build "Recommended for you". */
    val RECOMMENDATIONS = """
        query (${'$'}ids: [Int]) {
          page: Page(page: 1, perPage: 10) {
            pageInfo { hasNextPage currentPage }
            media(id_in: ${'$'}ids, type: ANIME) {
              id
              recommendations(sort: RATING_DESC, perPage: 12) {
                nodes { rating mediaRecommendation { type isAdult $MEDIA_CARD_FIELDS } }
              }
            }
          }
        }
    """.trimIndent()

    val MEDIA = """
        query (${'$'}id: Int) {
          media: Media(id: ${'$'}id, type: ANIME) {
            $MEDIA_CARD_FIELDS
            description(asHtml: false)
          }
        }
    """.trimIndent()

    /** A voice actor or other staff member: profile, voice roles (anime and manga) and staff work. */
    val STAFF = """
        query (${'$'}id: Int) {
          staff: Staff(id: ${'$'}id) {
            id
            name { full native userPreferred }
            image { large }
            description(asHtml: false)
            primaryOccupations
            dateOfBirth { year month day }
            dateOfDeath { year month day }
            age homeTown yearsActive favourites isFavourite siteUrl
            known: characterMedia(perPage: 25, sort: [POPULARITY_DESC]) {
              edges {
                characterRole
                node { $MEDIA_CARD_FIELDS type isAdult }
                characters { id name { userPreferred } image { large } }
              }
            }
            characterMedia(perPage: 25, sort: [START_DATE_DESC]) {
              edges {
                characterRole
                node { $MEDIA_CARD_FIELDS type isAdult startDate { year month day } }
                characters { id name { userPreferred } image { large } }
              }
            }
            staffMedia(perPage: 25, sort: [START_DATE_DESC], type: ANIME) {
              edges { staffRole node { $MEDIA_CARD_FIELDS type isAdult startDate { year month day } } }
            }
          }
        }
    """.trimIndent()

    private const val PERSON_STAT = "id name { userPreferred } image { medium }"

    private const val TYPE_STATS = """
        count meanScore minutesWatched episodesWatched chaptersRead
        genres(limit: 10, sort: COUNT_DESC) { genre count meanScore minutesWatched }
        formats(sort: COUNT_DESC) { format count }
        statuses(sort: COUNT_DESC) { status count }
        scores(sort: MEAN_SCORE) { score count }
        releaseYears(sort: ID_DESC, limit: 40) { releaseYear count }
        studios(limit: 8, sort: COUNT_DESC) { studio { id name } count meanScore }
        voiceActors(limit: 12, sort: COUNT_DESC) { voiceActor { $PERSON_STAT } count meanScore }
        staff(limit: 8, sort: COUNT_DESC) { staff { $PERSON_STAT } count meanScore }
        tags(limit: 12, sort: COUNT_DESC) { tag { id name } count }
    """

    /** The signed-in user's AniList statistics, as AniList computes them. */
    val VIEWER_STATS = """
        query { viewer: Viewer { statistics { anime { $TYPE_STATS } manga { $TYPE_STATS } } } }
    """.trimIndent()

    val VIEWER = """
        query { viewer: Viewer { id name avatar { large } bannerImage } }
    """.trimIndent()

    /** The signed-in user's list entry for one title (anime or manga). */
    val LIST_ENTRY = """
        query (${'$'}id: Int) {
          media: Media(id: ${'$'}id) {
            id type episodes chapters
            mediaListEntry { id status progress score(format: POINT_100) repeat customLists(asArray: false) }
          }
          viewer: Viewer { mediaListOptions { animeList { customLists } mangaList { customLists } } }
        }
    """.trimIndent()

    val SAVE_LIST_ENTRY = """
        mutation (${'$'}mediaId: Int, ${'$'}status: MediaListStatus, ${'$'}progress: Int, ${'$'}scoreRaw: Int) {
          entry: SaveMediaListEntry(mediaId: ${'$'}mediaId, status: ${'$'}status, progress: ${'$'}progress, scoreRaw: ${'$'}scoreRaw) {
            id status progress score(format: POINT_100) repeat customLists(asArray: false)
          }
        }
    """.trimIndent()

    /** Puts an entry on exactly these custom lists. */
    val SET_CUSTOM_LISTS = """
        mutation (${'$'}mediaId: Int, ${'$'}lists: [String]) {
          entry: SaveMediaListEntry(mediaId: ${'$'}mediaId, customLists: ${'$'}lists) {
            id status progress score(format: POINT_100) repeat customLists(asArray: false)
          }
        }
    """.trimIndent()

    /** Replaces the user's anime custom list names. */
    val SET_ANIME_CUSTOM_LIST_NAMES = """
        mutation (${'$'}lists: [String]) { saved: UpdateUser(animeListOptions: { customLists: ${'$'}lists }) { id } }
    """.trimIndent()

    /** Replaces the user's manga custom list names. */
    val SET_MANGA_CUSTOM_LIST_NAMES = """
        mutation (${'$'}lists: [String]) { saved: UpdateUser(mangaListOptions: { customLists: ${'$'}lists }) { id } }
    """.trimIndent()

    val DELETE_LIST_ENTRY = """
        mutation (${'$'}id: Int) { result: DeleteMediaListEntry(id: ${'$'}id) { deleted } }
    """.trimIndent()

    /** A user's whole anime or manga list, grouped by status. */
    val LIST_COLLECTION = """
        query (${'$'}userId: Int, ${'$'}type: MediaType) {
          collection: MediaListCollection(userId: ${'$'}userId, type: ${'$'}type, sort: [UPDATED_TIME_DESC]) {
            lists {
              name status isCustomList
              entries {
                id status progress score(format: POINT_100) updatedAt
                media { $MEDIA_CARD_FIELDS type isAdult chapters volumes siteUrl }
              }
            }
          }
        }
    """.trimIndent()

    private const val USER_FIELDS = "id name avatar { large medium }"

    private const val ACTIVITY_FIELDS = """
        ... on TextActivity { id type text createdAt likeCount replyCount isLiked user { $USER_FIELDS } }
        ... on ListActivity {
          id type status progress createdAt likeCount replyCount isLiked user { $USER_FIELDS }
          media { id type title { romaji english userPreferred } coverImage { large } bannerImage }
        }
    """

    /** The people you follow ([following] true) or one user ([userId]), newest first. */
    private const val THREAD_FIELDS = """
        id title replyCount viewCount likeCount isLiked isSticky isLocked createdAt repliedAt
        user { id name avatar { large medium } }
    """

    /** Forum threads about one anime or manga, pinned first, then the most recently active. */
    val THREADS = """
        query (${'$'}mediaId: Int, ${'$'}page: Int) {
          page: Page(page: ${'$'}page, perPage: 20) {
            pageInfo { hasNextPage currentPage }
            threads(mediaCategoryId: ${'$'}mediaId, sort: [IS_STICKY, REPLIED_AT_DESC]) { $THREAD_FIELDS }
          }
        }
    """.trimIndent()

    val THREAD = """
        query (${'$'}id: Int) { thread: Thread(id: ${'$'}id) { $THREAD_FIELDS body(asHtml: false) } }
    """.trimIndent()

    val THREAD_COMMENTS = """
        query (${'$'}id: Int, ${'$'}page: Int) {
          page: Page(page: ${'$'}page, perPage: 25) {
            pageInfo { hasNextPage currentPage }
            threadComments(threadId: ${'$'}id, sort: [ID]) {
              id comment(asHtml: false) likeCount isLiked createdAt childComments
              user { id name avatar { large medium } }
            }
          }
        }
    """.trimIndent()

    /** Hearts or un-hearts a character or a staff member (whichever id is set). */
    val TOGGLE_FAVOURITE = """
        mutation (${'$'}character: Int, ${'$'}staff: Int) {
          saved: ToggleFavourite(characterId: ${'$'}character, staffId: ${'$'}staff) {
            characters(perPage: 1) { pageInfo { total } }
          }
        }
    """.trimIndent()

    val RATE_RECOMMENDATION = """
        mutation (${'$'}media: Int, ${'$'}rec: Int, ${'$'}rating: RecommendationRating) {
          saved: SaveRecommendation(mediaId: ${'$'}media, mediaRecommendationId: ${'$'}rec, rating: ${'$'}rating) {
            id rating userRating
          }
        }
    """.trimIndent()

    /** A studio's anime, newest first (announced ones without a date come first). */
    val STUDIO = """
        query (${'$'}id: Int, ${'$'}page: Int, ${'$'}sort: [MediaSort] = [START_DATE_DESC]) {
          studio: Studio(id: ${'$'}id) {
            id name isAnimationStudio favourites siteUrl
            media(page: ${'$'}page, perPage: 30, sort: ${'$'}sort) {
              pageInfo { hasNextPage currentPage }
              nodes { $MEDIA_CARD_FIELDS isAdult }
            }
          }
        }
    """.trimIndent()

    /** One review in full. */
    val REVIEW = """
        query (${'$'}id: Int) {
          review: Review(id: ${'$'}id) {
            id summary body(asHtml: false) score rating ratingAmount userRating createdAt siteUrl
            user { id name avatar { large medium } }
            media { id type title { romaji english userPreferred } }
          }
        }
    """.trimIndent()

    val RATE_REVIEW = """
        mutation (${'$'}id: Int, ${'$'}rating: ReviewRating) {
          review: RateReview(reviewId: ${'$'}id, rating: ${'$'}rating) { id rating ratingAmount userRating }
        }
    """.trimIndent()

    val SAVE_REVIEW = """
        mutation (${'$'}media: Int, ${'$'}summary: String, ${'$'}body: String, ${'$'}score: Int) {
          saved: SaveReview(mediaId: ${'$'}media, summary: ${'$'}summary, body: ${'$'}body, score: ${'$'}score) { id }
        }
    """.trimIndent()

    val NEW_THREAD = """
        mutation (${'$'}title: String, ${'$'}body: String, ${'$'}categories: [Int], ${'$'}media: [Int]) {
          saved: SaveThread(title: ${'$'}title, body: ${'$'}body, categories: ${'$'}categories, mediaCategories: ${'$'}media) { id }
        }
    """.trimIndent()

    val POST_THREAD_COMMENT = """
        mutation (${'$'}threadId: Int, ${'$'}parentId: Int, ${'$'}text: String) {
          saved: SaveThreadComment(threadId: ${'$'}threadId, parentCommentId: ${'$'}parentId, comment: ${'$'}text) { id }
        }
    """.trimIndent()

    val ACTIVITIES = """
        query (${'$'}page: Int, ${'$'}userId: Int, ${'$'}following: Boolean) {
          page: Page(page: ${'$'}page, perPage: 25) {
            pageInfo { hasNextPage currentPage }
            activities(userId: ${'$'}userId, isFollowing: ${'$'}following, sort: ID_DESC,
              type_in: [TEXT, ANIME_LIST, MANGA_LIST]) { $ACTIVITY_FIELDS }
          }
        }
    """.trimIndent()

    /** Stories: what the people you follow posted or watched since [since] (unix seconds). */
    val STORIES = """
        query (${'$'}since: Int) {
          page: Page(page: 1, perPage: 50) {
            pageInfo { hasNextPage currentPage }
            activities(isFollowing: true, createdAt_greater: ${'$'}since, sort: ID_DESC,
              type_in: [TEXT, ANIME_LIST, MANGA_LIST]) { $ACTIVITY_FIELDS }
          }
        }
    """.trimIndent()

    val ACTIVITY = """
        query (${'$'}id: Int) { activity: Activity(id: ${'$'}id) { $ACTIVITY_FIELDS } }
    """.trimIndent()

    val REPLIES = """
        query (${'$'}id: Int, ${'$'}page: Int) {
          page: Page(page: ${'$'}page, perPage: 50) {
            pageInfo { hasNextPage currentPage }
            activityReplies(activityId: ${'$'}id) { id text createdAt likeCount isLiked user { $USER_FIELDS } }
          }
        }
    """.trimIndent()

    val POST_STATUS = """
        mutation (${'$'}text: String) { saved: SaveTextActivity(text: ${'$'}text) { id } }
    """.trimIndent()

    val POST_REPLY = """
        mutation (${'$'}id: Int, ${'$'}text: String) { saved: SaveActivityReply(activityId: ${'$'}id, text: ${'$'}text) { id } }
    """.trimIndent()

    /** [type] is ACTIVITY or ACTIVITY_REPLY. */
    val TOGGLE_LIKE = """
        mutation (${'$'}id: Int, ${'$'}type: LikeableType) {
          saved: ToggleLikeV2(id: ${'$'}id, type: ${'$'}type) {
            ... on TextActivity { id likeCount isLiked }
            ... on ListActivity { id likeCount isLiked }
            ... on ActivityReply { id likeCount isLiked }
            ... on Thread { id likeCount isLiked }
            ... on ThreadComment { id likeCount isLiked }
          }
        }
    """.trimIndent()

    val TOGGLE_FOLLOW = """
        mutation (${'$'}id: Int) { saved: ToggleFollow(userId: ${'$'}id) { id isFollowing } }
    """.trimIndent()

    val SEARCH_USERS = """
        query (${'$'}search: String) {
          page: Page(perPage: 25) { pageInfo { hasNextPage currentPage } users(search: ${'$'}search) { $USER_FIELDS } }
        }
    """.trimIndent()

    val FOLLOWING = """
        query (${'$'}id: Int!, ${'$'}page: Int) {
          page: Page(page: ${'$'}page, perPage: 50) {
            pageInfo { hasNextPage currentPage } following(userId: ${'$'}id, sort: USERNAME) { $USER_FIELDS }
          }
        }
    """.trimIndent()

    val FOLLOWERS = """
        query (${'$'}id: Int!, ${'$'}page: Int) {
          page: Page(page: ${'$'}page, perPage: 50) {
            pageInfo { hasNextPage currentPage } followers(userId: ${'$'}id, sort: USERNAME) { $USER_FIELDS }
          }
        }
    """.trimIndent()

    /** The profile without the signed-in-only fields and stats: the fallback when the full one fails. */
    val USER_BASIC = """
        query (${'$'}id: Int, ${'$'}name: String) {
          user: User(id: ${'$'}id, name: ${'$'}name) { $USER_FIELDS bannerImage about siteUrl }
        }
    """.trimIndent()

    val USER = """
        query (${'$'}id: Int, ${'$'}name: String) {
          user: User(id: ${'$'}id, name: ${'$'}name) {
            $USER_FIELDS bannerImage about isFollowing isFollower siteUrl
            statistics {
              anime { count episodesWatched minutesWatched meanScore }
              manga { count chaptersRead meanScore }
            }
          }
        }
    """.trimIndent()
}
