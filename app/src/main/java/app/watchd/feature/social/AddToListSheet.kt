package app.watchd.feature.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.watchd.R
import app.watchd.core.data.social.SocialRepository
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import app.watchd.core.data.social.UserList
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.model.MediaType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddToListState(
    val lists: List<UserList>? = null,
    val containing: Set<Long> = emptySet(),
    val busy: Set<Long> = emptySet(),
    val failed: Boolean = false,
)

/** Your Trakt lists, with which ones hold the title. */
@HiltViewModel
class AddToListViewModel @Inject constructor(private val social: SocialRepository) : ViewModel() {
    private val _state = MutableStateFlow(AddToListState())
    val state: StateFlow<AddToListState> = _state.asStateFlow()
    private var target: Pair<MediaType, Long>? = null

    fun bind(type: MediaType, tmdbId: Long) {
        if (target == type to tmdbId) return
        target = type to tmdbId
        _state.value = AddToListState()
        viewModelScope.launch {
            val me = SocialUser(SocialSource.Trakt, "me", "", null)
            val lists = runCatching { social.lists(me) }.getOrNull()
            val containing = runCatching { social.listsContaining(type, tmdbId) }.getOrDefault(emptySet())
            _state.update { it.copy(lists = lists.orEmpty(), containing = containing, failed = lists == null) }
        }
    }

    fun toggle(list: UserList) {
        val (type, id) = target ?: return
        val add = list.id !in _state.value.containing
        _state.update { it.copy(busy = it.busy + list.id) }
        viewModelScope.launch {
            val ok = runCatching { social.setInList(list.id, type, id, add) }.isSuccess
            _state.update { state ->
                state.copy(
                    busy = state.busy - list.id,
                    failed = !ok,
                    containing = if (!ok) {
                        state.containing
                    } else if (add) {
                        state.containing + list.id
                    } else {
                        state.containing -
                            list.id
                    },
                    lists = state.lists?.map {
                        if (ok && it.id == list.id) it.copy(itemCount = it.itemCount + if (add) 1 else -1) else it
                    },
                )
            }
        }
    }

    fun create(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val list = runCatching { social.createList(name.trim(), private = false) }.getOrNull()
            if (list == null) {
                _state.update { it.copy(failed = true) }
                return@launch
            }
            _state.update { it.copy(lists = it.lists.orEmpty() + list) }
            toggle(list)
        }
    }
}

/** Tick the Trakt lists a title belongs on, or start a new one. */
@Composable
fun AddToListSheet(
    type: MediaType,
    tmdbId: Long,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AddToListViewModel = hiltViewModel(),
) {
    LaunchedEffect(type, tmdbId) { viewModel.bind(type, tmdbId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.social_add_to_list), style = MaterialTheme.typography.titleLarge)
            NewListField(onCreate = viewModel::create)
            if (state.failed) {
                Text(
                    stringResource(R.string.social_list_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            val lists = state.lists
            if (lists == null) {
                repeat(3) { SkeletonBox(Modifier.fillMaxWidth().height(56.dp), shape = MaterialTheme.shapes.large) }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(bottom = 16.dp),
                ) {
                    if (lists.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                stringResource(R.string.social_add_list_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    }
                    items(lists, key = { it.id }) { list ->
                        ListChoice(list, list.id in state.containing, enabled = list.id !in state.busy) {
                            viewModel.toggle(list)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewListField(onCreate: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = { Text(stringResource(R.string.social_new_list)) },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.weight(1f),
        )
        FilledTonalButton(
            onClick = {
                onCreate(name)
                name = ""
            },
            enabled = name.isNotBlank(),
            shapes = ButtonDefaults.shapes(),
        ) { Text(stringResource(R.string.social_create)) }
    }
}

@Composable
private fun ListChoice(list: UserList, checked: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    Surface(onClick = onToggle, enabled = enabled, shape = MaterialTheme.shapes.large, color = Color.Transparent) {
        ListItem(
            headlineContent = { Text(list.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            supportingContent = {
                Text(pluralStringResource(R.plurals.social_list_items, list.itemCount, list.itemCount))
            },
            trailingContent = { Checkbox(checked = checked, onCheckedChange = { onToggle() }, enabled = enabled) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}
