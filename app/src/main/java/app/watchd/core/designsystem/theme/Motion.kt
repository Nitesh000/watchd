package app.watchd.core.designsystem.theme

import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.staticCompositionLocalOf

/** How lively the app's motion is: the bounce of springs and how far pressed buttons squeeze. */
enum class MotionLevel {
    /** No overshoot and no press squeeze: things just move into place. */
    Off,

    /** Calm springs and a small squeeze. */
    Subtle,

    /** Material 3 Expressive at full strength: bouncy springs and a big squeeze. */
    Bouncy,
}

val LocalMotionLevel = staticCompositionLocalOf { MotionLevel.Subtle }

internal fun MotionLevel.scheme(): MotionScheme = when (this) {
    MotionLevel.Bouncy -> MotionScheme.expressive()
    MotionLevel.Subtle, MotionLevel.Off -> MotionScheme.standard()
}

/** How much a pressed button in a group widens (its neighbours give up the same space). */
val MotionLevel.pressExpansion: Float
    get() = when (this) {
        MotionLevel.Bouncy -> ButtonGroupDefaults.ExpandedRatio
        MotionLevel.Subtle -> SUBTLE_EXPANSION
        MotionLevel.Off -> 0f
    }

private const val SUBTLE_EXPANSION = 0.05f
