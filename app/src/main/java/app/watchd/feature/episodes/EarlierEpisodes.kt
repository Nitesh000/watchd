package app.watchd.feature.episodes

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.watchd.R
import app.watchd.core.common.episodeCode
import app.watchd.core.designsystem.icon.Symbols

/** Asked when an episode is ticked while aired episodes before it are still unwatched. */
data class EarlierPrompt(val target: Pair<Int, Int>, val earlier: List<Pair<Int, Int>>)

/** "Mark earlier episodes too?": everything up to here, or just this one. */
@Composable
internal fun EarlierEpisodesDialog(
    prompt: EarlierPrompt,
    onMarkAll: () -> Unit,
    onJustThis: () -> Unit,
    onDismiss: () -> Unit,
) {
    val count = prompt.earlier.size
    val (season, number) = prompt.earlier.first()
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Symbols.DoneAll, contentDescription = null) },
        title = { Text(stringResource(R.string.earlier_title)) },
        text = { Text(pluralStringResource(R.plurals.earlier_body, count, count, episodeCode(season, number))) },
        confirmButton = {
            Button(shapes = ButtonDefaults.shapes(), onClick = onMarkAll) {
                Text(pluralStringResource(R.plurals.earlier_mark_all, count + 1, count + 1))
            }
        },
        dismissButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = onJustThis) {
                Text(stringResource(R.string.earlier_just_this))
            }
        },
    )
}
