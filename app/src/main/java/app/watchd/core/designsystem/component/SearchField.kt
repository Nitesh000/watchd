package app.watchd.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.icon.Symbols

/**
 * The app's one search field, built on Material 3's search bar input: a filled pill in the
 * theme's container colour (no outline), with the leading control (back or a search glyph) and
 * actions inside it. Focus deepens the fill and tints the leading icon with the theme's primary
 * colour; the clear button pops in once there's text. Every search box in the app uses it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchdSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (String) -> Unit = {},
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val focusManager = LocalFocusManager.current
    val container by animateColorAsState(
        if (focused) colors.surfaceContainerHighest else colors.surfaceContainerHigh,
        spring(stiffness = Spring.StiffnessMediumLow),
        label = "searchContainer",
    )
    val leadingTint by animateColorAsState(
        if (focused) colors.primary else colors.onSurfaceVariant,
        label = "searchLeading",
    )
    Surface(shape = CircleShape, color = container, modifier = modifier.height(SearchBarDefaults.InputFieldHeight)) {
        SearchBarDefaults.InputField(
            query = query,
            onQueryChange = onQueryChange,
            onSearch = {
                focusManager.clearFocus()
                onSearch(it)
            },
            expanded = false,
            onExpandedChange = {},
            placeholder = {
                // One line, cut with an ellipsis: a long hint never wraps the field.
                Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            leadingIcon = {
                CompositionLocalProvider(LocalContentColor provides leadingTint) {
                    leading?.invoke() ?: Icon(Symbols.Search, contentDescription = null)
                }
            },
            trailingIcon = {
                Row(Modifier.padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    AnimatedVisibility(
                        visible = query.isNotEmpty(),
                        enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                        exit = fadeOut() + scaleOut(),
                    ) {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onQueryChange("") }) {
                            Icon(Symbols.Close, contentDescription = stringResource(R.string.search_clear))
                        }
                    }
                    actions()
                }
            },
            colors = SearchBarDefaults.inputFieldColors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
            ),
            interactionSource = interaction,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The filter button that sits in a search field, with the number of filters set. */
@Composable
fun SearchFilterButton(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(shapes = IconButtonDefaults.shapes(), onClick = onClick, modifier = modifier) {
        BadgedBox(badge = { if (count > 0) Badge { Text(count.toString()) } }) {
            Icon(Symbols.Tune, contentDescription = stringResource(R.string.browse_filters))
        }
    }
}
