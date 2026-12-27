package app.watchd.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.watchd.core.designsystem.icon.NavGlyph
import app.watchd.core.designsystem.icon.NavGlyphParts
import app.watchd.core.designsystem.icon.parts
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A selected bottom-bar icon that animates its own parts when you pick its tab: the play triangle
 * slides into its circle, the TV drops in and its screen switches on, the tomoe swirl into place,
 * the profile's shoulders rise and its head bobs up. [animate] false (motion off, or the tab was
 * already selected when the bar appeared) draws it at rest.
 */
@Composable
fun NavGlyphIcon(
    glyph: NavGlyph,
    tint: Color,
    contentDescription: String,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    val parts = remember(glyph) { glyph.parts() }
    val main = remember { Animatable(if (animate) 0f else 1f) }
    val late = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!animate) return@LaunchedEffect
        launch { main.animateTo(1f, spring(dampingRatio = MAIN_DAMPING, stiffness = MAIN_STIFFNESS)) }
        launch {
            delay(LATE_DELAY_MS)
            late.animateTo(1f, spring(dampingRatio = LATE_DAMPING, stiffness = LATE_STIFFNESS))
        }
    }
    Canvas(
        modifier
            .size(24.dp)
            // Its own layer, so the glyph can be cut out of the disc without cutting the pill behind.
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .semantics { this.contentDescription = contentDescription },
    ) {
        scale(size.width / VIEWPORT, pivot = Offset.Zero) {
            drawGlyph(glyph, parts, tint, main.value, late.value)
        }
    }
}

/** [a] and [b] run from 0 (start) to 1 (rest), overshooting a little on their springs. */
private fun DrawScope.drawGlyph(glyph: NavGlyph, parts: NavGlyphParts, tint: Color, a: Float, b: Float) {
    when (glyph) {
        NavGlyph.Play -> {
            drawPath(parts.disc, tint)
            withTransform({
                translate(left = -PLAY_SLIDE * (1 - a))
                scale(PLAY_START + (1 - PLAY_START) * a, pivot = PlayCentre)
            }) { drawPath(parts.holes, Color.Black, blendMode = BlendMode.Clear) }
        }
        NavGlyph.Television -> {
            drawPath(parts.disc, tint)
            withTransform({ translate(top = -TV_DROP * (1 - a)) }) {
                drawPath(parts.holes, Color.Black, blendMode = BlendMode.Clear)
                // The screen switches on like a CRT: a line that opens to full height.
                withTransform({ scale(1f, SCREEN_LINE + (1 - SCREEN_LINE) * b, pivot = ScreenCentre) }) {
                    parts.refill?.let { drawPath(it, tint) }
                }
            }
        }
        NavGlyph.Tomoe -> {
            drawPath(parts.disc, tint)
            withTransform({
                rotate(-TOMOE_TURN * (1 - a), pivot = Centre)
                scale(TOMOE_START + (1 - TOMOE_START) * a, pivot = Centre)
            }) { drawPath(parts.holes, Color.Black, blendMode = BlendMode.Clear) }
        }
        NavGlyph.Person -> {
            drawPath(parts.disc, tint)
            // The gap above the shoulders starts low, so the shoulders rise as it settles.
            withTransform({ translate(top = SHOULDER_RISE * (1 - a)) }) {
                drawPath(parts.holes, Color.Black, blendMode = BlendMode.Clear)
            }
            withTransform({
                translate(top = HEAD_BOB * (1 - b))
                scale(HEAD_START + (1 - HEAD_START) * b, pivot = HeadCentre)
            }) { parts.refill?.let { drawPath(it, tint) } }
        }
    }
}

private const val VIEWPORT = 960f
private val Centre = Offset(480f, 480f)
private val PlayCentre = Offset(507f, 480f)
private val ScreenCentre = Offset(480f, 490f)
private val HeadCentre = Offset(480f, 380f)
private const val PLAY_SLIDE = 170f
private const val PLAY_START = 0.55f
private const val TV_DROP = 90f
private const val SCREEN_LINE = 0.04f
private const val TOMOE_TURN = 160f
private const val TOMOE_START = 0.75f
private const val SHOULDER_RISE = 80f
private const val HEAD_BOB = 150f
private const val HEAD_START = 0.6f
private const val MAIN_DAMPING = 0.55f
private const val MAIN_STIFFNESS = 420f
private const val LATE_DAMPING = 0.45f
private const val LATE_STIFFNESS = 520f
private const val LATE_DELAY_MS = 90L
