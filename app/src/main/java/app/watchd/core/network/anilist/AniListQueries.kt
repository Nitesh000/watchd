package app.watchd.core.network.anilist

/**
 * GraphQL documents. Root fields are aliased to lowercase (`page: Page`, `media: Media`) so the
 * response maps onto idiomatic Kotlin property names.
 */
object AniListQueries {
    private const val MEDIA_CARD_FIELDS = """
        id idMal
        title { romaji english userPreferred }
        coverImage { extraLarge large color }
        bannerImage averageScore episodes format status season seasonYear genres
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
          media: Media(id: ${'$'}id, type: ANIME) {
            id idMal
            title { romaji english native userPreferred }
            coverImage { extraLarge large color }
            bannerImage description(asHtml: false) format status episodes duration season seasonYear
            averageScore popularity genres
            tags { name rank isMediaSpoiler isGeneralSpoiler }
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

    val MEDIA = """
        query (${'$'}id: Int) {
          media: Media(id: ${'$'}id, type: ANIME) {
            $MEDIA_CARD_FIELDS
            description(asHtml: false)
          }
        }
    """.trimIndent()
}
