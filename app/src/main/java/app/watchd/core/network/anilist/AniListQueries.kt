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
            staff(perPage: 4, sort: [RELEVANCE]) { edges { role node { id name { userPreferred } } } }
            averageScore popularity genres
            tags { name rank isMediaSpoiler isGeneralSpoiler category }
            studios(isMain: true) { nodes { name } }
            nextAiringEpisode { episode airingAt timeUntilAiring }
            stats { scoreDistribution { score amount } statusDistribution { status amount } }
            characters(sort: [ROLE, RELEVANCE], perPage: 16) {
              edges { role node { id name { userPreferred } image { large } }
                voiceActors(language: JAPANESE, sort: RELEVANCE) { id name { userPreferred } image { large } } }
            }
            relations { edges { relationType node { id type format title { userPreferred } coverImage { large } } } }
            recommendations(sort: RATING_DESC, perPage: 12) {
              nodes { mediaRecommendation { id type format title { userPreferred } coverImage { large } } }
            }
            externalLinks { site url type color icon }
            reviews(sort: RATING_DESC, perPage: 5) {
              nodes { id summary score rating ratingAmount siteUrl user { name avatar { medium } } }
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
            airingSchedules(airingAt_greater: ${'$'}from, airingAt_lesser: ${'$'}to, sort: TIME) {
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
            airingSchedules(mediaId_in: ${'$'}ids, airingAt_greater: ${'$'}from, airingAt_lesser: ${'$'}to, sort: TIME) {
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
          ${'$'}genresNot: [String], ${'$'}startFrom: FuzzyDateInt, ${'$'}startTo: FuzzyDateInt
        ) {
          page: Page(page: ${'$'}page, perPage: ${'$'}perPage) {
            pageInfo { hasNextPage currentPage }
            media(
              type: ${'$'}type, search: ${'$'}search, sort: ${'$'}sort, format_in: ${'$'}format, status: ${'$'}status,
              season: ${'$'}season, seasonYear: ${'$'}year, genre_in: ${'$'}genres, genre_not_in: ${'$'}genresNot,
              isAdult: ${'$'}isAdult, averageScore_greater: ${'$'}minScore, countryOfOrigin: ${'$'}country,
              startDate_greater: ${'$'}startFrom, startDate_lesser: ${'$'}startTo
            ) {
              $MEDIA_CARD_FIELDS
            }
          }
        }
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
            age homeTown yearsActive favourites siteUrl
            characterMedia(perPage: 50, sort: [POPULARITY_DESC]) {
              edges {
                characterRole
                node { $MEDIA_CARD_FIELDS type isAdult }
                characters { id name { userPreferred } image { large } }
              }
            }
            staffMedia(perPage: 25, sort: [POPULARITY_DESC], type: ANIME) {
              edges { staffRole node { $MEDIA_CARD_FIELDS type isAdult } }
            }
          }
        }
    """.trimIndent()

    val VIEWER = """
        query { viewer: Viewer { id name avatar { large } bannerImage } }
    """.trimIndent()

    /** The signed-in user's list entry for one title (anime or manga). */
    val LIST_ENTRY = """
        query (${'$'}id: Int) {
          media: Media(id: ${'$'}id) {
            id type episodes chapters
            mediaListEntry { id status progress score(format: POINT_100) repeat }
          }
        }
    """.trimIndent()

    val SAVE_LIST_ENTRY = """
        mutation (${'$'}mediaId: Int, ${'$'}status: MediaListStatus, ${'$'}progress: Int, ${'$'}scoreRaw: Int) {
          entry: SaveMediaListEntry(mediaId: ${'$'}mediaId, status: ${'$'}status, progress: ${'$'}progress, scoreRaw: ${'$'}scoreRaw) {
            id status progress score(format: POINT_100) repeat
          }
        }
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
}
