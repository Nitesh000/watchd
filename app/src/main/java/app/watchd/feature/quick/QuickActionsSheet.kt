package app.watchd.feature.quick

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.ListEntry
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.component.WatchdSnackbarHost
import app.watchd.core.designsystem.component.groupedShape
import app.watchd.core.designsystem.component.show
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.model.MediaType
import app.watchd.feature.anime.icon
import app.watchd.feature.library.label
import app.watchd.feature.lists.icon
import app.watchd.feature.lists.label
import app.watchd.feature.social.AddToListSheet
import coil3.compose.AsyncImage

/**
 * Long-press shortcuts for every poster in [content]: provides [LocalQuickActions] and shows the
 * sheet, with its own snackbar for the result.
 */
@Composable
fun QuickActionsHost(
    onOpen: (QuickTarget) -> Unit,
    onShare: (QuickTarget) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: QuickActionsViewModel = hiltViewModel(),
    content: @Composable () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    var listTarget by remember { mutableStateOf<QuickTarget.Title?>(null) }
    val messages = QuickMessage.entries.associateWith { quickMessage(it) }
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is QuickEvent.Done -> {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    // Watchlist and watched changes finish the sheet; list status and +1 keep it open.
                    if (event.message !in setOf(QuickMessage.StatusSaved, QuickMessage.ProgressSaved)) viewModel.close()
                    snackbar.show(messages.getValue(event.message).format(event.title), SnackbarTone.Success)
                }
                is QuickEvent.Failed -> snackbar.show(event.message.orEmpty(), SnackbarTone.Error)
            }
        }
    }
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalQuickActions provides { target ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.open(target)
            },
            content = content,
        )
        WatchdSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
    state.target?.let { target ->
        QuickActionsSheet(
            state = state,
            target = target,
            onDismiss = viewModel::close,
            onOpen = {
                viewModel.close()
                onOpen(target)
            },
            onShare = {
                viewModel.close()
                onShare(target)
            },
            onAddToList = {
                listTarget = target as? QuickTarget.Title
                viewModel.close()
            },
            actions = QuickSheetActions(
                setListStatus = viewModel::setListStatus,
                markWatched = viewModel::markWatched,
                unmarkWatched = viewModel::unmarkWatched,
                setStatus = viewModel::setStatus,
                addOne = viewModel::addOne,
            ),
        )
    }
    listTarget?.let { AddToListSheet(it.type, it.tmdbId, onDismiss = { listTarget = null }) }
}

@Composable
private fun quickMessage(message: QuickMessage): String = stringResource(
    when (message) {
        QuickMessage.Listed -> R.string.quick_listed
        QuickMessage.RemovedFromLists -> R.string.quick_removed_lists
        QuickMessage.MarkedWatched -> R.string.quick_marked_watched
        QuickMessage.MarkedSeriesWatched -> R.string.quick_marked_series
        QuickMessage.MarkedUnwatched -> R.string.quick_marked_unwatched
        QuickMessage.StatusSaved -> R.string.quick_status_saved
        QuickMessage.ProgressSaved -> R.string.quick_progress_saved
    },
    "%1\$s",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("LongParameterList")
private fun QuickActionsSheet(
    state: QuickState,
    target: QuickTarget,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onAddToList: () -> Unit,
    actions: QuickSheetActions,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        QuickSheetContent(state, target, onOpen, onShare, onAddToList, actions, Modifier.navigationBarsPadding())
    }
}

/** What the sheet's buttons do; the host wires them to [QuickActionsViewModel]. */
class QuickSheetActions(
    val setListStatus: (WatchStatus) -> Unit = {},
    val markWatched: () -> Unit = {},
    val unmarkWatched: () -> Unit = {},
    val setStatus: (ListStatus) -> Unit = {},
    val addOne: () -> Unit = {},
)

@Composable
@Suppress("LongParameterList")
internal fun QuickSheetContent(
    state: QuickState,
    target: QuickTarget,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onAddToList: () -> Unit,
    actions: QuickSheetActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Header(target)
        when (target) {
            is QuickTarget.Title -> {
                ListStatusRow(state.listStatus, state.busy, actions.setListStatus)
                TitleActions(state, target, onOpen, onShare, onAddToList, actions)
            }
            is QuickTarget.Anime -> AnimeActions(state, onOpen, onShare, actions)
        }
    }
}

@Composable
private fun Header(target: QuickTarget) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.size(width = 56.dp, height = 84.dp),
        ) {
            AsyncImage(target.imageUrl, contentDescription = null, contentScale = ContentScale.Crop)
        }
        Column(Modifier.weight(1f)) {
            Text(
                target.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            target.subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private data class QuickAction(
    val icon: ImageVector,
    val label: String,
    val supporting: String? = null,
    val enabled: Boolean = true,
    val emphasised: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
@Suppress("LongParameterList")
private fun TitleActions(
    state: QuickState,
    target: QuickTarget.Title,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onAddToList: () -> Unit,
    actions: QuickSheetActions,
) {
    val signedIn = state.traktSignedIn
    val signInHint = if (signedIn) null else stringResource(R.string.quick_sign_in_trakt)
    // Marking a whole show watched is a big change: the first tap asks, the second does it.
    var confirmSeries by remember(target) { mutableStateOf(false) }
    val movie = target.type == MediaType.Movie
    val watched = state.watchedCount > 0
    val actions = listOfNotNull(
        QuickAction(
            icon = if (movie && watched) Symbols.History else Symbols.TaskAlt,
            label = stringResource(
                when {
                    movie && watched -> R.string.quick_watched_again
                    movie -> R.string.quick_mark_watched
                    confirmSeries -> R.string.quick_mark_series_confirm
                    else -> R.string.quick_mark_series
                },
            ),
            supporting = signInHint,
            enabled = signedIn && !state.busy,
            emphasised = confirmSeries,
            onClick = { if (movie || confirmSeries) actions.markWatched() else confirmSeries = true },
        ),
        // Watched already (by the local history): it can come off again, a second tap to be sure.
        unwatchAction(state, movie, signInHint, actions.unmarkWatched).takeIf { watched },
        QuickAction(
            icon = TagSymbols.PlaylistAdd,
            label = stringResource(R.string.quick_add_to_list),
            supporting = signInHint,
            enabled = signedIn,
            onClick = onAddToList,
        ),
        QuickAction(Symbols.Share, stringResource(R.string.quick_share), onClick = onShare),
        QuickAction(Symbols.ArrowForward, stringResource(R.string.quick_open), onClick = onOpen),
    )
    ActionGroup(actions, busy = state.busy)
}

/** "Mark as unwatched": the first tap asks, the second takes it off your history. */
@Composable
private fun unwatchAction(state: QuickState, movie: Boolean, hint: String?, onUnmark: () -> Unit): QuickAction {
    var confirm by remember(state.target) { mutableStateOf(false) }
    return QuickAction(
        icon = Symbols.Remove,
        label = stringResource(
            when {
                confirm -> R.string.quick_unmark_confirm
                movie -> R.string.quick_mark_unwatched
                else -> R.string.quick_mark_series_unwatched
            },
        ),
        supporting = hint,
        enabled = state.traktSignedIn && !state.busy,
        emphasised = confirm,
        onClick = { if (confirm) onUnmark() else confirm = true },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnimeActions(state: QuickState, onOpen: () -> Unit, onShare: () -> Unit, actions: QuickSheetActions) {
    when {
        !state.aniListSignedIn -> Text(
            stringResource(R.string.quick_sign_in_anilist),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        state.loadingEntry || state.entry == null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonBox(Modifier.fillMaxWidth().height(40.dp), MaterialTheme.shapes.extraLarge)
            SkeletonBox(Modifier.fillMaxWidth().height(64.dp), MaterialTheme.shapes.extraLarge)
        }
        else -> EntryControls(state.entry, state.busy, actions)
    }
    ActionGroup(
        listOf(
            QuickAction(Symbols.Share, stringResource(R.string.quick_share), onClick = onShare),
            QuickAction(Symbols.ArrowForward, stringResource(R.string.quick_open), onClick = onOpen),
        ),
        busy = false,
    )
}

/** Your lists for a movie or show, kept on the phone: tap one to move it there, tap it again to take it off. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ListStatusRow(status: WatchStatus?, busy: Boolean, onSelect: (WatchStatus) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WatchStatus.entries.forEach { option ->
            ToggleButton(checked = status == option, onCheckedChange = { if (!busy) onSelect(option) }) {
                Icon(option.icon(), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(option.label(), modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

private val QUICK_STATUSES = listOf(
    ListStatus.Current,
    ListStatus.Planning,
    ListStatus.Completed,
    ListStatus.Paused,
    ListStatus.Dropped,
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EntryControls(entry: ListEntry, busy: Boolean, actions: QuickSheetActions) {
    val type = if (entry.manga) LibraryType.Manga else LibraryType.Anime
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QUICK_STATUSES.forEach { status ->
                ToggleButton(
                    checked = entry.status == status,
                    onCheckedChange = { if (!busy && entry.status != status) actions.setStatus(status) },
                ) {
                    Icon(status.icon(), contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(status.label(type), modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
        val progress = entry.total?.let {
            stringResource(R.string.quick_progress_of, entry.progress, it)
        } ?: stringResource(R.string.quick_progress, entry.progress)
        ActionGroup(
            listOf(
                QuickAction(
                    icon = Symbols.Add,
                    label = stringResource(
                        if (entry.manga) R.string.quick_plus_chapter else R.string.quick_plus_episode,
                    ),
                    supporting = progress,
                    enabled = !busy && (entry.total == null || entry.progress < entry.total),
                    emphasised = true,
                    onClick = actions.addOne,
                ),
            ),
            busy = busy,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActionGroup(actions: List<QuickAction>, busy: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        actions.forEachIndexed { index, action ->
            ActionRow(action, groupedShape(index, actions.size), busy && action.emphasised)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActionRow(action: QuickAction, shape: Shape, loading: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = action.onClick,
        enabled = action.enabled,
        shape = shape,
        color = if (action.emphasised) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = if (action.emphasised) colors.onPrimaryContainer else colors.onSurface,
    ) {
        ListItem(
            headlineContent = { Text(action.label) },
            supportingContent = action.supporting?.let { { Text(it) } },
            leadingContent = {
                Surface(
                    shape = CircleShape,
                    color = if (action.emphasised) colors.primary else colors.secondaryContainer,
                    contentColor = if (action.emphasised) colors.onPrimary else colors.onSecondaryContainer,
                ) {
                    AnimatedContent(loading, label = "quickIcon") { spinning ->
                        if (spinning) {
                            LoadingIndicator(Modifier.padding(4.dp).size(32.dp))
                        } else {
                            Icon(action.icon, contentDescription = null, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            },
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent,
                headlineColor = if (action.enabled) Color.Unspecified else colors.onSurface.copy(alpha = DISABLED),
            ),
        )
    }
}

private const val DISABLED = 0.38f
