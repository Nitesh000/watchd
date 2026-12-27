package app.watchd.feature.crash

import android.content.Intent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.watchd.R
import app.watchd.core.crash.CrashLog
import app.watchd.core.designsystem.icon.Symbols

/**
 * After a crash, the next start asks once whether to share what went wrong. Share opens the
 * system share sheet with the report as text, so you pick where it goes; either answer clears it.
 */
@Composable
fun CrashPrompt(enabled: Boolean) {
    val context = LocalContext.current
    var report by remember { mutableStateOf(CrashLog.last(context)) }
    val text = report ?: return
    if (!enabled) {
        CrashLog.clear(context)
        report = null
        return
    }
    val subject = stringResource(R.string.crash_share_subject)
    val chooser = stringResource(R.string.crash_share)
    val done = {
        CrashLog.clear(context)
        report = null
    }
    AlertDialog(
        onDismissRequest = done,
        icon = { Icon(Symbols.BugReport, contentDescription = null) },
        title = { Text(stringResource(R.string.crash_title)) },
        text = { Text(stringResource(R.string.crash_body)) },
        confirmButton = {
            TextButton(
                onClick = {
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, subject)
                        .putExtra(Intent.EXTRA_TEXT, text)
                    context.startActivity(Intent.createChooser(send, chooser).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    done()
                },
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(R.string.crash_share)) }
        },
        dismissButton = {
            TextButton(onClick = done, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.expired_not_now))
            }
        },
    )
}
