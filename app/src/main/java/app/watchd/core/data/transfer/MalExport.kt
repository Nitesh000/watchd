package app.watchd.core.data.transfer

import app.watchd.core.database.AnimeMappingEntity
import app.watchd.core.database.HistoryEntity
import app.watchd.core.model.AnimeItem

/**
 * Turns Trakt episode plays into MAL entries. One Trakt show season can hold several AniList entries
 * (cours), told apart by their episode offsets. An entry covers episodes from its offset up to the next
 * entry's offset, or up to its own episode count.
 */
internal fun buildMalEntries(
    episodes: List<HistoryEntity>,
    mappings: List<AnimeMappingEntity>,
    anime: Map<Long, AnimeItem>,
    showRatings: Map<Long, Int>,
): List<MalEntry> {
    val watchedByShowSeason = episodes
        .filter { it.tmdbId != null && it.season != null && it.episode != null }
        .groupBy({ it.tmdbId!! to it.season!! }, { it.episode!! })
        .mapValues { (_, numbers) -> numbers.toSet() }
    val groups = mappings.filter { it.malId != null && it.tmdbTvId != null }
        .groupBy { it.tmdbTvId!! to (it.season ?: 1) }
    return groups.flatMap { (key, entries) ->
        val watched = watchedByShowSeason[key].orEmpty()
        val sorted = entries.sortedBy { it.episodeOffset }
        sorted.mapIndexedNotNull { index, m ->
            val info = anime[m.anilistId]
            val total = info?.episodes
            val nextOffset = sorted.getOrNull(index + 1)?.episodeOffset
            val upper = listOfNotNull(nextOffset, total?.let { m.episodeOffset + it }).minOrNull() ?: Int.MAX_VALUE
            val count = watched.count { it > m.episodeOffset && it <= upper }
            if (count == 0) return@mapIndexedNotNull null
            MalEntry(
                malId = m.malId!!,
                title = info?.title.orEmpty(),
                totalEpisodes = total,
                watchedEpisodes = count,
                score = showRatings[key.first],
                status = if (total != null && count >= total) MalStatus.Completed else MalStatus.Watching,
                aniListId = m.anilistId,
            )
        }
    }.sortedBy { it.title }
}
