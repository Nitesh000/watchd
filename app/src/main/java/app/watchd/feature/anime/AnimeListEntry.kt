package app.watchd.feature.anime

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.R
import app.watchd.core.data.anime.AniListLibrary
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.ListEntry
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.watchlist.WatchlistRepository
import app.watchd.core.designsystem.component.StarRating
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.feature.library.label
import app.watchd.navigation.AnimeDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ListEntryUiState(
    val signedIn: Boolean = false,
    val entry: ListEntry? = null,
    val saving: Boolean = false,
    val error: String? = null,
)

/** The signed-in user's AniList entry for the anime on screen. */
@HiltViewModel
class AnimeListEntryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val library: AniListLibrary,
    private val planned: WatchlistRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<AnimeDetailRoute>()
    private val mediaId = route.aniListId
    private val _state = MutableStateFlow(ListEntryUiState(signedIn = library.signedIn))
    val state: StateFlow<ListEntryUiState> = _state.asStateFlow()

    init {
        reload()
    }

    /** Fetches your list entry again (also on a pull to refresh of the page). */
    fun reload() {
        if (!library.signedIn) return
        viewModelScope.launch {
            val entry = runCatching { library.entry(mediaId) }
            _state.update { it.copy(entry = entry.getOrNull() ?: it.entry, error = entry.exceptionOrNull()?.message) }
        }
    }

    fun setStatus(status: ListStatus) = edit { e -> library.save(e, status, e.progress, e.score) }

    fun changeProgress(delta: Int) = edit { e ->
        val progress = (e.progress + delta).coerceAtLeast(0)
        val finished = e.total != null && progress >= e.total
        val status = if (finished) ListStatus.Completed else e.status ?: ListStatus.Current
        library.save(e, status, progress, e.score)
    }

    fun setScore(score: Int) = edit { e -> library.save(e, e.status, e.progress, score) }

    fun remove() = edit { e -> library.delete(e) }

    fun toggleCustomList(name: String) = edit { e ->
        val on = e.customLists.filterValues { it }.keys
        library.setCustomLists(e, if (name in on) on - name else on + name)
    }

    fun addCustomList(name: String) = edit { e -> library.addCustomList(e, name) }

    private fun edit(block: suspend (ListEntry) -> ListEntry) {
        val entry = _state.value.entry ?: return
        if (_state.value.saving) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                val saved = block(entry)
                _state.update { it.copy(entry = saved, saving = false) }
                // Planning is the watchlist for anime and manga.
                if (saved.status != entry.status) planned.applyAniListStatus(saved, route.title, route.coverUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                _state.update { it.copy(saving = false, error = e.message) }
            }
        }
    }
}

/** Status chips, a progress stepper and a score slider. Hidden when signed out of AniList. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnimeListEntryCard(
    state: ListEntryUiState,
    viewModel: AnimeListEntryViewModel,
    modifier: Modifier = Modifier,
) {
    val entry = state.entry ?: return
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // One line: the title, and the list status as a dropdown on the right.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.list_your_entry),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                StatusDropdown(
                    entry = entry,
                    enabled = !state.saving,
                    onStatus = viewModel::setStatus,
                    onRemove = viewModel::remove,
                )
            }
            if (entry.id != null) {
                ProgressStepper(entry, state.saving, viewModel::changeProgress)
                ScoreStars(entry.score, state.saving, viewModel::setScore)
                CustomListChips(entry.customLists, state.saving, viewModel::toggleCustomList, viewModel::addCustomList)
            }
            state.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun StatusDropdown(
    entry: ListEntry,
    enabled: Boolean,
    onStatus: (ListStatus) -> Unit,
    onRemove: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val type = if (entry.manga) LibraryType.Manga else LibraryType.Anime
    val current = entry.status
    Box {
        val label = current?.label(type) ?: stringResource(R.string.list_add)
        val icon = current?.icon() ?: Symbols.Add
        val content: @Composable RowScope.() -> Unit = {
            Icon(icon, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, maxLines = 1)
            Icon(TagSymbols.ExpandMore, null, modifier = Modifier.size(18.dp))
        }
        if (current == null) {
            Button(shapes = ButtonDefaults.shapes(), onClick = { open = true }, enabled = enabled, content = content)
        } else {
            FilledTonalButton(
                shapes = ButtonDefaults.shapes(),
                onClick = { open = true },
                enabled = enabled,
                content = content,
            )
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            ListStatus.entries.forEach { status ->
                val selected = status == current
                DropdownMenuItem(
                    text = {
                        Text(
                            status.label(type),
                            fontWeight = if (selected) FontWeight.Bold else null,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Unspecified,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            status.icon(),
                            null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                        )
                    },
                    trailingIcon = if (selected) {
                        { Icon(Symbols.Check, null, tint = MaterialTheme.colorScheme.primary) }
                    } else {
                        null
                    },
                    onClick = {
                        open = false
                        if (!selected) onStatus(status)
                    },
                )
            }
            if (entry.id != null) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.list_remove), color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(TagSymbols.Delete, null, tint = MaterialTheme.colorScheme.error) },
                    onClick = {
                        open = false
                        onRemove()
                    },
                )
            }
        }
    }
}

internal fun ListStatus.icon(): ImageVector = when (this) {
    ListStatus.Current -> Symbols.PlayArrow
    ListStatus.Repeating -> TagSymbols.Replay
    ListStatus.Planning -> Symbols.BookmarkAdd
    ListStatus.Completed -> Symbols.TaskAlt
    ListStatus.Paused -> TagSymbols.Pause
    ListStatus.Dropped -> Symbols.Close
}

@Composable
private fun ProgressStepper(entry: ListEntry, saving: Boolean, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.list_progress), style = MaterialTheme.typography.labelLarge)
            Text(
                stringResource(
                    if (entry.manga) R.string.library_progress_chapters else R.string.library_progress_episodes,
                    entry.progress,
                    entry.total?.toString() ?: "?",
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
            )
        }
        FilledTonalIconButton(
            shapes = IconButtonDefaults.shapes(),
            onClick = { onChange(-1) },
            enabled =
            !saving && entry.progress > 0,
        ) {
            Icon(Symbols.Remove, contentDescription = stringResource(R.string.list_decrement))
        }
        FilledTonalIconButton(
            shapes = IconButtonDefaults.shapes(),
            onClick = { onChange(1) },
            enabled = !saving && (entry.total == null || entry.progress < entry.total),
        ) {
            Icon(Symbols.Add, contentDescription = stringResource(R.string.list_increment))
        }
    }
}

/** Your AniList score as five stars with halves: each half star is 10 points on AniList's 100 scale. */
@Composable
private fun ScoreStars(score: Int, saving: Boolean, onScore: (Int) -> Unit) {
    val stars = (score + POINTS_PER_HALF_STAR / 2) / POINTS_PER_HALF_STAR
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            if (score == 0) {
                stringResource(R.string.list_score_none)
            } else {
                stringResource(R.string.list_score) + " · " + stringResource(R.string.library_score, score)
            },
            style = MaterialTheme.typography.labelLarge,
        )
        StarRating(stars, onRate = { onScore(it * POINTS_PER_HALF_STAR) }, starSize = 32.dp, enabled = !saving)
    }
}

private const val POINTS_PER_HALF_STAR = 10

/** Your AniList custom lists as chips; tap to put this title on one, or start a new list. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomListChips(
    lists: Map<String, Boolean>,
    saving: Boolean,
    onToggle: (String) -> Unit,
    onAdd: (String) -> Unit,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    if (adding) {
        NewCustomListDialog(onDismiss = { adding = false }, onCreate = {
            adding = false
            onAdd(it)
        })
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.list_custom_lists),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            lists.forEach { (name, on) ->
                FilterChip(
                    selected = on,
                    onClick = { onToggle(name) },
                    enabled = !saving,
                    label = { Text(name) },
                    leadingIcon = if (on) {
                        {
                            Icon(
                                Symbols.Check,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                            )
                        }
                    } else {
                        null
                    },
                )
            }
            AssistChip(
                onClick = { adding = true },
                enabled = !saving,
                label = { Text(stringResource(R.string.social_new_list)) },
                leadingIcon = {
                    Icon(
                        TagSymbols.PlaylistAdd,
                        contentDescription = null,
                        modifier = Modifier.size(AssistChipDefaults.IconSize),
                    )
                },
            )
        }
    }
}

@Composable
private fun NewCustomListDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.social_new_list)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.social_list_name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name) }, enabled = name.isNotBlank(), shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.social_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
