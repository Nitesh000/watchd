package app.watchd.core.designsystem.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ripple
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * A click that still lands while the list it sits in is settling. A scrolling list uses the first
 * tap only to stop itself, so a plain click on a carousel that looks still but is easing into
 * place does nothing and needs a second tap. This watches the touch before the list does: a press
 * that lifts without moving past the touch slop is a tap, whatever the list was doing. A drag
 * still swipes the list. [interaction] drives the ripple; the accessibility click is kept.
 */
fun Modifier.tapThroughScroll(interaction: MutableInteractionSource, onClick: () -> Unit): Modifier = this
    .semantics {
        role = Role.Button
        onClick {
            onClick()
            true
        }
    }
    .indication(interaction, ripple())
    .pointerInput(onClick) {
        coroutineScope {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val press = PressInteraction.Press(down.position)
                launch { interaction.emit(press) }
                val tapped = awaitTap(down)
                launch {
                    interaction.emit(if (tapped) PressInteraction.Release(press) else PressInteraction.Cancel(press))
                }
                if (tapped) onClick()
            }
        }
    }

/** True when [down] lifts inside the element without moving past the touch slop. */
private suspend fun AwaitPointerEventScope.awaitTap(down: PointerInputChange): Boolean {
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
        val moved = change == null || (change.position - down.position).getDistance() > viewConfiguration.touchSlop
        if (moved) return false
        if (!change.pressed) {
            return change.position.x in 0f..size.width.toFloat() && change.position.y in 0f..size.height.toFloat()
        }
    }
}
