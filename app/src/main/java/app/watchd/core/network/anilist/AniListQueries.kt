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

    val MEDIA = """
        query (${'$'}id: Int) {
          media: Media(id: ${'$'}id, type: ANIME) {
            $MEDIA_CARD_FIELDS
            description(asHtml: false)
          }
        }
    """.trimIndent()
}
