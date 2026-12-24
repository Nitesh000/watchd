package app.watchd.feature.anime

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
import kotlin.math.roundToInt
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

    fun changeProgress(delta: Int) {
        val entry = _state.value.entry ?: return
        setProgress(entry.progress + delta)
    }

    /** Jumps straight to [value] episodes (or chapters); reaching the total completes the title. */
    fun setProgress(value: Int) = edit { e ->
        val progress = value.coerceIn(0, e.total ?: Int.MAX_VALUE)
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
                if (entry.id != null) {
                    CustomListsButton(
                        entry.customLists,
                        state.saving,
                        viewModel::toggleCustomList,
                        viewModel::addCustomList,
                    )
                }
                StatusDropdown(
                    entry = entry,
                    enabled = !state.saving,
                    onStatus = viewModel::setStatus,
                    onRemove = viewModel::remove,
                )
            }
            if (entry.id != null) {
                ProgressStepper(entry, state.saving, viewModel::changeProgress, viewModel::setProgress)
                ScoreStars(entry.score, state.saving, viewModel::setScore)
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
internal fun ProgressStepper(entry: ListEntry, saving: Boolean, onChange: (Int) -> Unit, onSet: (Int) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    if (picking) {
        ProgressDialog(entry, onDismiss = { picking = false }, onSet = {
            picking = false
            onSet(it)
        })
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        // Tap the count to jump to any episode at once.
        Column(
            // Pulled left by its own padding: the text stays in line with the card, and the rounded
            // press highlight has room so it never cuts into the first letters.
            Modifier.weight(1f).offset(x = -PROGRESS_INSET).clip(MaterialTheme.shapes.large)
                .clickable(enabled = !saving, onClickLabel = stringResource(R.string.list_set_progress)) {
                    picking = true
                }
                .padding(horizontal = PROGRESS_INSET, vertical = 4.dp),
        ) {
            Text(stringResource(R.string.list_progress), style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    progressLabel(entry, entry.progress),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                )
                Icon(
                    Symbols.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 8.dp).size(18.dp),
                )
            }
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

@Composable
private fun progressLabel(entry: ListEntry, progress: Int) = stringResource(
    if (entry.manga) R.string.library_progress_chapters else R.string.library_progress_episodes,
    progress,
    entry.total?.toString() ?: "?",
)

/** Set progress in one go: a slider across every episode (when the total is known) and a number field. */
@Composable
private fun ProgressDialog(entry: ListEntry, onDismiss: () -> Unit, onSet: (Int) -> Unit) {
    val total = entry.total
    var value by rememberSaveable { mutableIntStateOf(entry.progress) }
    var typed by rememberSaveable { mutableStateOf(entry.progress.toString()) }
    fun pick(next: Int) {
        value = next.coerceIn(0, total ?: Int.MAX_VALUE)
        typed = value.toString()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.list_set_progress)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    progressLabel(entry, value),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                )
                if (total != null && total > 0) {
                    Slider(
                        value = value.toFloat(),
                        onValueChange = { pick(it.roundToInt()) },
                        valueRange = 0f..total.toFloat(),
                        steps = (total - 1).coerceIn(0, MAX_SLIDER_STEPS),
                    )
                }
                OutlinedTextField(
                    value = typed,
                    onValueChange = { text ->
                        typed = text.filter(Char::isDigit).take(MAX_DIGITS)
                        typed.toIntOrNull()?.let { value = it.coerceIn(0, total ?: Int.MAX_VALUE) }
                    },
                    label = {
                        Text(
                            stringResource(
                                if (entry.manga) R.string.list_chapter_number else R.string.list_episode_number,
                            ),
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSet(value) }),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSet(value) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.list_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private const val MAX_SLIDER_STEPS = 2_000
private const val MAX_DIGITS = 5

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

/**
 * Your AniList custom lists, as a small button beside the status: a badge counts the lists this
 * title is on, and tapping opens a sheet to tick lists or start a new one.
 */
@Composable
private fun CustomListsButton(
    lists: Map<String, Boolean>,
    saving: Boolean,
    onToggle: (String) -> Unit,
    onAdd: (String) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val on = lists.count { it.value }
    if (open) CustomListsSheet(lists, saving, onToggle, onAdd, onDismiss = { open = false })
    BadgedBox(
        badge = { if (on > 0) Badge { Text("$on") } },
        modifier = Modifier.padding(end = 8.dp),
    ) {
        FilledTonalIconButton(
            onClick = { open = true },
            enabled = !saving,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                TagSymbols.PlaylistAdd,
                contentDescription = if (on == 0) {
                    stringResource(R.string.list_add_to_list)
                } else {
                    pluralStringResource(R.plurals.list_on_lists, on, on)
                },
            )
        }
    }
}

@Composable
private fun CustomListsSheet(
    lists: Map<String, Boolean>,
    saving: Boolean,
    onToggle: (String) -> Unit,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    if (adding) {
        NewCustomListDialog(onDismiss = { adding = false }, onCreate = {
            adding = false
            onAdd(it)
        })
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.list_custom_lists),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            if (lists.isEmpty()) {
                Text(
                    stringResource(R.string.list_no_custom_lists),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
            lists.forEach { (name, checked) ->
                ListItem(
                    headlineContent = { Text(name) },
                    leadingContent = { Icon(TagSymbols.PlaylistAdd, contentDescription = null) },
                    trailingContent = {
                        Checkbox(checked = checked, onCheckedChange = { onToggle(name) }, enabled = !saving)
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable(enabled = !saving) { onToggle(name) },
                )
            }
            FilledTonalButton(
                onClick = { adding = true },
                enabled = !saving,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).fillMaxWidth(),
            ) {
                Icon(Symbols.Add, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.social_new_list))
            }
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

private val PROGRESS_INSET = 12.dp
