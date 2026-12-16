package app.watchd.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.watchd.R
import app.watchd.core.common.Countdown

@Composable
fun countdownLabel(countdown: Countdown): String = when (countdown) {
    Countdown.Now -> stringResource(R.string.countdown_now)
    Countdown.Aired -> stringResource(R.string.countdown_aired)
    is Countdown.Minutes -> pluralStringResource(R.plurals.countdown_minutes, countdown.value, countdown.value)
    is Countdown.Hours -> pluralStringResource(R.plurals.countdown_hours, countdown.value, countdown.value)
    is Countdown.Days -> pluralStringResource(R.plurals.countdown_days, countdown.value, countdown.value)
    is Countdown.Weeks -> pluralStringResource(R.plurals.countdown_weeks, countdown.value, countdown.value)
}
