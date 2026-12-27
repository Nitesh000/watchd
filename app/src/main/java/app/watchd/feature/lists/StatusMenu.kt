package app.watchd.feature.lists

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.designsystem.component.DetailToggle
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols

@Composable
fun WatchStatus.label(): String = stringResource(labelRes())

@StringRes
fun WatchStatus.labelRes(): Int = when (this) {
    WatchStatus.Planning -> R.string.list_planning
    WatchStatus.Watching -> R.string.list_watching
    WatchStatus.Completed -> R.string.list_completed
    WatchStatus.Paused -> R.string.list_paused
    WatchStatus.Dropped -> R.string.list_dropped
}

fun WatchStatus.icon(): ImageVector = when (this) {
    WatchStatus.Planning -> Symbols.BookmarkAdd
    WatchStatus.Watching -> Symbols.PlayArrow
    WatchStatus.Completed -> Symbols.TaskAlt
    WatchStatus.Paused -> TagSymbols.Pause
    WatchStatus.Dropped -> Symbols.Close
}

/**
 * The list button on a movie or show page: shows where the title is ("Add to list" when it's on
 * none) and opens the five lists, plus Remove.
 */
@Composable
fun StatusToggle(
    status: WatchStatus?,
    enabled: Boolean,
    onSelect: (WatchStatus) -> Unit,
    onRemove: () -> Unit,
    shapes: ToggleButtonShapes,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        DetailToggle(
            label = status?.label() ?: stringResource(R.string.list_add),
            icon = status?.icon() ?: Symbols.BookmarkAdd,
            checked = status != null,
            onClick = { open = true },
            enabled = enabled,
            shapes = shapes,
        )
        StatusMenu(open, status, onDismiss = { open = false }, onSelect = onSelect, onRemove = onRemove)
    }
}

/** The five lists as a menu, the current one ticked; Remove shows once the title is on a list. */
@Composable
fun StatusMenu(
    open: Boolean,
    status: WatchStatus?,
    onDismiss: () -> Unit,
    onSelect: (WatchStatus) -> Unit,
    onRemove: () -> Unit,
) {
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        WatchStatus.entries.forEach { option ->
            val selected = option == status
            DropdownMenuItem(
                text = {
                    Text(
                        option.label(),
                        fontWeight = if (selected) FontWeight.Bold else null,
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Unspecified,
                    )
                },
                leadingIcon = {
                    Icon(
                        option.icon(),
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
                    onDismiss()
                    if (!selected) onSelect(option)
                },
            )
        }
        if (status != null) {
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            DropdownMenuItem(
                text = { Text(stringResource(R.string.list_remove), color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(TagSymbols.Delete, null, tint = MaterialTheme.colorScheme.error) },
                onClick = {
                    onDismiss()
                    onRemove()
                },
            )
        }
    }
}
