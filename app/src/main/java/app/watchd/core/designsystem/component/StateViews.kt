package app.watchd.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.icon.Symbols

@Composable
fun MessageState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Symbols.CloudOff,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StateIllustration(icon)
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = onAction) { Text(actionLabel) }
        }
    }
}

/**
 * Watchd's empty and error illustration: a little TV showing [icon], on a soft glow. Every colour
 * comes from the current colour scheme, so it fits each palette in light and dark.
 */
@Composable
fun StateIllustration(icon: ImageVector, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.size(width = 148.dp, height = 132.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val unit = size.minDimension / ILLUSTRATION_UNITS
            val center = Offset(size.width / 2, size.height / 2 + unit * 4)
            // Glow and confetti dots.
            drawCircle(colors.primary.copy(alpha = GLOW_ALPHA), radius = unit * 58, center = center)
            drawCircle(colors.tertiary, radius = unit * 5, center = center + Offset(unit * 56, -unit * 46))
            drawCircle(colors.secondary, radius = unit * 3.5f, center = center + Offset(-unit * 60, -unit * 18))
            drawCircle(
                colors.primary.copy(alpha = DOT_ALPHA),
                radius = unit * 3,
                center =
                center + Offset(unit * 62, unit * 30),
            )
            // Antennas.
            val top = center + Offset(0f, -unit * 34)
            val stroke = unit * 3.5f
            drawLine(colors.primary, top, top + Offset(-unit * 18, -unit * 20), stroke, StrokeCap.Round)
            drawLine(colors.primary, top, top + Offset(unit * 18, -unit * 20), stroke, StrokeCap.Round)
            drawCircle(colors.primary, radius = unit * 4, center = top)
            // Body, screen and stand.
            val body = Size(unit * 100, unit * 70)
            drawRoundRect(
                color = colors.primaryContainer,
                topLeft = center - Offset(body.width / 2, body.height / 2),
                size = body,
                cornerRadius = CornerRadius(unit * 18),
            )
            val screen = Size(unit * 82, unit * 54)
            drawRoundRect(
                color = colors.surfaceContainerLowest,
                topLeft = center - Offset(screen.width / 2, screen.height / 2),
                size = screen,
                cornerRadius = CornerRadius(unit * 12),
            )
            val stand = Size(unit * 34, unit * 6)
            drawRoundRect(
                color = colors.primary.copy(alpha = STAND_ALPHA),
                topLeft = center + Offset(-stand.width / 2, body.height / 2 + unit * 4),
                size = stand,
                cornerRadius = CornerRadius(unit * 3),
            )
        }
        Icon(
            icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.padding(top = 10.dp).size(34.dp),
        )
    }
}

private const val ILLUSTRATION_UNITS = 132f
private const val GLOW_ALPHA = 0.10f
private const val DOT_ALPHA = 0.45f
private const val STAND_ALPHA = 0.55f

/** An error from a request, in words: a rate limit reads as "busy, try again in a minute". */
@Composable
fun ErrorState(error: Throwable, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val busy = error is retrofit2.HttpException && error.code() == HTTP_TOO_MANY_REQUESTS
    ErrorState(if (busy) stringResource(R.string.error_busy) else error.message, onRetry, modifier)
}

private const val HTTP_TOO_MANY_REQUESTS = 429

@Composable
fun ErrorState(message: String?, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    MessageState(
        title = stringResource(R.string.error_title),
        body = message ?: stringResource(R.string.error_body),
        actionLabel = stringResource(R.string.action_retry),
        onAction = onRetry,
        modifier = modifier,
    )
}
