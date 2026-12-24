package app.watchd.core.network.anilist

import kotlinx.serialization.Serializable

@Serializable
data class StatsViewerData(val viewer: AniStatsViewer? = null)

@Serializable
data class AniStatsViewer(val statistics: AniStatsRoot? = null)

@Serializable
data class AniStatsRoot(val anime: AniTypeStats? = null, val manga: AniTypeStats? = null)

/** AniList's own numbers for one list type. Anime fill the episode fields, manga the chapter ones. */
@Serializable
data class AniTypeStats(
    val count: Int = 0,
    val meanScore: Double = 0.0,
    val minutesWatched: Long = 0,
    val episodesWatched: Int = 0,
    val chaptersRead: Int = 0,
    val genres: List<AniGenreStat> = emptyList(),
    val formats: List<AniFormatStat> = emptyList(),
    val statuses: List<AniStatusStat> = emptyList(),
    val scores: List<AniScoreStat> = emptyList(),
    val releaseYears: List<AniYearStat> = emptyList(),
    val studios: List<AniStudioStat> = emptyList(),
    val voiceActors: List<AniVoiceActorStat> = emptyList(),
    val staff: List<AniStaffStat> = emptyList(),
    val tags: List<AniTagStat> = emptyList(),
)

@Serializable
data class AniGenreStat(
    val genre: String? = null,
    val count: Int = 0,
    val meanScore: Double = 0.0,
    val minutesWatched: Long = 0,
)

@Serializable
data class AniFormatStat(val format: String? = null, val count: Int = 0)

@Serializable
data class AniStatusStat(val status: String? = null, val count: Int = 0)

@Serializable
data class AniScoreStat(val score: Int? = null, val count: Int = 0)

@Serializable
data class AniYearStat(val releaseYear: Int? = null, val count: Int = 0)

@Serializable
data class AniStudioStat(val studio: AniNamed? = null, val count: Int = 0, val meanScore: Double = 0.0)

@Serializable
data class AniNamed(val id: Long = 0, val name: String? = null)

@Serializable
data class AniVoiceActorStat(val voiceActor: AniStatPerson? = null, val count: Int = 0, val meanScore: Double = 0.0)

@Serializable
data class AniStaffStat(val staff: AniStatPerson? = null, val count: Int = 0, val meanScore: Double = 0.0)

@Serializable
data class AniStatPerson(val id: Long = 0, val name: AniStaffName? = null, val image: AniImage? = null)

@Serializable
data class AniTagStat(val tag: AniNamed? = null, val count: Int = 0)

@Serializable
data class ActivityViewerData(val viewer: AniActivityViewer? = null)

@Serializable
data class AniActivityViewer(val stats: AniActivityStats? = null)

@Serializable
data class AniActivityStats(val activityHistory: List<AniActivityDay> = emptyList())

/** [date] is the start of the day in seconds; [amount] the number of activities that day. */
@Serializable
data class AniActivityDay(val date: Long = 0, val amount: Int = 0)
