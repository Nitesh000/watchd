package app.watchd.feature.comments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.comments.Comment
import app.watchd.core.data.comments.MIN_COMMENT_WORDS
import app.watchd.core.data.comments.wordCount

/** Bottom sheet for writing a comment or a reply. Trakt needs at least five words. */
@Composable
fun CommentComposer(
    replyTo: Comment?,
    posting: Boolean,
    onPost: (text: String, spoiler: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    var spoiler by rememberSaveable { mutableStateOf(false) }
    val words = wordCount(text)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding().imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (replyTo == null) {
                    stringResource(R.string.comments_write)
                } else {
                    stringResource(R.string.comments_reply_to, replyTo.displayName ?: replyTo.username)
                },
                style = MaterialTheme.typography.titleLarge,
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(stringResource(R.string.comments_placeholder)) },
                supportingText = {
                    if (words <
                        MIN_COMMENT_WORDS
                    ) {
                        Text(
                            pluralStringResource(R.plurals.comments_min_words, MIN_COMMENT_WORDS, MIN_COMMENT_WORDS),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.comments_contains_spoilers),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        stringResource(R.string.comments_spoiler_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = spoiler, onCheckedChange = { spoiler = it })
            }
            Button(
                shapes = ButtonDefaults.shapes(),
                onClick = { onPost(text.trim(), spoiler) },
                enabled = words >= MIN_COMMENT_WORDS && !posting,
                modifier = Modifier.align(Alignment.End),
            ) { Text(stringResource(R.string.comments_post)) }
            Spacer(Modifier.padding(8.dp))
        }
    }
}
