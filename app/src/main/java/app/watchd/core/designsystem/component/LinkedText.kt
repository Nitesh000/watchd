package app.watchd.core.designsystem.component

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.net.toUri
import app.watchd.R
import app.watchd.core.designsystem.icon.Symbols
import kotlinx.coroutines.launch

/**
 * Opens a link found in user-written text. Provided by [ExternalLinkHost]: links to titles the app
 * has pages for open in the app; anything else asks first, like Discord does.
 */
@Suppress("CompositionLocalAllowlist") // One app-wide handler, provided once at the root.
val LocalOpenLink = staticCompositionLocalOf<(String) -> Unit> { {} }

/**
 * Hosts the "Open this link?" dialog. [openInApp] gets first go at every link and returns true
 * when it opened an in-app page instead.
 */
@Composable
fun ExternalLinkHost(openInApp: (String) -> Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val trusted = remember { TrustedHosts(context) }
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val open: (String) -> Unit = remember(openInApp) {
        { url ->
            when {
                openInApp(url) -> Unit
                trusted.contains(hostOf(url)) -> launch(context, url)
                else -> pending = url
            }
        }
    }
    CompositionLocalProvider(LocalOpenLink provides open) { content() }
    pending?.let { url ->
        LinkDialog(
            url = url,
            onOpen = { trust ->
                if (trust) trusted.add(hostOf(url))
                pending = null
                launch(context, url)
            },
            onDismiss = { pending = null },
        )
    }
}

@Composable
private fun LinkDialog(url: String, onOpen: (trust: Boolean) -> Unit, onDismiss: () -> Unit) {
    val host = hostOf(url)
    var trust by remember { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Symbols.OpenInNew, contentDescription = null) },
        title = { Text(stringResource(R.string.link_leave_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.link_leave_body))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            host,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(value = trust, role = Role.Checkbox, onValueChange = { trust = it }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = trust, onCheckedChange = null)
                    Text(
                        stringResource(R.string.link_trust_host, host),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        },
        confirmButton = {
            Button(shapes = ButtonDefaults.shapes(), onClick = { onOpen(trust) }) {
                Text(stringResource(R.string.link_open))
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    shapes = ButtonDefaults.shapes(),
                    onClick = {
                        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(host, url))) }
                        onDismiss()
                    },
                ) {
                    Icon(Symbols.ContentCopy, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                    Text(stringResource(R.string.link_copy))
                }
                TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
        shape = MaterialTheme.shapes.extraLarge,
    )
}

/** Hosts the user said not to ask about again. */
private class TrustedHosts(context: Context) {
    private val prefs = context.getSharedPreferences("trusted_link_hosts", Context.MODE_PRIVATE)

    fun contains(host: String) = host in prefs.getStringSet(KEY, emptySet()).orEmpty()

    fun add(host: String) = prefs.edit { putStringSet(KEY, prefs.getStringSet(KEY, emptySet()).orEmpty() + host) }

    private companion object {
        const val KEY = "hosts"
    }
}

private fun launch(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

internal fun hostOf(url: String): String =
    url.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#')
        .substringAfter('@').removePrefix("www.").lowercase()

private val MARKDOWN_LINK = Regex("""\[([^\]\n]+)]\((https?://[^)\s]+)\)""")
private val BARE_URL = Regex("""https?://[^\s<>"')\]]+""")
private const val TRAILING_PUNCTUATION = ".,;:!?"

/** "@name" at the start or after a space or bracket; Trakt and AniList names are letters, digits, _ - and . */
private val MENTION = Regex("""(?<![\w@/.])@([A-Za-z0-9][A-Za-z0-9_.\-]{1,39})""")
private const val MENTION_TINT = 0.16f

/** A run of text: plain, or a link with the words to show. */
internal sealed interface TextPart {
    val text: String

    data class Plain(override val text: String) : TextPart

    data class Link(override val text: String, val url: String) : TextPart

    /** A reply's "@name": shown as a tag, tappable to open that person. */
    data class Mention(override val text: String, val name: String) : TextPart
}

/** Splits [text] into plain runs and links: `[words](url)` Markdown links and bare http(s) URLs. */
internal fun linkParts(text: String): List<TextPart> {
    val parts = mutableListOf<TextPart>()
    var cursor = 0
    val matches = (
        MARKDOWN_LINK.findAll(text).map { it.range to TextPart.Link(it.groupValues[1], it.groupValues[2]) } +
            BARE_URL.findAll(text).map { match ->
                val url = match.value.trimEnd { it in TRAILING_PUNCTUATION }
                match.range.first until match.range.first + url.length to TextPart.Link(url, url)
            }
        )
        .plus(
            MENTION.findAll(text).map { match ->
                val name = match.groupValues[1].trimEnd { it in TRAILING_PUNCTUATION }
                match.range.first..match.range.first + name.length to TextPart.Mention("@$name", name)
            },
        )
        .sortedBy { it.first.first }
    matches.forEach { (range, link) ->
        if (range.first < cursor) return@forEach // A URL inside a Markdown link.
        if (range.first > cursor) parts += TextPart.Plain(text.substring(cursor, range.first))
        parts += link
        cursor = range.last + 1
    }
    if (cursor < text.length) parts += TextPart.Plain(text.substring(cursor))
    return parts
}

/** Appends [text] with its links made tappable, in the theme's primary colour and underlined. */
fun AnnotatedString.Builder.appendLinked(
    text: String,
    linkColor: androidx.compose.ui.graphics.Color,
    onLink: (String) -> Unit,
    onMention: ((String) -> Unit)? = null,
) {
    val styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
    // Mentions read as a tag: bold, tinted, with a hair of room either side.
    val tag =
        SpanStyle(
            color = linkColor,
            fontWeight = FontWeight.SemiBold,
            background = linkColor.copy(alpha = MENTION_TINT),
        )
    linkParts(text).forEach { part ->
        when (part) {
            is TextPart.Plain -> append(part.text)
            is TextPart.Link -> withLink(LinkAnnotation.Clickable(part.url, styles) { onLink(part.url) }) {
                append(part.text)
            }
            is TextPart.Mention -> if (onMention != null) {
                withLink(LinkAnnotation.Clickable("@${part.name}", TextLinkStyles(tag)) { onMention(part.name) }) {
                    append("\u2009${part.text}\u2009")
                }
            } else {
                withStyle(tag) { append("\u2009${part.text}\u2009") }
            }
        }
    }
}

/** [text] with tappable links, opened through [LocalOpenLink]. */
@Composable
fun linkedText(text: String, onMention: ((String) -> Unit)? = null): AnnotatedString {
    val open = LocalOpenLink.current
    val color = MaterialTheme.colorScheme.primary
    val mention by rememberUpdatedState(onMention)
    val tappable = onMention != null
    return remember(text, open, color, tappable) {
        AnnotatedString.Builder().apply {
            appendLinked(text, color, open, mention?.let { { name: String -> mention?.invoke(name) } })
        }.toAnnotatedString()
    }
}
