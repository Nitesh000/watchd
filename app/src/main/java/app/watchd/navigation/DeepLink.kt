package app.watchd.navigation

import android.content.Context
import android.content.Intent
import app.watchd.MainActivity
import app.watchd.core.model.MediaType

/** In-app destinations opened from notifications and widgets. */
sealed interface DeepLink {
    data class Title(val type: MediaType, val tmdbId: Long, val title: String) : DeepLink
    data object Continue : DeepLink

    companion object {
        private const val EXTRA_TARGET = "app.watchd.extra.TARGET"
        private const val EXTRA_TYPE = "app.watchd.extra.TYPE"
        private const val EXTRA_TMDB = "app.watchd.extra.TMDB"
        private const val EXTRA_TITLE = "app.watchd.extra.TITLE"
        private const val TARGET_TITLE = "title"
        private const val TARGET_CONTINUE = "continue"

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
            }
        }

        fun from(intent: Intent?): DeepLink? = when (intent?.getStringExtra(EXTRA_TARGET)) {
            TARGET_TITLE -> {
                val type = runCatching { MediaType.valueOf(intent.getStringExtra(EXTRA_TYPE).orEmpty()) }.getOrNull()
                val id = intent.getLongExtra(EXTRA_TMDB, -1)
                if (type != null && id > 0) Title(type, id, intent.getStringExtra(EXTRA_TITLE).orEmpty()) else null
            }
            TARGET_CONTINUE -> Continue
            else -> null
        }
    }
}
