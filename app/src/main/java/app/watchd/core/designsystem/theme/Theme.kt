package app.watchd.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import app.watchd.core.data.settings.ColorPalette
import app.watchd.core.data.settings.ThemeMode

@Composable
fun WatchdTheme(
    themeMode: ThemeMode = ThemeMode.System,
    amoledBlack: Boolean = false,
    dynamicColor: Boolean = true,
    palette: ColorPalette = ColorPalette.Gruvbox,
    motion: MotionLevel = MotionLevel.Subtle,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val context = LocalContext.current
    val base = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> palette.scheme(dark)
    }
    val colors = if (dark && amoledBlack) base.toAmoled() else base

    MaterialExpressiveTheme(
        colorScheme = colors,
        motionScheme = motion.scheme(),
        typography = WatchdTypography,
        shapes = WatchdShapes,
    ) {
        // Compose's default content color is black. Anything drawn outside a Scaffold or Surface
        // (overlays, the floating nav, Box-based screens) would otherwise be black on dark.
        CompositionLocalProvider(
            LocalContentColor provides colors.onBackground,
            LocalMotionLevel provides motion,
            content = content,
        )
    }
}
