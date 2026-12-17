package app.watchd.feature.anime

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import app.watchd.core.designsystem.component.ChoiceChip
import app.watchd.core.designsystem.icon.Symbols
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
) : ViewModel() {
    private val mediaId = savedStateHandle.toRoute<AnimeDetailRoute>().aniListId
    private val _state = MutableStateFlow(ListEntryUiState(signedIn = library.signedIn))
    val state: StateFlow<ListEntryUiState> = _state.asStateFlow()

    init {
        if (library.signedIn) {
            viewModelScope.launch {
                val entry = runCatching { library.entry(mediaId) }
                _state.update { it.copy(entry = entry.getOrNull(), error = entry.exceptionOrNull()?.message) }
            }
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

    private fun edit(block: suspend (ListEntry) -> ListEntry) {
        val entry = _state.value.entry ?: return
        if (_state.value.saving) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                val saved = block(entry)
                _state.update { it.copy(entry = saved, saving = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                _state.update { it.copy(saving = false, error = e.message) }
            }
        }
    }
}

private const val SCORE_STEPS = 19
private const val MAX_SCORE = 100f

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.list_your_entry),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (entry.id != null) {
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = viewModel::remove, enabled = !state.saving) {
                        Text(stringResource(R.string.list_remove))
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ListStatus.entries.forEach { status ->
                    ChoiceChip(
                        label = status.label(LibraryType.Anime),
                        selected = entry.status == status,
                        onClick = { if (!state.saving) viewModel.setStatus(status) },
                    )
                }
            }
            if (entry.id != null) {
                ProgressStepper(entry, state.saving, viewModel::changeProgress)
                ScoreSlider(entry.score, state.saving, viewModel::setScore)
            }
            state.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun ProgressStepper(entry: ListEntry, saving: Boolean, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.list_progress), style = MaterialTheme.typography.labelLarge)
            Text(
                stringResource(R.string.library_progress_episodes, entry.progress, entry.total?.toString() ?: "?"),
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

@Composable
private fun ScoreSlider(score: Int, saving: Boolean, onScore: (Int) -> Unit) {
    // Local while dragging; saved once, on release.
    var value by remember(score) { mutableFloatStateOf(score.toFloat()) }
    Column {
        Text(
            if (value.toInt() == 0) {
                stringResource(R.string.list_score_none)
            } else {
                stringResource(R.string.list_score) + " · " + stringResource(R.string.library_score, value.toInt())
            },
            style = MaterialTheme.typography.labelLarge,
        )
        Slider(
            value = value,
            onValueChange = { value = it },
            onValueChangeFinished = { onScore(value.toInt()) },
            valueRange = 0f..MAX_SCORE,
            steps = SCORE_STEPS,
            enabled = !saving,
        )
    }
}
