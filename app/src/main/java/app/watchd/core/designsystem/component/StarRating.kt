package app.watchd.core.designsystem.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import kotlin.math.roundToInt

private const val STARS = 5
private const val MAX = 10
private const val POP = 1.18f

/**
 * Five stars for a 1–10 rating: tap the left half of a star for a half star, the right half for a
 * whole one, and your current rating again to clear it. [rating] 0 means not rated.
 */
@Composable
fun StarRating(
    rating: Int,
    onRate: (Int) -> Unit,
    modifier: Modifier = Modifier,
    starSize: Dp = 36.dp,
    enabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val label = stringResource(R.string.rating_your)
    val state = if (rating ==
        0
    ) {
        stringResource(R.string.rating_none)
    } else {
        stringResource(R.string.rating_out_of_ten, rating)
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.semantics {
            contentDescription = label
            stateDescription = state
            progressBarRangeInfo = ProgressBarRangeInfo(rating.toFloat(), 0f..MAX.toFloat(), steps = MAX - 1)
            if (enabled) {
                setProgress { value ->
                    onRate(value.roundToInt().coerceIn(0, MAX))
                    true
                }
            }
        },
    ) {
        repeat(STARS) { index ->
            val full = rating >= (index + 1) * 2
            val half = rating == index * 2 + 1
            val scale by animateFloatAsState(
                if (full || half) 1f else 1f / POP,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                label = "star",
            )
            Icon(
                imageVector = when {
                    full -> Symbols.StarFilled
                    half -> TagSymbols.StarHalf
                    else -> Symbols.Star
                },
                contentDescription = null,
                tint = if (full || half) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier
                    .size(starSize)
                    .scale(scale * if (full || half) 1f else POP)
                    .pointerInput(enabled, rating) {
                        if (!enabled) return@pointerInput
                        detectTapGestures { offset ->
                            val picked = index * 2 + if (offset.x < size.width / 2) 1 else 2
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onRate(if (picked == rating) 0 else picked)
                        }
                    },
            )
        }
    }
}
