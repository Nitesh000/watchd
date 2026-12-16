package app.watchd.core.data.anime

import app.watchd.core.common.AnimeSeason
import app.watchd.core.model.AnimeItem
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.AniListQueries
import app.watchd.core.network.anilist.AniMediaDto
import app.watchd.core.network.anilist.GraphQlRequest
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class AnimeRepository @Inject constructor(private val api: AniListApi) {

    suspend fun seasonal(season: AnimeSeason, page: Int = 1, includeAdult: Boolean = false): List<AnimeItem> {
        val response = api.seasonal(
            GraphQlRequest(
                query = AniListQueries.SEASONAL,
                variables = buildJsonObject {
                    put("season", season.season.name)
                    put("year", season.year)
                    put("page", page)
                    put("isAdult", includeAdult)
                },
            ),
        )
        response.errors.firstOrNull()?.let { throw IOException(it.message) }
        return response.data?.page?.media.orEmpty().map { it.toAnimeItem() }
    }
}

internal fun AniMediaDto.toAnimeItem() = AnimeItem(
    aniListId = id,
    malId = idMal,
    title = title.display,
    coverUrl = coverImage?.extraLarge ?: coverImage?.large,
    bannerUrl = bannerImage,
    coverColor = coverImage?.color,
    score = averageScore,
    episodes = episodes,
    format = format,
    studio = studios?.nodes?.firstOrNull()?.name,
    genres = genres,
    nextEpisode = nextAiringEpisode?.episode,
    nextAiringAt = nextAiringEpisode?.airingAt?.let(Instant::ofEpochSecond),
)
