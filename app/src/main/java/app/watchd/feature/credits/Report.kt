package app.watchd.feature.credits

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.common.Links
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.feature.title.openUrl

/** What a report is about: [title] names it, [fixUrl] is its page on [source] (TMDB or AniList). */
data class ReportSubject(val title: String, @param:StringRes val source: Int, val fixUrl: String)

/** "Wrong info?", which offers to fix the details at their source or report an app problem. */
@Composable
fun WrongInfoButton(subject: ReportSubject, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = true }, shapes = ButtonDefaults.shapes(), modifier = modifier) {
        Text(stringResource(R.string.report_wrong_info))
    }
    if (open) ReportSheet(subject, onDismiss = { open = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportSheet(subject: ReportSubject, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val source = stringResource(subject.source)
    val colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.report_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Text(
                stringResource(R.string.report_body, source),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 8.dp),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.report_fix_on, source)) },
                supportingContent = { Text(stringResource(R.string.report_fix_on_body, source)) },
                leadingContent = { Icon(Symbols.OpenInNew, null) },
                colors = colors,
                modifier = Modifier.clickable {
                    openUrl(context, subject.fixUrl)
                    onDismiss()
                },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.report_app)) },
                supportingContent = { Text(stringResource(R.string.report_app_body, source)) },
                leadingContent = { Icon(Symbols.BugReport, null) },
                colors = colors,
                modifier = Modifier.clickable {
                    openUrl(context, issueUrl(subject))
                    onDismiss()
                },
            )
        }
    }
}

/** A new GitHub issue, filled in with what and where. */
internal fun issueUrl(subject: ReportSubject): String {
    val body = listOf("Page: ${subject.fixUrl}", "", "What's wrong:", "").joinToString(separator = "\n")
    return Links.ISSUES + "/new?title=" + Uri.encode("Wrong info: ${subject.title}") + "&body=" + Uri.encode(body)
}

/** A movie's or show's crew and companies, editable on TMDB. */
fun tmdbTitleEditUrl(tmdbId: Long, movie: Boolean): String =
    "https://www.themoviedb.org/${if (movie) "movie" else "tv"}/$tmdbId/edit?active_nav_item=crew"

/** An anime's staff and studios, editable on AniList. */
fun aniListEditUrl(id: Long): String = "https://anilist.co/edit/anime/$id"
