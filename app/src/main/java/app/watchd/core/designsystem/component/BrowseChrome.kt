package app.watchd.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.icon.Symbols

/**
 * The top of a browse screen. With a search field it's one compact row, like the Search screen:
 * a pill search field with back inside it and the filter button (with the number of filters set)
 * at its end. Without one it's back, title and the filter button. Either way the whole header
 * collapses with [scrollBehavior] (use [rememberHeaderScrollBehavior]): it slides away as you
 * scroll down and comes back on the first scroll up, the same on every screen.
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
    /** False inside a [PinnedHeader]. */
    scrim: Boolean = true,
    /** Content under the title that collapses with it, such as a day strip. */
    below: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    CollapsingHeader(scrollBehavior, modifier, scrim = scrim) {
        Column {
            if (search != null && onSearchChange != null) {
                SearchHeader(
                    title, onBack, filterCount, onOpenFilters, search, onSearchChange, searchHint, focusSearch, actions,
                )
            } else {
                TitleHeader(title, onBack, filterCount, onOpenFilters, actions)
            }
            below?.invoke()
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun SearchHeader(
    title: String,
    onBack: () -> Unit,
    filterCount: Int,
    onOpenFilters: (() -> Unit)?,
    search: String,
    onSearchChange: (String) -> Unit,
    searchHint: String,
    focusSearch: Boolean,
    actions: @Composable RowScope.() -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(focusSearch) { if (focusSearch) focus.requestFocus() }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            // The screen's name for accessibility services; the hint says it on screen.
            .semantics { paneTitle = title },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WatchdSearchField(
            query = search,
            onQueryChange = onSearchChange,
            placeholder = searchHint,
            leading = {
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = onBack) {
                    Icon(Symbols.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
            },
            actions = {
                if (onOpenFilters != null) SearchFilterButton(filterCount, onOpenFilters)
            },
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
        actions()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TitleHeader(
    title: String,
    onBack: () -> Unit,
    filterCount: Int,
    onOpenFilters: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
) {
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
}
