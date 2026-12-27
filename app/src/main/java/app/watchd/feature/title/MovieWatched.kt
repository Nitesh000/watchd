package app.watchd.feature.title

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.watchd.R
import app.watchd.core.designsystem.component.DetailToggle
import app.watchd.core.designsystem.icon.Symbols

/**
 * A movie's Watched button: filled once you've watched it. Tapping it then asks whether you
 * watched it again (another play) or marked it by mistake (off your history).
 */
@Composable
internal fun MovieWatchedButton(
    action: WatchedAction,
    busy: Boolean,
    title: String,
    shapes: ToggleButtonShapes,
    modifier: Modifier = Modifier,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    DetailToggle(
        label = stringResource(R.string.title_watched),
        icon = Symbols.Check,
        checkedIcon = Symbols.TaskAlt,
        checked = action.watched,
        onClick = { if (action.watched) asking = true else action.onMark() },
        enabled = !busy,
        shapes = shapes,
        modifier = modifier,
    )
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            icon = { Icon(Symbols.TaskAlt, contentDescription = null) },
            title = { Text(stringResource(R.string.title_movie_watched_title)) },
            text = { Text(stringResource(R.string.title_movie_watched_body, title)) },
            confirmButton = {
                Button(shapes = ButtonDefaults.shapes(), onClick = {
                    asking = false
                    action.onMark()
                }) { Text(stringResource(R.string.title_watched_again)) }
            },
            dismissButton = {
                TextButton(
                    shapes = ButtonDefaults.shapes(),
                    onClick = {
                        asking = false
                        action.onUnmark()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.title_mark_unwatched)) }
            },
        )
    }
}

/** Asks before taking a whole show off your history. */
@Composable
internal fun UnmarkDialog(title: String, body: String, onUnmark: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Symbols.History, contentDescription = null) },
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            Button(
                shapes = ButtonDefaults.shapes(),
                onClick = onUnmark,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) { Text(stringResource(R.string.title_mark_unwatched)) }
        },
        dismissButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
