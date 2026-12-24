package app.watchd.core.designsystem.haptics

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback

/** How strongly the app vibrates, picked in Settings → Appearance. */
enum class VibrationLevel { Off, Light, Normal, Strong }

/**
 * Every haptic in the app at the user's [VibrationLevel]: Normal is the system's own feedback,
 * Light and Strong play scaled effects, Off is silent. With [tapFeedback] every handled tap (a
 * button, chip, card or row) ticks too, unless the control just played its own haptic.
 */
@Composable
fun WatchdHaptics(
    level: VibrationLevel,
    tapFeedback: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val platform = LocalHapticFeedback.current
    val haptics = remember(level, platform) { ScaledHapticFeedback(platform, context.vibrator(), level) }
    CompositionLocalProvider(LocalHapticFeedback provides haptics) {
        Box(if (tapFeedback && level != VibrationLevel.Off) modifier.tapHaptics(haptics::tap) else modifier) {
            content()
        }
    }
}

class ScaledHapticFeedback(
    private val platform: HapticFeedback,
    private val vibrator: Vibrator?,
    private val level: VibrationLevel,
) : HapticFeedback {
    private var lastAt = 0L

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        lastAt = SystemClock.uptimeMillis()
        when (level) {
            VibrationLevel.Off -> Unit
            VibrationLevel.Normal -> platform.performHapticFeedback(hapticFeedbackType)
            VibrationLevel.Light, VibrationLevel.Strong -> play(weightOf(hapticFeedbackType))
        }
    }

    /** A plain tap on something clickable. Skipped right after another haptic, so nothing doubles up. */
    fun tap() {
        if (SystemClock.uptimeMillis() - lastAt < DEDUPE_MS) return
        performHapticFeedback(HapticFeedbackType.VirtualKey)
    }

    private fun play(weight: Weight) {
        val vibrator = vibrator?.takeIf { it.hasVibrator() } ?: return
        runCatching { vibrator.vibrate(effect(vibrator, weight)) }
    }

    private fun effect(vibrator: Vibrator, weight: Weight): VibrationEffect = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vibrator.supportsPrimitives() -> composed(weight)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> predefined(weight)
        else -> VibrationEffect.createOneShot(
            if (level == VibrationLevel.Light) LIGHT_MS else STRONG_MS,
            if (!vibrator.hasAmplitudeControl()) {
                VibrationEffect.DEFAULT_AMPLITUDE
            } else if (level == VibrationLevel.Light) {
                LIGHT_AMPLITUDE
            } else {
                MAX_AMPLITUDE
            },
        )
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun composed(weight: Weight): VibrationEffect {
        val light = level == VibrationLevel.Light
        val composition = VibrationEffect.startComposition()
        when (weight) {
            Weight.Tick -> composition.addPrimitive(
                if (light) VibrationEffect.Composition.PRIMITIVE_TICK else VibrationEffect.Composition.PRIMITIVE_CLICK,
                if (light) LIGHT_TICK else STRONG_TICK,
            )
            Weight.Click -> composition.addPrimitive(
                VibrationEffect.Composition.PRIMITIVE_CLICK,
                if (light) LIGHT_CLICK else 1f,
            )
            Weight.Heavy -> {
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, if (light) LIGHT_HEAVY else 1f)
                // Strong confirms land as a double knock.
                if (!light) {
                    composition.addPrimitive(
                        VibrationEffect.Composition.PRIMITIVE_CLICK,
                        STRONG_ECHO,
                        ECHO_DELAY_MS,
                    )
                }
            }
        }
        return composition.compose()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun predefined(weight: Weight): VibrationEffect = VibrationEffect.createPredefined(
        when {
            level == VibrationLevel.Light -> VibrationEffect.EFFECT_TICK
            weight == Weight.Tick -> VibrationEffect.EFFECT_CLICK
            else -> VibrationEffect.EFFECT_HEAVY_CLICK
        },
    )

    @RequiresApi(Build.VERSION_CODES.R)
    private fun Vibrator.supportsPrimitives() = areAllPrimitivesSupported(
        VibrationEffect.Composition.PRIMITIVE_TICK,
        VibrationEffect.Composition.PRIMITIVE_CLICK,
    )

    private enum class Weight { Tick, Click, Heavy }

    private fun weightOf(type: HapticFeedbackType): Weight = when (type) {
        HapticFeedbackType.Confirm, HapticFeedbackType.LongPress, HapticFeedbackType.Reject -> Weight.Heavy
        HapticFeedbackType.ToggleOn, HapticFeedbackType.ToggleOff, HapticFeedbackType.ContextClick,
        HapticFeedbackType.GestureThresholdActivate,
        -> Weight.Click
        else -> Weight.Tick
    }

    private companion object {
        const val DEDUPE_MS = 120L
        const val LIGHT_MS = 8L
        const val STRONG_MS = 24L
        const val LIGHT_AMPLITUDE = 48
        const val MAX_AMPLITUDE = 255
        const val LIGHT_TICK = 0.4f
        const val STRONG_TICK = 0.8f
        const val LIGHT_CLICK = 0.45f
        const val LIGHT_HEAVY = 0.6f
        const val STRONG_ECHO = 0.7f
        const val ECHO_DELAY_MS = 40
    }
}

private fun Context.vibrator(): Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    getSystemService(VibratorManager::class.java)?.defaultVibrator
} else {
    @Suppress("DEPRECATION")
    getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
}

/**
 * Calls [onTap] for every tap something on screen handled: a press and release within the touch
 * slop, released before a long press, whose release a clickable consumed. It only watches (the
 * Final pass, nothing consumed), so scrolling and gestures behave exactly as before.
 */
private fun Modifier.tapHaptics(onTap: () -> Unit): Modifier = pointerInput(onTap) {
    val slop = viewConfiguration.touchSlop
    val longPress = viewConfiguration.longPressTimeoutMillis
    awaitPointerEventScope {
        var downAt = 0L
        var downPosition = Offset.Zero
        var moved = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Final)
            val change = event.changes.firstOrNull() ?: continue
            when (event.type) {
                PointerEventType.Press -> {
                    downAt = change.uptimeMillis
                    downPosition = change.position
                    moved = false
                }
                PointerEventType.Move ->
                    if ((change.position - downPosition).getDistance() > slop) moved = true
                PointerEventType.Release ->
                    if (!moved && change.isConsumed && change.uptimeMillis - downAt < longPress) onTap()
                else -> Unit
            }
        }
    }
}
