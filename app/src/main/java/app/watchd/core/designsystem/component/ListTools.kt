package app.watchd.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.WorksSort

/**
 * Search and sort for a list of titles, folded away into two small icons: search opens a field
 * under the list's heading ([ListSearchField]), sort opens a menu. A dot on sort marks an order
 * other than [defaultSort].
 */
@Composable
fun ListToolButtons(
    searchOpen: Boolean,
    onToggleSearch: () -> Unit,
    sort: WorksSort,
    sorts: List<WorksSort>,
    onSort: (WorksSort) -> Unit,
    modifier: Modifier = Modifier,
    defaultSort: WorksSort = sorts.first(),
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(shapes = IconButtonDefaults.shapes(), onClick = onToggleSearch) {
            Icon(
                if (searchOpen) Symbols.Close else Symbols.Search,
                contentDescription = stringResource(
                    if (searchOpen) R.string.list_search_close else R.string.list_search,
                ),
            )
        }
        var open by rememberSaveable { mutableStateOf(false) }
        Box {
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { open = true }) {
                BadgedBox(badge = { if (sort != defaultSort) Badge() }) {
                    Icon(Symbols.Sort, contentDescription = stringResource(R.string.list_sort))
                }
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
                sorts.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringResource(option.label)) },
                        leadingIcon = { RadioButton(selected = option == sort, onClick = null) },
                        onClick = {
                            onSort(option)
                            open = false
                        },
                    )
                }
            }
        }
    }
}

/** The search field [ListToolButtons] opens; it takes focus when it appears. */
@Composable
fun ListSearchField(
    visible: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier,
    ) {
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        WatchdSearchField(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = hint,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).focusRequester(focus),
        )
    }
}

private val WorksSort.label: Int
    get() = when (this) {
        WorksSort.Newest -> R.string.works_sort_newest
        WorksSort.Oldest -> R.string.works_sort_oldest
        WorksSort.Popular -> R.string.works_sort_popular
        WorksSort.TopRated -> R.string.works_sort_top_rated
        WorksSort.Title -> R.string.works_sort_title
    }
