package app.watchd.feature.quick

import androidx.compose.runtime.staticCompositionLocalOf
import app.watchd.core.model.AnimeItem
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType

/** Something a long press can act on without opening its page. */
sealed interface QuickTarget {
    val title: String
    val imageUrl: String?
    val subtitle: String?

    data class Title(
        val type: MediaType,
        val tmdbId: Long,
        override val title: String,
        override val imageUrl: String?,
        override val subtitle: String? = null,
    ) : QuickTarget

    data class Anime(
        val aniListId: Long,
        override val title: String,
        override val imageUrl: String?,
        override val subtitle: String? = null,
    ) : QuickTarget
}

/** Opens the quick actions sheet for a target. The app root provides it; previews get a no-op. */
// App-wide like LocalDisplayPrefs: threading it through every screen to every poster would be worse.
@Suppress("CompositionLocalAllowlist")
val LocalQuickActions = staticCompositionLocalOf<(QuickTarget) -> Unit> { {} }

fun MediaItem.quickTarget() = QuickTarget.Title(type, tmdbId, title, posterUrl, year)

fun AnimeItem.quickTarget() = QuickTarget.Anime(aniListId, title, coverUrl, studio ?: format)
