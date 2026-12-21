package app.watchd.core.alerts

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.watchd.R
import app.watchd.core.model.MediaType
import app.watchd.navigation.DeepLink

/** Posts the "new episode" notification when an alarm from [AlertScheduler] fires. */
class AlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_AIRED) return
        val show = intent.getStringExtra(EXTRA_SHOW) ?: return
        val season = intent.getIntExtra(EXTRA_SEASON, 0)
        val number = intent.getIntExtra(EXTRA_NUMBER, 0)
        val episodeTitle = intent.getStringExtra(EXTRA_EPISODE_TITLE)
        val tmdbId = intent.getLongExtra(EXTRA_TMDB, -1)
        val aniListId = intent.getLongExtra(EXTRA_ANILIST, -1)
        val requestCode = intent.getIntExtra(EXTRA_REQUEST, 0)
        if (!canPost(context)) return
        ensureChannel(context)
        val link = when {
            aniListId > 0 -> DeepLink.Anime(aniListId, show)
            tmdbId > 0 -> DeepLink.Title(MediaType.Tv, tmdbId, show)
            else -> DeepLink.Continue
        }
        val content = PendingIntent.getActivity(
            context,
            requestCode,
            DeepLink.intent(context, link),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val code = if (aniListId > 0) {
            context.getString(R.string.alert_anime_episode, number)
        } else {
            context.getString(R.string.alert_episode_code, season, number)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.alert_title, show))
            .setContentText(listOfNotNull(code, episodeTitle).joinToString(" · "))
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setContentIntent(content)
            .setGroup(GROUP)
            .build()
        @Suppress("MissingPermission") // Checked by canPost().
        NotificationManagerCompat.from(context).notify(requestCode, notification)
    }

    companion object {
        const val ACTION_AIRED = "app.watchd.action.EPISODE_AIRED"
        const val CHANNEL_ID = "new_episodes"
        private const val GROUP = "new_episodes"
        private const val EXTRA_SHOW = "show"
        private const val EXTRA_SEASON = "season"
        private const val EXTRA_NUMBER = "number"
        private const val EXTRA_EPISODE_TITLE = "episode_title"
        private const val EXTRA_TMDB = "tmdb"
        private const val EXTRA_ANILIST = "anilist"
        private const val EXTRA_REQUEST = "request"

        fun putAlert(intent: Intent, alert: EpisodeAlert) {
            intent.putExtra(EXTRA_SHOW, alert.showTitle)
                .putExtra(EXTRA_SEASON, alert.season)
                .putExtra(EXTRA_NUMBER, alert.number)
                .putExtra(EXTRA_EPISODE_TITLE, alert.episodeTitle)
                .putExtra(EXTRA_TMDB, alert.showTmdbId ?: -1L)
                .putExtra(EXTRA_ANILIST, alert.aniListId ?: -1L)
                .putExtra(EXTRA_REQUEST, alert.requestCode)
        }

        fun canPost(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.alert_channel),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.alert_channel_description)
                },
            )
        }
    }
}
