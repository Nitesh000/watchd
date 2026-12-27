package app.watchd.core.network.anilist

import kotlinx.serialization.Serializable

@Serializable
data class ViewerData(val viewer: AniViewer? = null)

@Serializable
data class AniViewer(
    val id: Long,
    val name: String,
    val avatar: AniImage? = null,
    val bannerImage: String? = null,
)

@Serializable
data class ListEntryData(val media: AniListEntryMedia? = null, val viewer: AniListOptionsViewer? = null)

@Serializable
data class AniListOptionsViewer(val mediaListOptions: AniMediaListOptions? = null)

@Serializable
data class AniMediaListOptions(val animeList: AniListTypeOptions? = null, val mangaList: AniListTypeOptions? = null)

@Serializable
data class AniListTypeOptions(val customLists: List<String?>? = null)

@Serializable
data class AniListEntryMedia(
    val id: Long,
    val type: String? = null,
    val episodes: Int? = null,
    val chapters: Int? = null,
    val mediaListEntry: AniListEntryDto? = null,
)

/** A list entry. [score] is on the 100-point scale; [status] is CURRENT, PLANNING, COMPLETED, etc. */
@Serializable
data class AniListEntryDto(
    val id: Long,
    val status: String? = null,
    val progress: Int? = null,
    val score: Double? = null,
    val repeat: Int? = null,
    val updatedAt: Long? = null,
    val media: AniListCollectionMedia? = null,
    /** Custom list name to whether this entry is on it. */
    val customLists: Map<String, Boolean>? = null,
)

@Serializable
data class SaveListEntryData(val entry: AniListEntryDto? = null)

@Serializable
data class DeleteListEntryData(val result: AniDeleted? = null)

@Serializable
data class AniDeleted(val deleted: Boolean = false)

@Serializable
data class ListCollectionData(val collection: AniListCollection? = null)

@Serializable
data class AniListCollection(val lists: List<AniListGroup?> = emptyList())

@Serializable
data class AniListGroup(
    val name: String? = null,
    val status: String? = null,
    val isCustomList: Boolean = false,
    val entries: List<AniListEntryDto?> = emptyList(),
)

/** The media of a list entry: card fields plus manga counts and the AniList page. */
@Serializable
data class AniListCollectionMedia(
    val id: Long,
    val idMal: Long? = null,
    val type: String? = null,
    val isAdult: Boolean = false,
    val title: AniTitle = AniTitle(),
    val coverImage: AniCoverImage? = null,
    val averageScore: Int? = null,
    val episodes: Int? = null,
    val chapters: Int? = null,
    val volumes: Int? = null,
    val format: String? = null,
    val status: String? = null,
    val seasonYear: Int? = null,
    val nextAiringEpisode: AniAiring? = null,
    val siteUrl: String? = null,
)
