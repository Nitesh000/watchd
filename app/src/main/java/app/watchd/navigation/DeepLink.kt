package app.watchd.navigation

import android.content.Context
import android.content.Intent
import app.watchd.MainActivity
import app.watchd.core.common.ShareLinks
import app.watchd.core.model.MediaType

/** In-app destinations opened from notifications, widgets and shared links. */
sealed interface DeepLink {
    data class Title(val type: MediaType, val tmdbId: Long, val title: String) : DeepLink
    data object Continue : DeepLink
    data object Stats : DeepLink
    data object Calendar : DeepLink
    data class Anime(val aniListId: Long, val title: String) : DeepLink

    companion object {
        private const val EXTRA_TARGET = "app.watchd.extra.TARGET"
        private const val EXTRA_TYPE = "app.watchd.extra.TYPE"
        private const val EXTRA_TMDB = "app.watchd.extra.TMDB"
        private const val EXTRA_TITLE = "app.watchd.extra.TITLE"
        private const val TARGET_TITLE = "title"
        private const val TARGET_CONTINUE = "continue"
        private const val TARGET_ANIME = "anime"
        private const val TARGET_STATS = "stats"
        private const val TARGET_CALENDAR = "calendar"
        private const val EXTRA_ANILIST = "app.watchd.extra.ANILIST"

        fun intent(context: Context, link: DeepLink): Intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            when (link) {
                is Title -> {
                    // A unique data URI keeps PendingIntents for different titles apart.
                    data = android.net.Uri.parse("watchd-internal://title/${link.type.name}/${link.tmdbId}")
                    putExtra(EXTRA_TARGET, TARGET_TITLE)
                    putExtra(EXTRA_TYPE, link.type.name)
                    putExtra(EXTRA_TMDB, link.tmdbId)
                    putExtra(EXTRA_TITLE, link.title)
                }
                Continue -> putExtra(EXTRA_TARGET, TARGET_CONTINUE)
                Stats -> {
                    data = android.net.Uri.parse("watchd-internal://stats")
                    putExtra(EXTRA_TARGET, TARGET_STATS)
                }
                Calendar -> {
                    data = android.net.Uri.parse("watchd-internal://calendar")
                    putExtra(EXTRA_TARGET, TARGET_CALENDAR)
                }
                is Anime -> {
                    data = android.net.Uri.parse("watchd-internal://anime/${link.aniListId}")
                    putExtra(EXTRA_TARGET, TARGET_ANIME)
                    putExtra(EXTRA_ANILIST, link.aniListId)
                    putExtra(EXTRA_TITLE, link.title)
                }
            }
        }

        /** A shared title link (see [ShareLinks]). */
        fun from(uri: android.net.Uri): DeepLink? = when (val target = ShareLinks.parse(uri)) {
            is ShareLinks.Target.Title -> Title(target.type, target.tmdbId, target.title)
            is ShareLinks.Target.Anime -> Anime(target.aniListId, target.title)
            null -> null
        }

        fun from(intent: Intent?): DeepLink? = when (intent?.getStringExtra(EXTRA_TARGET)) {
            TARGET_TITLE -> {
                val type = runCatching { MediaType.valueOf(intent.getStringExtra(EXTRA_TYPE).orEmpty()) }.getOrNull()
                val id = intent.getLongExtra(EXTRA_TMDB, -1)
                if (type != null && id > 0) Title(type, id, intent.getStringExtra(EXTRA_TITLE).orEmpty()) else null
            }
            TARGET_CONTINUE -> Continue
            TARGET_STATS -> Stats
            TARGET_CALENDAR -> Calendar
            TARGET_ANIME -> intent.getLongExtra(EXTRA_ANILIST, -1).takeIf { it > 0 }
                ?.let { Anime(it, intent.getStringExtra(EXTRA_TITLE).orEmpty()) }
            else -> null
        }
    }
}
