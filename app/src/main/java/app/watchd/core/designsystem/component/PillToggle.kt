package app.watchd.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val SEGMENT_WIDTH = 72.dp
private val TOGGLE_HEIGHT = 36.dp

/**
 * A Material 3 Expressive connected button group: one option per button, the selected one filled.
 * Buttons squish when pressed and the selected one morphs into a full pill, all on the theme's
 * expressive springs. With [fill] the buttons share the row's width equally. With [icons] the
 * unselected options shrink to just their icon and the selected one grows to show its label too.
 */
@Composable
fun PillToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    segmentWidth: Dp = SEGMENT_WIDTH,
    fill: Boolean = false,
    icons: List<ImageVector>? = null,
) {
    val haptics = LocalHapticFeedback.current
    // A ButtonGroup, so a pressed button widens and squeezes its neighbours (Expressive). Options
    // that don't fit move into its overflow menu rather than being cut off.
    ButtonGroup(
        overflowIndicator = { menu -> ButtonGroupDefaults.OverflowIndicator(menu) },
        modifier = modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val select = {
                if (!selected) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelect(index)
                }
            }
            customItem(
                buttonGroupContent = {
                    val interaction = remember { MutableInteractionSource() }
                    ToggleButton(
                        checked = selected,
                        onCheckedChange = { select() },
                        shapes = connectedShapes(index, options.lastIndex),
                        colors = ToggleButtonDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        interactionSource = interaction,
                        modifier = Modifier
                            .then(
                                when {
                                    fill -> Modifier.weight(1f)
                                    icons != null ->
                                        Modifier.animateContentSize(MaterialTheme.motionScheme.fastSpatialSpec())
                                    else -> Modifier.widthIn(min = segmentWidth)
                                },
                            )
                            .animateWidth(interaction)
                            .heightIn(min = TOGGLE_HEIGHT)
                            .semantics { role = Role.Tab },
                    ) {
                        SegmentContent(label, icons?.getOrNull(index), selected)
                    }
                },
                menuContent = { menu ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        leadingIcon = icons?.getOrNull(index)?.let { icon ->
                            { Icon(icon, contentDescription = null) }
                        },
                        onClick = {
                            select()
                            menu.dismiss()
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun SegmentContent(label: String, icon: ImageVector?, selected: Boolean) {
    if (icon == null) {
        SegmentLabel(label)
    } else {
        // Only the selected segment spells itself out; the rest stay compact icons.
        Icon(
            icon,
            contentDescription = if (selected) null else label,
            modifier = Modifier.size(ToggleButtonDefaults.IconSize),
        )
        AnimatedVisibility(
            visible = selected,
            enter = expandHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) +
                fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
            exit = shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            SegmentLabel(label, Modifier.padding(start = ToggleButtonDefaults.IconSpacing))
        }
    }
}

@Composable
private fun SegmentLabel(label: String, modifier: Modifier = Modifier) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
private fun connectedShapes(index: Int, last: Int): ToggleButtonShapes = when (index) {
    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
    last -> ButtonGroupDefaults.connectedTrailingButtonShapes()
    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
}
