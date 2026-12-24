package app.watchd.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.icon.Symbols

/**
 * The top of a browse screen: back, title and a filter button with the number of filters set,
 * plus an optional search field underneath. The whole header collapses with [scrollBehavior]
 * (use [rememberHeaderScrollBehavior]): it slides away as you scroll down and comes back on the
 * first scroll up, the same on every screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseTopBar(
    title: String,
    onBack: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    filterCount: Int = 0,
    onOpenFilters: (() -> Unit)? = null,
    search: String? = null,
    onSearchChange: ((String) -> Unit)? = null,
    searchHint: String = "",
    focusSearch: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    CollapsingHeader(scrollBehavior, modifier) {
        BrowseHeaderContent(
            title, onBack, filterCount, onOpenFilters, search, onSearchChange, searchHint, focusSearch, actions,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("LongParameterList")
private fun BrowseHeaderContent(
    title: String,
    onBack: () -> Unit,
    filterCount: Int,
    onOpenFilters: (() -> Unit)?,
    search: String?,
    onSearchChange: ((String) -> Unit)?,
    searchHint: String,
    focusSearch: Boolean,
    actions: @Composable RowScope.() -> Unit,
) {
    Column {
        TopAppBar(
            title = {
                Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            navigationIcon = {
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = onBack) {
                    Icon(
                        Symbols.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            },
            actions = {
                actions()
                if (onOpenFilters != null) {
                    GlassIconButton(
                        Symbols.Tune,
                        stringResource(R.string.browse_filters),
                        onClick = onOpenFilters,
                        badge = filterCount,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            },
            // The header's own backdrop handles the scrolled state (see CollapsingHeader).
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            // CollapsingHeader keeps the status bar inset.
            windowInsets = WindowInsets(0),
        )
        if (search != null && onSearchChange != null) {
            val focus = remember { FocusRequester() }
            val focusManager = LocalFocusManager.current
            LaunchedEffect(focusSearch) { if (focusSearch) focus.requestFocus() }
            TextField(
                value = search,
                onValueChange = onSearchChange,
                placeholder = { Text(searchHint) },
                leadingIcon = { Icon(Symbols.Search, contentDescription = null) },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onSearchChange("") }) {
                            Icon(Symbols.Close, contentDescription = stringResource(R.string.search_clear))
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = CircleShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .focusRequester(focus),
            )
        }
    }
}
