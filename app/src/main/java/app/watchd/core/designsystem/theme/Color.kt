package app.watchd.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// "Ember": the brand palette, used unless the user turns on wallpaper colors (Android 12+).
// Near-black surfaces with a warm ember accent, so posters and backdrops carry the color.

internal val Ember = Color(0xFFFF6A3D)
internal val EmberDeep = Color(0xFFE2441B)
internal val Plum = Color(0xFF8B5CF6)

internal val WatchdLightColors = lightColorScheme(
    primary = Color(0xFFB4380F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBD0),
    onPrimaryContainer = Color(0xFF8A2900),
    secondary = Color(0xFF6D4FB8),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE9DDFF),
    onSecondaryContainer = Color(0xFF4F3594),
    tertiary = Color(0xFF9C3F63),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD9E3),
    onTertiaryContainer = Color(0xFF7E284B),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFFBF8F7),
    onBackground = Color(0xFF1C1A1A),
    surface = Color(0xFFFBF8F7),
    onSurface = Color(0xFF1C1A1A),
    surfaceVariant = Color(0xFFEFE6E3),
    onSurfaceVariant = Color(0xFF5B5452),
    outline = Color(0xFF8D8482),
    outlineVariant = Color(0xFFDDD3D0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F2F1),
    surfaceContainer = Color(0xFFF1ECEB),
    surfaceContainerHigh = Color(0xFFEBE6E5),
    surfaceContainerHighest = Color(0xFFE5E0DF),
)

internal val WatchdDarkColors = darkColorScheme(
    primary = Ember,
    onPrimary = Color(0xFF2B0C02),
    primaryContainer = Color(0xFF5C2412),
    onPrimaryContainer = Color(0xFFFFDBD0),
    secondary = Color(0xFFC9B6FF),
    onSecondary = Color(0xFF2E1A66),
    secondaryContainer = Color(0xFF3F2D80),
    onSecondaryContainer = Color(0xFFE9DDFF),
    tertiary = Color(0xFFFF8FB3),
    onTertiary = Color(0xFF4A0E25),
    tertiaryContainer = Color(0xFF6B2440),
    onTertiaryContainer = Color(0xFFFFD9E3),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0B0B0D),
    onBackground = Color(0xFFF3F0F0),
    surface = Color(0xFF0B0B0D),
    onSurface = Color(0xFFF3F0F0),
    surfaceVariant = Color(0xFF26252A),
    onSurfaceVariant = Color(0xFFA9A5AB),
    outline = Color(0xFF5E5B62),
    outlineVariant = Color(0xFF2E2D33),
    surfaceDim = Color(0xFF0B0B0D),
    surfaceBright = Color(0xFF2C2B30),
    surfaceContainerLowest = Color(0xFF070708),
    surfaceContainerLow = Color(0xFF121215),
    surfaceContainer = Color(0xFF17171B),
    surfaceContainerHigh = Color(0xFF1E1E23),
    surfaceContainerHighest = Color(0xFF27272D),
)

/** Pushes every background-ish surface to true black for OLED panels, keeping accents intact. */
internal fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF101010),
    surfaceContainerHigh = Color(0xFF171717),
    surfaceContainerHighest = Color(0xFF1F1F1F),
)
