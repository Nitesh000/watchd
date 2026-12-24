package app.watchd.feature.discussion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.icon.Symbols

/** What a new thread is filed under on AniList's forum. */
enum class ThreadKind(val categoryId: Int) {
    /** AniList's Anime or Manga category, by the title's type. */
    General(0),
    ReleaseDiscussion(RELEASE_DISCUSSION),
    Recommendations(RECOMMENDATIONS),
}

/** AniList forum category ids (from its threads' categories). */
internal const val CATEGORY_ANIME = 1
internal const val CATEGORY_MANGA = 2
private const val RELEASE_DISCUSSION = 5
private const val RECOMMENDATIONS = 15

/** AniList refuses short threads: a title of 6 characters and a body of 10 at least. */
private const val MIN_TITLE = 6
private const val MIN_BODY = 10
private const val BODY_MIN_HEIGHT = 160

/** Start an AniList forum thread about this title: a title, the post and what kind of thread. */
@Composable
internal fun NewThreadSheet(
    mediaTitle: String,
    posting: Boolean,
    failed: Boolean,
    onPost: (title: String, body: String, kind: ThreadKind) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(ThreadKind.General) }
    val ready = title.trim().length >= MIN_TITLE && body.trim().length >= MIN_BODY && !posting
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.discussion_new_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (mediaTitle.isNotBlank()) {
                Text(
                    stringResource(R.string.discussion_new_about, mediaTitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val kinds = ThreadKind.entries
            PillToggle(
                options = kinds.map { stringResource(it.label()) },
                selectedIndex = kinds.indexOf(kind),
                onSelect = { kind = kinds[it] },
                fill = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.discussion_new_title_hint)) },
                supportingText = { Text(stringResource(R.string.discussion_new_title_help)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text(stringResource(R.string.discussion_new_body_hint)) },
                supportingText = { Text(stringResource(R.string.discussion_new_body_help)) },
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().heightIn(min = BODY_MIN_HEIGHT.dp),
            )
            if (failed) {
                Text(
                    stringResource(R.string.discussion_new_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = { onPost(title.trim(), body.trim(), kind) },
                enabled = ready,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Symbols.Send, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(stringResource(if (posting) R.string.discussion_new_posting else R.string.discussion_new_post))
            }
        }
    }
}

private fun ThreadKind.label(): Int = when (this) {
    ThreadKind.General -> R.string.discussion_kind_general
    ThreadKind.ReleaseDiscussion -> R.string.discussion_kind_release
    ThreadKind.Recommendations -> R.string.discussion_kind_recommendations
}
