package app.watchd.feature.settings

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.backup.RestoreChoice
import app.watchd.core.data.backup.RestorePlan
import app.watchd.core.data.backup.RestoreResult
import app.watchd.core.designsystem.component.currentLocale
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * What a backup would bring back, before anything changes: one tickable row per part, with how
 * much is missing. Parts with nothing missing don't show; nothing changes until you tap Restore.
 */
@Composable
fun RestoreDialog(
    plan: RestorePlan,
    onConfirm: (RestoreChoice) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var lists by rememberSaveable { mutableStateOf(true) }
    var history by rememberSaveable { mutableStateOf(true) }
    var ratings by rememberSaveable { mutableStateOf(true) }
    var aniList by rememberSaveable { mutableStateOf(true) }
    var settings by rememberSaveable { mutableStateOf(true) }
    val historyCount = plan.movies.orEmpty().size + plan.episodeCount
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(stringResource(R.string.restore_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                plan.exportedAt?.let { at -> Text(stringResource(R.string.restore_from, formatDate(at))) }
                if (plan.isEmpty) Text(stringResource(R.string.restore_nothing))
                if (plan.lists.isNotEmpty()) {
                    Choice(pluralStringResource(R.plurals.restore_lists, plan.lists.size, plan.lists.size), lists) {
                        lists =
                            it
                    }
                }
                if (historyCount > 0) {
                    val movies =
                        pluralStringResource(
                            R.plurals.restore_movies,
                            plan.movies.orEmpty().size,
                            plan.movies.orEmpty().size,
                        )
                    val episodes =
                        pluralStringResource(R.plurals.restore_episodes, plan.episodeCount, plan.episodeCount)
                    Choice(stringResource(R.string.restore_history, movies, episodes), history) { history = it }
                }
                if (plan.ratingCount > 0) {
                    Choice(
                        pluralStringResource(R.plurals.restore_ratings, plan.ratingCount, plan.ratingCount),
                        ratings,
                    ) {
                        ratings =
                            it
                    }
                }
                val ani = plan.aniList.orEmpty().size
                if (ani > 0) Choice(pluralStringResource(R.plurals.restore_anilist, ani, ani), aniList) { aniList = it }
                if (plan.settings != null) Choice(stringResource(R.string.restore_settings), settings) { settings = it }
                if (plan.traktNeedsSignIn) Note(stringResource(R.string.restore_needs_trakt))
                if (plan.aniListNeedsSignIn) Note(stringResource(R.string.restore_needs_anilist))
                if (!plan.isEmpty) Note(stringResource(R.string.restore_only_missing))
            }
        },
        confirmButton = {
            if (plan.isEmpty) {
                TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.action_ok))
                }
            } else {
                TextButton(
                    onClick = { onConfirm(RestoreChoice(lists, history, ratings, aniList, settings)) },
                    enabled = lists || history || ratings || aniList || settings,
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(R.string.restore_action)) }
            }
        },
        dismissButton = if (plan.isEmpty) {
            null
        } else {
            {
                TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
    )
}

@Composable
private fun Choice(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun formatDate(iso: String): String {
    val locale = currentLocale()
    return runCatching {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
            .format(Instant.parse(iso).atZone(ZoneId.systemDefault()))
    }.getOrDefault(iso)
}

/** The snackbar after a restore: what came back. */
internal fun restoredMessage(resources: Resources, r: RestoreResult): String {
    val parts = buildList {
        if (r.lists > 0) add(resources.getQuantityString(R.plurals.restore_lists, r.lists, r.lists))
        if (r.movies > 0) add(resources.getQuantityString(R.plurals.restore_movies, r.movies, r.movies))
        if (r.episodes > 0) add(resources.getQuantityString(R.plurals.restore_episodes, r.episodes, r.episodes))
        if (r.ratings > 0) add(resources.getQuantityString(R.plurals.restore_ratings, r.ratings, r.ratings))
        if (r.aniList > 0) add(resources.getQuantityString(R.plurals.restore_anilist, r.aniList, r.aniList))
        if (r.settings) add(resources.getString(R.string.restore_settings))
    }
    return if (parts.isEmpty()) {
        resources.getString(R.string.restore_nothing)
    } else {
        resources.getString(R.string.restore_done, parts.joinToString(", "))
    }
}
